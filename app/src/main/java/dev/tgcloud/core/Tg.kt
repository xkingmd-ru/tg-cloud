package dev.tgcloud.core

import android.content.Context
import android.os.Build
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TgException(val code: Int, msg: String) : Exception(msg)

/** Thin coroutine wrapper around the official TDLib client. No user data is ever logged. */
object Tg {
    private var client: Client? = null
    val auth = MutableStateFlow<TdApi.AuthorizationState?>(null)
    val files = MutableSharedFlow<TdApi.UpdateFile>(extraBufferCapacity = 512, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private lateinit var params: TdApi.SetTdlibParameters
    private lateinit var dbKey: ByteArray

    @Synchronized
    fun init(ctx: Context, apiId: Int, apiHash: String, key: ByteArray) {
        if (client != null) return
        params = TdApi.SetTdlibParameters().apply {
            databaseDirectory = File(ctx.filesDir, "td").path
            filesDirectory = File(ctx.filesDir, "tdfiles").path
            databaseEncryptionKey = key   // session DB encrypted; key lives in EncryptedSharedPreferences
            useFileDatabase = true; useChatInfoDatabase = true; useMessageDatabase = true
            this.apiId = apiId; this.apiHash = apiHash
            systemLanguageCode = "en"; deviceModel = Build.MODEL
            systemVersion = Build.VERSION.RELEASE ?: "Android"; applicationVersion = "1.0"
        }
        client = Client.create({ receive(it) }, null, null)
    }

    private fun receive(o: TdApi.Object) {
        when (o) {
            is TdApi.UpdateAuthorizationState -> {
                val s = o.authorizationState
                auth.value = s
                when (s) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> client?.send(params, null)
                    is TdApi.AuthorizationStateClosed -> client = null
                    else -> {}
                }
            }
            is TdApi.UpdateFile -> files.tryEmit(o)
            else -> {}
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <T : TdApi.Object> exec(f: TdApi.Function<T>): T = suspendCancellableCoroutine { c ->
        val cl = client
        if (cl == null) { c.resumeWithException(IllegalStateException("TDLib not initialized")); return@suspendCancellableCoroutine }
        cl.send(f) { r ->
            if (r is TdApi.Error) c.resumeWithException(TgException(r.code, r.message))
            else c.resume(r as T)
        }
    }

    /** Retries FLOOD_WAIT_X / FLOOD_PREMIUM_WAIT_X after the server-suggested delay. */
    suspend fun <T : TdApi.Object> execRetry(f: TdApi.Function<T>, tries: Int = 3): T {
        var last: TgException? = null
        repeat(tries) { attempt ->
            try { return exec(f) } catch (e: TgException) {
                last = e
                val message = e.message.orEmpty()
                val wait = Regex("FLOOD(?:_PREMIUM)?_WAIT_(\\d+)").find(message)?.groupValues?.get(1)?.toLong()
                if (wait == null || attempt == tries - 1) throw e
                delay((wait + 1) * 1000)
            }
        }
        throw last!!
    }

    suspend fun me(): TdApi.User = exec(TdApi.GetMe())

    fun logout() { client?.send(TdApi.LogOut(), null) }
}
