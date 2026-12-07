package dev.tgcloud.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tgcloud.vm.SettingsUi
import dev.tgcloud.vm.SettingsVm

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(s: SettingsUi, onBack: () -> Unit, onSave: (String, String) -> Unit, onLogout: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text("Settings") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Account", style = MaterialTheme.typography.titleMedium)
            Text(if (s.name.isBlank()) "Not loaded" else "${s.name} · +${s.phone}")
            Text(if (s.premium) "Telegram Premium — 4 GB per file" else "Free account — 2 GB per file")
            HorizontalDivider()
            Text("API credentials (secure storage)", style = MaterialTheme.typography.titleMedium)
            Text("Current: API_ID ${s.apiId}, API_HASH ${s.hashMasked}. Kept in EncryptedSharedPreferences (Android Keystore). Never logged or uploaded.")
            var id by remember { mutableStateOf("") }
            var hash by remember { mutableStateOf("") }
            OutlinedTextField(id, { id = it }, label = { Text("New API_ID") }, modifier = Modifier.testTag("newId"))
            OutlinedTextField(hash, { hash = it }, label = { Text("New API_HASH") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.testTag("newHash"))
            Button({ onSave(id, hash) }, Modifier.testTag("saveCreds")) { Text("Update credentials") }
            if (s.saved) Text("Saved. Applies after restart / re-login.", color = MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            OutlinedButton(onLogout, Modifier.testTag("logout")) { Text("Log out (clears session & local index)") }
        }
    }
}

@Composable
fun SettingsRoute(onBack: () -> Unit, vm: SettingsVm = viewModel()) {
    val s by vm.state.collectAsState()
    SettingsScreen(s, onBack, vm::saveCreds, vm::logout)
}
