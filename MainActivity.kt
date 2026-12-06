package com.djgyansingh.videomasterai

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.ui.components.BrandHeader
import com.djgyansingh.videomasterai.ui.components.StudioSplashOverlay
import com.djgyansingh.videomasterai.ui.screens.*
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.VideoMasterTheme
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VideoMasterTheme {
                VideoMasterRoot()
            }
        }
    }
}

private fun isInternetAvailable(cm: ConnectivityManager): Boolean {
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@Composable
fun VideoMasterRoot(vm: EditorViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var showSplash by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.restoreLocalState(context)
        delay(1200)
        showSplash = false
    }

    LaunchedEffect(state.title, state.ratio, state.languageCode, state.credits, state.activePlan, state.autoSaveEnabled) {
        vm.saveLocalState(context)
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        vm.setNetworkStatus(isInternetAvailable(cm))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }

            override fun onLost(network: Network) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearStatus()
        }
    }

    if (showSplash) {
        StudioSplashOverlay()
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = { BrandHeader(credits = state.credits, activePlan = state.activePlan, isOnline = state.isOnline) },
        bottomBar = {
            NavigationBar(containerColor = StudioSurface) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Default.Movie, contentDescription = "Editor") },
                    label = { Text("Editor") }
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "AI Studio") },
                    label = { Text("AI") }
                )
                NavigationBarItem(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    icon = { Icon(Icons.Default.EmojiEmotions, contentDescription = "Memes") },
                    label = { Text("Memes") }
                )
                NavigationBarItem(
                    selected = activeTab == 4,
                    onClick = { activeTab = 4 },
                    icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = "Plans") },
                    label = { Text("Plans") }
                )
                NavigationBarItem(
                    selected = activeTab == 5,
                    onClick = { activeTab = 5 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("More") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                0 -> HomeScreen(
                    selectedRatio = state.ratio,
                    clipCount = state.clips.size,
                    onSelectRatio = { vm.setRatio(it) },
                    onImportVideos = { uris ->
                        uris.forEachIndexed { idx, uri -> vm.importClip(context, uri, "Clip ${state.clips.size + idx + 1}") }
                    },
                    onApplyTemplate = { tpl -> vm.applyTemplate(tpl) },
                    onNavigateTab = { activeTab = it }
                )
                1 -> EditorScreen(state = state, vm = vm)
                2 -> AIVideoStudioScreen(state = state, vm = vm, onOpenEditor = { activeTab = 1 })
                3 -> MemeStudioScreen()
                4 -> PlansCreditsScreen(
                    currentCredits = state.credits,
                    activePlan = state.activePlan,
                    onPurchase = { tier -> vm.purchaseTier(tier) }
                )
                5 -> HistorySettingsScreen(state = state, vm = vm)
            }
        }
    }
}
