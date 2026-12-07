package dev.tgcloud.ui

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.format.Formatter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tgcloud.data.FileEntity
import dev.tgcloud.vm.FilesUi
import dev.tgcloud.vm.FilesVm
import dev.tgcloud.vm.Sort
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListScreen(
    s: FilesUi,
    onQuery: (String) -> Unit,
    onSort: (Sort) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var showUploads by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TG Cloud") },
                actions = {
                    IconButton(onSettings) { Icon(Icons.Default.Settings, "Settings") }
                })
        },
        floatingActionButton = {
            FloatingActionButton(onAdd, modifier = Modifier.testTag("add")) { Icon(Icons.Default.Add, "Upload") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                s.query, onQuery, label = { Text("Search name or tag") },
                singleLine = true, modifier = Modifier.fillMaxWidth().testTag("search")
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.files.size} files", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Box {
                    TextButton({ menu = true }, Modifier.testTag("sort")) { Text(s.sort.name.replace('_', ' ')) }
                    DropdownMenu(menu, { menu = false }) {
                        Sort.entries.forEach { so ->
                            DropdownMenuItem(text = { Text(so.name.replace('_', ' ')) }, onClick = { onSort(so); menu = false })
                        }
                    }
                }
            }
            if (s.uploads.isNotEmpty()) {
                Card(Modifier.fillMaxWidth().clickable { showUploads = true }.testTag("uploads")) {
                    Text("${s.uploads.size} transfer(s) running — tap for progress", Modifier.padding(12.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            LazyColumn(Modifier.testTag("fileList")) {
                items(s.files, key = { it.messageId }) { f -> FileRow(f) { onOpen(f.messageId) } }
            }
        }
    }
    if (showUploads) UploadDialog(s.uploads) { showUploads = false }
}

@Composable
private fun FileRow(f: FileEntity, onClick: () -> Unit) {
    val ctx = LocalContext.current
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).testTag("row_${f.name}"),
        headlineContent = { Text(f.name, maxLines = 1) },
        supportingContent = {
            Text(
                android.text.format.Formatter.formatShortFileSize(ctx, f.size) + " · " +
                    DateFormat.getDateInstance().format(Date(f.date)) +
                    if (f.tags.isNotBlank()) " · " + f.tags else ""
            )
        }
    )
    HorizontalDivider()
}

@Composable
fun UploadDialog(uploads: List<dev.tgcloud.vm.UploadUi>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Close") } },
        title = { Text("Uploads") },
        text = {
            Column {
                uploads.forEach { u ->
                    Text("${u.name} — ${u.pct}% (${u.state.lowercase()})")
                    LinearProgressIndicator(u.pct / 100f, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    )
}

@Composable
fun FilesRoute(onOpen: (Long) -> Unit, onSettings: () -> Unit, vm: FilesVm = viewModel()) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            var name = "file"; var size = 0L
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni)
                    if (si >= 0) size = c.getLong(si)
                }
            }
            vm.upload(uri, name, size)
        }
    }
    FileListScreen(s, vm::setQuery, vm::setSort, { picker.launch(arrayOf("*/*")) }, onOpen, onSettings)
}
