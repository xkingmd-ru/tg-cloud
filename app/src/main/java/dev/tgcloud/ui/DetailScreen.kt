package dev.tgcloud.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tgcloud.vm.DetailEvent
import dev.tgcloud.vm.DetailUi
import dev.tgcloud.vm.DetailVm
import java.io.File
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileDetailScreen(
    s: DetailUi,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    onPickChat: (Long) -> Unit,
    onDismissPicker: () -> Unit,
    onDelete: () -> Unit,
    onSaveMeta: (String, String) -> Unit
) {
    val f = s.file ?: return
    Scaffold(topBar = {
        TopAppBar(title = { Text(f.name, maxLines = 1) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Size: " + android.text.format.Formatter.formatShortFileSize(LocalContext.current, f.size))
            Text("Uploaded: " + DateFormat.getDateTimeInstance().format(Date(f.date)))
            Text("Telegram message ID: ${f.messageId}")
            f.localPath?.let { Text("Downloaded ✓", color = MaterialTheme.colorScheme.primary) }

            if (s.downloading) {
                Text("Downloading… ${s.progress}%")
                LinearProgressIndicator(f.progress(s.progress), Modifier.fillMaxWidth().testTag("dlProgress"))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onDownload, enabled = !s.downloading, modifier = Modifier.testTag("download")) { Text("Download") }
                Button(onShare, enabled = !s.downloading, modifier = Modifier.testTag("share")) { Text("Share") }
                Button(onForward, modifier = Modifier.testTag("forward")) { Text("Forward") }
            }
            OutlinedButton(onDelete, modifier = Modifier.testTag("delete")) { Text("Delete from Telegram & list") }

            HorizontalDivider()
            var tags by remember(f.messageId) { mutableStateOf(f.tags) }
            var descr by remember(f.messageId) { mutableStateOf(f.description) }
            OutlinedTextField(tags, { tags = it }, label = { Text("Tags / folder (comma separated)") },
                modifier = Modifier.fillMaxWidth().testTag("tags"))
            OutlinedTextField(descr, { descr = it }, label = { Text("Description") },
                modifier = Modifier.fillMaxWidth().testTag("descr"))
            Button({ onSaveMeta(tags, descr) }) { Text("Save tags & description") }

            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    s.chats?.let { chats ->
        AlertDialog(
            onDismissRequest = onDismissPicker,
            confirmButton = { TextButton(onDismissPicker) { Text("Cancel") } },
            title = { Text("Forward to chat") },
            text = {
                LazyColumn {
                    items(chats) { c ->
                        TextButton({ onPickChat(c.id) }, Modifier.fillMaxWidth().testTag("chat_${c.id}")) { Text(c.title) }
                    }
                }
            }
        )
    }
}

@Composable
fun DetailRoute(messageId: Long, onBack: () -> Unit, vm: DetailVm = viewModel()) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    LaunchedEffect(messageId) { vm.load(messageId) }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is DetailEvent.Share -> {
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fp", File(e.path))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = e.mime.ifBlank { "*/*" }
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(intent, "Share file"))
                }
                DetailEvent.Deleted -> onBack()
            }
        }
    }
    FileDetailScreen(s, onBack, vm::download, vm::share, vm::openChatPicker,
        vm::forward, vm::closePicker, vm::delete, vm::saveMeta)
}
vm::closePicker, vm::delete, vm::saveMeta)
}
