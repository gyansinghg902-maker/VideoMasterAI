
package com.djgyansingh.videomasterai

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.auth.FirebaseAuthService
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.ui.components.BrandHeader
import com.djgyansingh.videomasterai.ui.components.StudioSplashOverlay
import com.djgyansingh.videomasterai.ui.screens.EditorScreen
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import kotlinx.coroutines.delay

private val Purple = Color(0xFF8B5CF6)
private val DarkBackground = Color(0xFF100B1D)
private val PanelBackground = Color(0xFF211832)

@Composable
fun VideoMasterRoot(
    vm: EditorViewModel = viewModel()
) {
    val context = LocalContext.current

    var showSplash by remember { mutableStateOf(true) }

    var authenticated by remember {
        mutableStateOf(FirebaseAuthService.isLoggedIn())
    }

    var credits by remember { mutableIntStateOf(5) }
    var activePlan by remember { mutableStateOf("free") }

    val editorState by vm.uiState.collectAsState()

    LaunchedEffect(Unit) {
        vm.attachContextAndLoadPersistedDrafts(context)
        delay(1200)
        showSplash = false
    }

    LaunchedEffect(authenticated) {
        if (authenticated) {
            FirebaseAuthService.getUserCredits { result, _ ->
                credits = result ?: 5
            }
        }
    }

    when {
        showSplash -> {
            StudioSplashOverlay()
        }

        !authenticated -> {
            FirebaseLoginScreen(
                onLoginSuccess = {
                    authenticated = true
                }
            )
        }

        else -> {
            Scaffold(
                containerColor = DarkBackground,
                topBar = {
                    BrandHeader(
                        credits = credits,
                        activePlan = activePlan,
                        isOnline = true
                    )
                }
            ) { padding ->

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DarkBackground)
                        .padding(padding)
                ) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 12.dp,
                                vertical = 6.dp
                            ),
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
                            Text(
                                "Logout",
                                color = Color.White
                            )
                        }
                    }

                    EditorScreen(
                        state = editorState,
                        vm = vm,
                        onBack = {},
                        onExport = {
                            val resolution =
                                editorState.settings.defaultResolution

                            vm.exportToMp4(
                                context = context,
                                resolution = resolution
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FirebaseLoginScreen(
    onLoginSuccess: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var isSignUp by remember { mutableStateOf(false) }
    var isForgotPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Image(
                painter = painterResource(
                    id = R.drawable.dj_gyan_singh_logo
                ),
                contentDescription = "DJ Gyan Singh Logo",
                modifier = Modifier.size(125.dp)
            )

            Spacer(Modifier.height(14.dp))

            Text(
                "Video Master AI",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Video Editor and AI Studio by DJ Gyan Singh",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.height(25.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = PanelBackground
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Text(
                        text = when {
                            isForgotPassword -> "Reset Password"
                            isSignUp -> "Create Account"
                            else -> "Welcome Back"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(20.dp))

                    if (isSignUp && !isForgotPassword) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Full Name") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, null)
                            },
                            singleLine = true
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email Address") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, null)
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),
                        singleLine = true
                    )

                    if (!isForgotPassword) {
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, null)
                            },
                            visualTransformation =
                                PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password
                            ),
                            singleLine = true
                        )
                    }

                    if (!isSignUp && !isForgotPassword) {
                        TextButton(
                            onClick = {
                                isForgotPassword = true
                                message = ""
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Forgot Password?", color = Purple)
                        }
                    }

                    if (message.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = message,
                            color = if (isError) {
                                Color(0xFFFF7777)
                            } else {
                                Color(0xFF8BE9A5)
                            }
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Button(
                        onClick = {
                            if (email.isBlank()) {
                                message = "Email भरें"
                                isError = true
                                return@Button
                            }

                            if (!isForgotPassword && password.isBlank()) {
                                message = "Password भरें"
                                isError = true
                                return@Button
                            }

                            if (isSignUp && name.isBlank()) {
                                message = "Name भरें"
                                isError = true
                                return@Button
                            }

                            loading = true
                            message = ""

                            when {
                                isForgotPassword -> {
                                    FirebaseAuthService.resetPassword(email) {
                                            success, result ->
                                        loading = false
                                        isError = !success
                                        message = result.toString()

                                        if (success) {
                                            isForgotPassword = false
                                        }
                                    }
                                }

                                isSignUp -> {
                                    FirebaseAuthService.signUp(
                                        name,
                                        email,
                                        password
                                    ) { success, result ->
                                        loading = false
                                        isError = !success
                                        message = result.toString()

                                        if (success) {
                                            onLoginSuccess()
                                        }
                                    }
                                }

                                else -> {
                                    FirebaseAuthService.signIn(
                                        email,
                                        password
                                    ) { success, result ->
                                        loading = false
                                        isError = !success
                                        message = result.toString()

                                        if (success) {
                                            onLoginSuccess()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = !loading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Purple
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = when {
                                    isForgotPassword ->
                                        "Send Reset Link"
                                    isSignUp ->
                                        "Create Account"
                                    else ->
                                        "Login"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    TextButton(
                        onClick = {
                            if (isForgotPassword) {
                                isForgotPassword = false
                            } else {
                                isSignUp = !isSignUp
                            }
                            message = ""
                            isError = false
                        }
                    ) {
                        Text(
                            text = when {
                                isForgotPassword -> "Back to Login"
                                isSignUp ->
                                    "Already have an account? Login"
                                else ->
                                    "New user? Create Account"
                            },
                            color = Purple
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "© DJ Gyan Singh",
                color = Color.Gray,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
