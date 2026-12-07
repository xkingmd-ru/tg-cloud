package dev.tgcloud.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.tgcloud.Graph
import dev.tgcloud.core.Tg
import dev.tgcloud.vm.LoginVm
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TgCloudTheme { Root() } }
    }
}

@Composable
fun Root(loginVm: LoginVm = viewModel()) {
    val auth by Tg.auth.collectAsState()
    val loggedIn = auth is TdApi.AuthorizationStateReady
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()

    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(loggedIn) {
        if (loggedIn) scope.launch { runCatching { Graph.premium = Tg.me().isPremium } }
        nav.navigate(if (loggedIn) "files" else "login") { popUpTo(0) }
    }

    NavHost(nav, startDestination = if (loggedIn) "files" else "login") {
        composable("login") {
            val s by loginVm.state.collectAsState()
            LoginScreen(s, loginVm::submitCreds, loginVm::phone, loginVm::code, loginVm::password, loginVm::setMode)
        }
        composable("files") {
            FilesRoute(onOpen = { nav.navigate("detail/$it") }, onSettings = { nav.navigate("settings") })
        }
        composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            DetailRoute(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
        composable("settings") { SettingsRoute(onBack = { nav.popBackStack() }) }
    }
}
