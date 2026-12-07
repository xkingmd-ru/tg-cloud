package dev.tgcloud.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tgcloud.Graph
import dev.tgcloud.core.Tg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.WorkManager

data class SettingsUi(
    val name: String = "", val phone: String = "", val premium: Boolean = false,
    val apiId: Int = 0, val hashMasked: String = "", val saved: Boolean = false
)

class SettingsVm(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(SettingsUi())
    val state: StateFlow<SettingsUi> = _state.asStateFlow()

    init {
        refreshCreds()
        viewModelScope.launch {
            runCatching { Tg.me() }.onSuccess { u ->
                Graph.premium = u.isPremium
                _state.update {
                    it.copy(name = listOf(u.firstName, u.lastName).filter { s -> s.isNotBlank() }.joinToString(" "),
                        phone = u.phoneNumber, premium = u.isPremium)
                }
            }
        }
    }

    private fun refreshCreds() = _state.update {
        it.copy(apiId = Graph.store.apiId,
            hashMasked = Graph.store.apiHash.takeIf { h -> h.isNotBlank() }?.let { h -> "••••" + h.takeLast(4) } ?: "")
    }

    fun saveCreds(id: String, hash: String) {
        val apiId = id.trim().toIntOrNull() ?: return
        if (hash.isBlank()) return
        Graph.store.saveCreds(apiId, hash.trim())
        refreshCreds()
        _state.update { it.copy(saved = true) }
    }

    fun logout() = viewModelScope.launch {
        WorkManager.getInstance(getApplication()).cancelAllWorkByTag("upload")
        WorkManager.getInstance(getApplication()).cancelAllWorkByTag("download")
        Tg.destroy()
        withContext(Dispatchers.IO) { Graph.db.clearAllTables() }
        Graph.store.clearCredentials()
    }
}
