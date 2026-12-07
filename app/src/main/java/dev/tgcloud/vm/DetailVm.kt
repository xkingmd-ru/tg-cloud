package dev.tgcloud.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.tgcloud.Graph
import dev.tgcloud.core.Tg
import dev.tgcloud.data.FileEntity
import dev.tgcloud.work.enqueueDownload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DetailVm(app: Application) : AndroidViewModel(app) {
    private val wm = WorkManager.getInstance(app)
    private val _state = MutableStateFlow(DetailUi())
    val state: StateFlow<DetailUi> = _state.asStateFlow()
    val events = MutableSharedFlow<DetailEvent>(extraBufferCapacity = 8)
    private var id = 0L
    private var shareAfterDownload = false

    fun load(messageId: Long) {
        id = messageId
        viewModelScope.launch {
            _state.update { it.copy(file = Graph.repo.get(id), error = null) }
            observeDownload()
        }
    }

    private fun observeDownload() = viewModelScope.launch {
        wm.getWorkInfosForUniqueWorkFlow("down-$id")
            .transformWhile { list ->
                val wi = list.firstOrNull()
                if (wi != null) emit(wi)
                list.isEmpty() || !list.first().state.isFinished
            }
            .collect { wi ->
                _state.update { it.copy(downloading = !wi.state.isFinished, progress = wi.progress.getInt("pct", 0)) }
                when (wi.state) {
                    WorkInfo.State.SUCCEEDED -> {
                        val path = wi.outputData.getString("path")
                        if (path != null) Graph.repo.setLocal(id, path)
                        _state.update { it.copy(file = it.file?.copy(localPath = path), downloading = false) }
                        if (shareAfterDownload && path != null) {
                            shareAfterDownload = false
                            events.emit(DetailEvent.Share(path, _state.value.file?.mime ?: "*/*"))
                        }
                    }
                    WorkInfo.State.FAILED -> _state.update {
                        it.copy(downloading = false, error = wi.outputData.getString("err") ?: "Download failed")
                    }
                    else -> {}
                }
            }
    }

    fun download() {
        val f = _state.value.file ?: return
        enqueueDownload(getApplication(), id, f.fileId, f.name, f.mime)
    }

    fun share() {
        val f = _state.value.file ?: return
        val p = f.localPath
        if (p != null && File(p).exists()) {
            events.tryEmit(DetailEvent.Share(p, f.mime))
        } else {
            shareAfterDownload = true
            download()
        }
    }

    fun openChatPicker() = viewModelScope.launch {
        try {
            val ids = Tg.exec(TdApi.GetChats(TdApi.ChatListMain(), 50)).chatIds
            val chats = ids.map { Tg.exec(TdApi.GetChat(it)) }.map { ChatPick(it.id, it.title) }
            _state.update { it.copy(chats = chats) }
        } catch (e: Exception) { _state.update { it.copy(error = e.message) } }
    }

    fun closePicker() = _state.update { it.copy(chats = null) }

    fun forward(target: Long) = viewModelScope.launch {
        closePicker()
        try {
            val savedChatId = Tg.savedMessagesChatId()
            Tg.execRetry(TdApi.ForwardMessages().apply {
                chatId = target
                fromChatId = savedChatId
                messageIds = longArrayOf(id)
                sendCopy = true
            })
        } catch (e: Exception) { _state.update { it.copy(error = e.message) } }
    }

    fun delete() = viewModelScope.launch {
        try {
            val savedChatId = Tg.savedMessagesChatId()
            Tg.execRetry(TdApi.DeleteMessages(savedChatId, longArrayOf(id), true))
            Graph.repo.remove(id)
            events.emit(DetailEvent.Deleted)
        } catch (e: Exception) { _state.update { it.copy(error = e.message) } }
    }

    fun saveMeta(tags: String, descr: String) = viewModelScope.launch {
        Graph.repo.setMeta(id, tags.trim(), descr.trim())
        _state.update { it.copy(file = it.file?.copy(tags = tags.trim(), description = descr.trim())) }
    }

    fun clearError() = _state.update { it.copy(error = null) }
}

 data class ChatPick(val id: Long, val title: String)
 data class DetailUi(val file: FileEntity? = null, val downloading: Boolean = false,
     val progress: Int = 0, val chats: List<ChatPick>? = null, val error: String? = null)
 sealed interface DetailEvent {
     data class Share(val path: String, val mime: String) : DetailEvent
     data object Deleted : DetailEvent
 }
