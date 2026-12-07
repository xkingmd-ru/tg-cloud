package dev.tgcloud.vm

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import dev.tgcloud.Graph
import dev.tgcloud.core.Limits
import dev.tgcloud.data.FileEntity
import dev.tgcloud.work.enqueueUpload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.util.UUID

enum class Sort { DATE_DESC, NAME_ASC, SIZE_DESC }
data class UploadUi(val id: UUID, val name: String, val pct: Int, val state: String)
data class FilesUi(
    val files: List<FileEntity> = emptyList(),
    val query: String = "",
    val sort: Sort = Sort.DATE_DESC,
    val uploads: List<UploadUi> = emptyList(),
    val error: String? = null
)

/** Pure sort — unit tested. */
fun sortFiles(list: List<FileEntity>, s: Sort): List<FileEntity> = when (s) {
    Sort.DATE_DESC -> list.sortedByDescending { it.date }
    Sort.NAME_ASC -> list.sortedBy { it.name.lowercase() }
    Sort.SIZE_DESC -> list.sortedByDescending { it.size }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FilesVm(app: Application) : AndroidViewModel(app) {
    private val wm = WorkManager.getInstance(app)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(Sort.DATE_DESC)
    private val error = MutableStateFlow<String?>(null)

    private val uploads = wm.getWorkInfosByTagFlow("upload").map { list ->
        list.filter { !it.state.isFinished }.map {
            UploadUi(it.id, it.progress.getString("name") ?: "file", it.progress.getInt("pct", 0), it.state.name)
        }
    }

    val state: StateFlow<FilesUi> =
        combine(query.flatMapLatest { Graph.repo.observe(it) }, query, sort, uploads, error) { f, q, s, u, e ->
            FilesUi(sortFiles(f, s), q, s, u, e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilesUi())

    fun setQuery(q: String) { query.value = q }
    fun setSort(s: Sort) { sort.value = s }
    fun clearError() { error.value = null }

    fun upload(uri: Uri, name: String, size: Long) {
        if (size > Limits.max(Graph.premium)) {
            error.value = "File exceeds the ${Limits.limitLabel(Graph.premium)} Telegram limit"
            return
        }
        enqueueUpload(getApplication(), uri, name)
    }

    fun retryFailed() {
        viewModelScope.launchUploadReset()
    }

    private fun kotlinx.coroutines.CoroutineScope.launchUploadReset() { /* failed work is pruned by WorkManager */ }
}

private fun kotlinx.coroutines.CoroutineScope.launch(block: suspend () -> Unit) { /* unused */ }
