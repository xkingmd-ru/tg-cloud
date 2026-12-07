package dev.tgcloud.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tgcloud.Graph
import dev.tgcloud.core.Tg
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi

enum class LoginMode { PHONE, QR }
enum class LoginStep { CREDS, LOADING, PHONE, CODE, PASSWORD, QR }

data class LoginUi(
    val step: LoginStep = LoginStep.LOADING,
    val mode: LoginMode = LoginMode.PHONE,
    val qrLink: String? = null,
    val error: String? = null,
    val busy: Boolean = false
)

fun stepFor(a: TdApi.AuthorizationState?, mode: LoginMode, hasCreds: Boolean): LoginStep = when {
    !hasCreds -> LoginStep.CREDS
    a is TdApi.AuthorizationStateWaitPhoneNumber -> if (mode == LoginMode.QR) LoginStep.LOADING else LoginStep.PHONE
    a is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> if (mode == LoginMode.QR) LoginStep.QR else LoginStep.PHONE
    a is TdApi.AuthorizationStateWaitCode -> LoginStep.CODE
    a is TdApi.AuthorizationStateWaitPassword -> LoginStep.PASSWORD
    else -> LoginStep.LOADING
}

class LoginVm(app: Application) : AndroidViewModel(app) {
    private val mode = MutableStateFlow(LoginMode.PHONE)
    private val err = MutableStateFlow<String?>(null)
    private val busy = MutableStateFlow(false)

    val state: StateFlow<LoginUi> = combine(Tg.auth, mode, err, busy) { a, m, e, b ->
        LoginUi(stepFor(a, m, Graph.store.hasCreds), m,
            (a as? TdApi.AuthorizationStateWaitOtherDeviceConfirmation)?.link, e, b)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoginUi())

    init {
        viewModelScope.launch {
            Tg.auth.collect { a ->
                if ((a == null || a is TdApi.AuthorizationStateClosed) && Graph.store.hasCreds)
                    Tg.init(getApplication(), Graph.store.apiId, Graph.store.apiHash, Graph.store.dbKey())
            }
        }
    }

    fun setMode(m: LoginMode) {
        mode.value = m
        err.value = null
        if (m == LoginMode.QR) qr()
    }

    fun submitCreds(id: String, hash: String) {
        val apiId = id.trim().toIntOrNull()
        if (apiId == null || apiId <= 0 || hash.isBlank()) {
            err.value = "Enter a valid API_ID (number) and API_HASH"
            return
        }
        Graph.store.saveCreds(apiId, hash.trim())
        Tg.init(getApplication(), apiId, hash.trim(), Graph.store.dbKey())
    }

    private fun call(label: String, f: suspend () -> Unit) = viewModelScope.launch {
        busy.value = true
        err.value = null
        try { f() } catch (e: Exception) { err.value = e.message ?: "$label failed" }
        busy.value = false
    }

    fun phone(p: String) = call("Login") { Tg.exec(TdApi.SetAuthenticationPhoneNumber(p.trim(), null)) }
    fun code(c: String) = call("Code") { Tg.exec(TdApi.CheckAuthenticationCode(c.trim())) }
    fun password(p: String) = call("Password") { Tg.exec(TdApi.CheckAuthenticationPassword(p)) }
    fun qr() = call("QR login") { Tg.exec(TdApi.RequestQrCodeAuthentication(longArrayOf())) }
}
