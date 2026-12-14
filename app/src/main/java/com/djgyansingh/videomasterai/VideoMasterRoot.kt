
package com.djgyansingh.videomasterai

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.auth.FirebaseAuthService
import com.djgyansingh.videomasterai.ui.components.BrandHeader
import com.djgyansingh.videomasterai.ui.components.StudioSplashOverlay
import com.djgyansingh.videomasterai.ui.screens.EditorScreen
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import kotlinx.coroutines.delay
import org.json.JSONObject

@Composable
fun VideoMasterRoot(vm: EditorViewModel = viewModel()) {

    val context = LocalContext.current
    val state by vm.uiState.collectAsState()

    // Load saved drafts
    LaunchedEffect(context) {
        vm.attachContextAndLoadPersistedDrafts(context)
    }

    var showSplash by remember { mutableStateOf(true) }

    var authenticated by remember {
        mutableStateOf(FirebaseAuthService.isLoggedIn())
    }

    var credits by remember { mutableIntStateOf(5) }
    var activePlan by remember { mutableStateOf("free") }
    var creditMessage by remember { mutableStateOf("") }

    // Splash screen
    LaunchedEffect(Unit) {
        delay(1200)
        showSplash = false
    }

    // Load user credits
    LaunchedEffect(authenticated) {
        if (authenticated) {
            BackendApi.getCredits { response ->
                try {
                    val json = JSONObject(response)

                    if (json.has("credits")) {
                        credits = json.optInt("credits", 0)
                        activePlan = json.optString("activePlan", "free")
                        creditMessage = ""
                    } else {
                        creditMessage = json.optString(
                            "error",
                            "Credits load failed"
                        )
                    }
                } catch (_: Exception) {
                    creditMessage = "Credits response error"
                }
            }
        }
    }

    if (showSplash) {
        StudioSplashOverlay()
        return
    }

    if (!authenticated) {
        FirebaseLoginScreen(
            onLoginSuccess = {
                authenticated = true
            }
        )
        return
    }

    Scaffold(
        topBar = {
            Column {
                BrandHeader(
                    credits = credits,
                    activePlan = activePlan,
                    isOnline = true
                )

                if (creditMessage.isNotBlank()) {
                    Text(
                        text = creditMessage,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            FirebaseAuthService.signOut()
                            authenticated = false
                            credits = 5
                            activePlan = "free"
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
        }
    ) { padding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            EditorScreen(
                onBack = {
                    // Main editor back action
                },
                onExport = {
                    vm.exportToMp4(
                        context = context,
                        resolution = state.settings.defaultResolution
                    )
                }
            )
        }
    }
}

@Composable
fun FirebaseLoginScreen(
    onLoginSuccess: () -> Unit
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

        Image(
            painter = painterResource(
                id = R.drawable.dj_gyan_singh_logo
            ),
            contentDescription = "DJ Gyan Singh Original Logo",
            modifier = Modifier.size(120.dp)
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
            if (isSignup) "Create Your Account"
            else "Welcome Back",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(20.dp))

        if (isSignup) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                leadingIcon = {
                    Icon(Icons.Default.Person, null)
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
                Icon(Icons.Default.Email, null)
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
                Icon(Icons.Default.Lock, null)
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
                            onLoginSuccess()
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
                            onLoginSuccess()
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
                Text(
                    if (isSignup) "CREATE ACCOUNT"
                    else "LOGIN"
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = {
                isSignup = !isSignup
                message = ""
                errorMessage = false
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
