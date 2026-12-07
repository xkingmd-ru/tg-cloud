package dev.tgcloud.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dev.tgcloud.vm.LoginMode
import dev.tgcloud.vm.LoginStep
import dev.tgcloud.vm.LoginUi

@Composable
fun rememberQr(link: String, size: Int = 512): ImageBitmap = remember(link) {
    val m = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (m[x, y]) Color.BLACK else Color.WHITE)
    bmp.asImageBitmap()
}

@Composable
fun LoginScreen(
    s: LoginUi,
    onCreds: (String, String) -> Unit,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onMode: (LoginMode) -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("TG Cloud", style = MaterialTheme.typography.headlineMedium)
        Text("Your Telegram, as personal cloud storage", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))

        when (s.step) {
            LoginStep.CREDS -> {
                var id by remember { mutableStateOf("") }
                var hash by remember { mutableStateOf("") }
                Text("Get API_ID / API_HASH at my.telegram.org. Stored encrypted on this device only.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(id, { id = it }, label = { Text("API_ID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("apiId"))
                OutlinedTextField(hash, { hash = it }, label = { Text("API_HASH") },
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.testTag("apiHash"))
                Spacer(Modifier.height(12.dp))
                Button({ onCreds(id, hash) }, modifier = Modifier.testTag("credsSubmit")) { Text("Save securely") }
            }
            LoginStep.LOADING -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text(if (s.mode == LoginMode.QR) "Generating QR login…" else "Connecting…")
            }
            LoginStep.PHONE -> {
                var phone by remember { mutableStateOf("") }
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone (+country code)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.testTag("phone"))
                Spacer(Modifier.height(12.dp))
                Button({ onPhone(phone) }, enabled = !s.busy, modifier = Modifier.testTag("phoneSubmit")) { Text("Continue") }
                TextButton({ onMode(LoginMode.QR) }) { Text("Log in with QR code instead") }
            }
            LoginStep.QR -> {
                s.qrLink?.let {
                    Image(rememberQr(it), "Login QR", Modifier.size(260.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Scan with Telegram on a logged-in phone: Settings → Devices → Link Desktop Device. That device accepts the login token.")
                }
                TextButton({ onMode(LoginMode.PHONE) }, modifier = Modifier.testTag("usePhone")) { Text("Use phone number instead") }
            }
            LoginStep.CODE -> {
                var code by remember { mutableStateOf("") }
                OutlinedTextField(code, { code = it }, label = { Text("Login code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("code"))
                Spacer(Modifier.height(12.dp))
                Button({ onCode(code) }, enabled = !s.busy, modifier = Modifier.testTag("codeSubmit")) { Text("Verify") }
            }
            LoginStep.PASSWORD -> {
                var pw by remember { mutableStateOf("") }
                OutlinedTextField(pw, { pw = it }, label = { Text("2FA password") },
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.testTag("password"))
                Spacer(Modifier.height(12.dp))
                Button({ onPassword(pw) }, enabled = !s.busy, modifier = Modifier.testTag("passwordSubmit")) { Text("Unlock") }
            }
        }

        s.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
