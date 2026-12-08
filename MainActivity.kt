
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.auth.FirebaseAuthService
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

    var authenticated by remember {
        mutableStateOf(FirebaseAuthService.isLoggedIn())
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.restoreLocalState(context)
        delay(1200)
        showSplash = false
    }

    LaunchedEffect(
        state.title,
        state.ratio,
        state.languageCode,
        state.credits,
        state.activePlan,
        state.autoSaveEnabled
    ) {
        vm.saveLocalState(context)
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        vm.setNetworkStatus(isInternetAvailable(cm))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }

            override fun onLost(network: Network) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                vm.setNetworkStatus(isInternetAvailable(cm))
            }
        }

        runCatching {
            cm.registerDefaultNetworkCallback(callback)
        }

        onDispose {
            runCatching {
                cm.unregisterNetworkCallback(callback)
            }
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

    if (!authenticated) {
        FirebaseLoginScreen(
            onLoginSuccess = { email ->
                authenticated = true
                vm.signInDemo(email)
            }
        )
        return
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },

        topBar = {
            Column {
                BrandHeader(
                    credits = state.credits,
                    activePlan = state.activePlan,
                    isOnline = state.isOnline
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            FirebaseAuthService.signOut()
                            authenticated = false
                            activeTab = 0
                            vm.signOut()
                        }
                    ) {
                        Icon(
                            Icons.Default.Logout,
                            contentDescription = "Logout"
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Logout")
                    }
                }
            }
        },

        bottomBar = {
            NavigationBar(containerColor = StudioSurface) {

                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = {
                        Icon(Icons.Default.Home, contentDescription = "Home")
                    },
                    label = { Text("Home") }
                )

                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = {
                        Icon(Icons.Default.Movie, contentDescription = "Editor")
                    },
                    label = { Text("Editor") }
                )

                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Studio")
                    },
                    label = { Text("AI") }
                )

                NavigationBarItem(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    icon = {
                        Icon(Icons.Default.EmojiEmotions, contentDescription = "Memes")
                    },
                    label = { Text("Memes") }
                )

                NavigationBarItem(
                    selected = activeTab == 4,
                    onClick = { activeTab = 4 },
                    icon = {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = "Plans")
                    },
                    label = { Text("Plans") }
                )

                NavigationBarItem(
                    selected = activeTab == 5,
                    onClick = { activeTab = 5 },
                    icon = {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    },
                    label = { Text("More") }
                )
            }
        }
    ) { padding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {

            when (activeTab) {

                0 -> HomeScreen(
                    selectedRatio = state.ratio,
                    clipCount = state.clips.size,
                    onSelectRatio = { vm.setRatio(it) },
                    onImportVideos = { uris ->
                        uris.forEachIndexed { idx, uri ->
                            vm.importClip(
                                context,
                                uri,
                                "Clip ${state.clips.size + idx + 1}"
                            )
                        }
                    },
                    onApplyTemplate = { tpl ->
                        vm.applyTemplate(tpl)
                    },
                    onNavigateTab = { activeTab = it }
                )

                1 -> EditorScreen(
                    state = state,
                    vm = vm
                )

                2 -> AIVideoStudioScreen(
                    state = state,
                    vm = vm,
                    onOpenEditor = { activeTab = 1 }
                )

                3 -> MemeStudioScreen()

                4 -> PlansCreditsScreen(
                    currentCredits = state.credits,
                    activePlan = state.activePlan,
                    onPurchase = { tier ->
                        vm.purchaseTier(tier)
                    }
                )

                5 -> HistorySettingsScreen(
                    state = state,
                    vm = vm
                )
            }
        }
    }
}

@Composable
fun FirebaseLoginScreen(
    onLoginSuccess: (String) -> Unit
) {
    var isSignup by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Icon(
            Icons.Default.Movie,
            contentDescription = "Video Master AI",
            modifier = Modifier.size(65.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "VIDEO MASTER AI",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            "by DJ Gyan Singh",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(28.dp))

        Text(
            if (isSignup) "Create Your Account" else "Welcome Back",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(20.dp))

        if (isSignup) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            leadingIcon = {
                Icon(Icons.Default.Email, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            leadingIcon = {
                Icon(Icons.Default.Lock, contentDescription = null)
            },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(18.dp))

        if (message.isNotBlank()) {
            Text(
                message,
                color = if (errorMessage)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(12.dp))
        }

        Button(
            onClick = {
                if (loading) return@Button

                loading = true
                message = ""

                if (isSignup) {
                    FirebaseAuthService.signUp(
                        name = name,
                        email = email,
                        password = password
                    ) { success, result ->

                        loading = false
                        message = result
                        errorMessage = !success

                        if (success) {
                            onLoginSuccess(email.trim())
                        }
                    }
                } else {
                    FirebaseAuthService.signIn(
                        email = email,
                        password = password
                    ) { success, result ->

                        loading = false
                        message = result
                        errorMessage = !success

                        if (success) {
                            onLoginSuccess(email.trim())
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !loading
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(if (isSignup) "CREATE ACCOUNT" else "LOGIN")
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = {
                isSignup = !isSignup
                message = ""
            }
        ) {
            Text(
                if (isSignup)
                    "Already have an account? Login"
                else
                    "New user? Create Account"
            )
        }

        if (!isSignup) {
            TextButton(
                onClick = {
                    if (email.isBlank()) {
                        message = "Enter your email first"
                        errorMessage = true
                    } else {
                        loading = true

                        FirebaseAuthService.resetPassword(email) {
                                success, result ->

                            loading = false
                            message = result
                            errorMessage = !success
                        }
                    }
                },
                enabled = !loading
            ) {
                Text("Forgot Password?")
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "New accounts receive 5 free credits.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
