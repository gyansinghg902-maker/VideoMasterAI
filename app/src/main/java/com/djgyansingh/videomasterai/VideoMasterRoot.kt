
package com.djgyansingh.videomasterai

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.djgyansingh.videomasterai.billing.BillingState
import com.djgyansingh.videomasterai.export.ExportScreen
import com.djgyansingh.videomasterai.settings.SettingsScreen
import com.djgyansingh.videomasterai.ui.billing.BillingAndCreditsScreen
import com.djgyansingh.videomasterai.ui.components.BrandHeader
import com.djgyansingh.videomasterai.ui.components.StudioSplashOverlay
import com.djgyansingh.videomasterai.ui.screens.AISongStudioScreen
import com.djgyansingh.videomasterai.ui.screens.DJRemixStudioScreen
import com.djgyansingh.videomasterai.ui.screens.EditorScreen
import com.djgyansingh.videomasterai.ui.screens.ProAudioEditorScreen
import com.djgyansingh.videomasterai.ui.screens.SocialMediaStudioScreen
import com.djgyansingh.videomasterai.ui.screens.VideoEditorFeatureScreen
import com.djgyansingh.videomasterai.ui.screens.VideoBackgroundRemoverFeatureScreen
import com.djgyansingh.videomasterai.ui.screens.EffectsFiltersScreen
import com.djgyansingh.videomasterai.ui.screens.TransitionsStudioScreen
import com.djgyansingh.videomasterai.ui.screens.TextSubtitleEditorScreen
import com.djgyansingh.videomasterai.ui.screens.ThumbnailMakerScreen
import com.djgyansingh.videomasterai.ui.screens.VideoCompressorScreen
import com.djgyansingh.videomasterai.ui.screens.VideoConverterScreen
import com.djgyansingh.videomasterai.ui.screens.VideoHistoryFeatureScreen
import com.djgyansingh.videomasterai.ui.screens.MyProjectsFeatureScreen
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import kotlinx.coroutines.delay
import org.json.JSONObject

private val Purple = Color(0xFF8B5CF6)
private val Gold = Color(0xFFD6B66A)
private val DarkBackground = Color(0xFF100B1D)
private val PanelBackground = Color(0xFF211832)

private fun Context.findActivity(): Activity? {
    var current: Context? = this

    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }

    return current as? Activity
}

private data class StudioTool(
    val name: String,
    val icon: String
)

private val studioTools = listOf(
    StudioTool("AI Song Generator", "🎵"),
    StudioTool("DJ Remix Studio", "🎧"),
    StudioTool("Pro Audio Editor", "🎚️"),
    StudioTool("Video Editor", "🎬"),
    StudioTool("Video Background Remover", "✂️"),
    StudioTool("Effects & Filters", "✨"),
    StudioTool("Transitions Studio", "🔀"),
    StudioTool("Text & Subtitle Editor", "🔤"),
    StudioTool("Thumbnail Maker", "🖼️"),
    StudioTool("Video Compressor", "📦"),
    StudioTool("Video Converter", "🔄"),
    StudioTool("Video History", "🕘"),
    StudioTool("My Projects", "📁"),
    StudioTool("Export Studio", "📤"),
    StudioTool("Wallet & Credits", "💳"),
    StudioTool("Subscription & Plans", "👑"),
    StudioTool("Settings", "⚙️"),
    StudioTool("Social Media Title & Hashtag Studio", "#️⃣")
)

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
    var subscriptionExpiryEpochMs by remember {
        mutableLongStateOf(0L)
    }

    var showHome by remember { mutableStateOf(true) }
    var selectedTool by remember {
        mutableStateOf("Video Editor")
    }

    val editorState by vm.uiState.collectAsState()

    fun refreshAccountState() {
        if (!FirebaseAuthService.isLoggedIn()) return

        if (FirebaseAuthService.isOwner()) {
            credits = 0
            activePlan = "owner"
            subscriptionExpiryEpochMs = Long.MAX_VALUE
            return
        }

        BackendApi.get("/api/credits") { response ->
            try {
                val json = JSONObject(response)

                if (json.has("error")) {
                    throw IllegalStateException(
                        json.optString("error")
                    )
                }

                credits = json.optInt(
                    "credits",
                    credits
                ).coerceAtLeast(0)

                activePlan = json.optString(
                    "activePlan",
                    "free"
                ).ifBlank { "free" }

                subscriptionExpiryEpochMs = json.optLong(
                    "unlimitedUntilEpochMs",
                    0L
                )
            } catch (_: Exception) {
                FirebaseAuthService.getUserCredits { result, _ ->
                    credits = result ?: credits
                    activePlan = "free"
                    subscriptionExpiryEpochMs = 0L
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.attachContextAndLoadPersistedDrafts(context)
        delay(1200)
        showSplash = false
    }

    LaunchedEffect(authenticated) {
        if (authenticated) {
            refreshAccountState()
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
                    showHome = true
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
                    if (showHome) {
                        VideoMasterHomeScreen(
                            credits = credits,
                            activePlan = activePlan,
                            onOpen = { tool ->
                                selectedTool = tool
                                showHome = false
                            },
                            onLogout = {
                                FirebaseAuthService.signOut()
                                authenticated = false
                                credits = 5
                                activePlan = "free"
                                subscriptionExpiryEpochMs = 0L
                                showHome = true
                            }
                        )
                    } else {
                        when (selectedTool) {

                            "AI Song Generator" -> {
                                AISongStudioScreen(
                                    onBack = {
                                        showHome = true
                                    }
                                )
                            }

                            "DJ Remix Studio" -> {
                                DJRemixStudioScreen(
                                    onBack = {
                                        showHome = true
                                    }
                                )
                            }

                            "Pro Audio Editor" -> {
                                ProAudioEditorScreen(
                                    onBack = {
                                        showHome = true
                                    }
                                )
                            }

                            "Export Studio" -> {
                                ExportScreen(
                                    onBackClick = {
                                        showHome = true
                                    }
                                )
                            }

                            "Settings" -> {
                                SettingsScreen(
                                    onBackClick = {
                                        showHome = true
                                    }
                                )
                            }

                            "Wallet & Credits",
                            "Subscription & Plans" -> {

                                BillingAndCreditsScreen(
                                    billingState = BillingState(
                                        isOwnerFreeAccess =
                                            FirebaseAuthService.isOwner(),

                                        creditBalance = credits,

                                        subscriptionExpiryEpochMs =
                                            subscriptionExpiryEpochMs,

                                        activePlanTitle = when (activePlan) {
                                            "p_200" ->
                                                "Unlimited Monthly"

                                            "p_999" ->
                                                "Unlimited Yearly"

                                            "owner" ->
                                                "Owner Free Unlimited"

                                            else ->
                                                activePlan.takeIf {
                                                    it != "free"
                                                }
                                        }
                                    ),

                                    onBack = {
                                        showHome = true
                                    },

                                    onSelectCreditPack = { offer ->

                                        val planId = when (offer.id) {
                                            "pack_20" -> "p_20"
                                            "pack_50" -> "p_50"
                                            "pack_100" -> "p_100"
                                            "pack_150" -> "p_150"
                                            else -> ""
                                        }

                                        val activity =
                                            context.findActivity()

                                        if (FirebaseAuthService.isOwner()) {
                                            Toast.makeText(
                                                context,
                                                "Owner को सभी सुविधाएँ मुफ्त हैं।",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else if (
                                            planId.isBlank() ||
                                            activity == null
                                        ) {
                                            Toast.makeText(
                                                context,
                                                "Payment शुरू नहीं हो पाया।",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            RazorpayPaymentManager.startPayment(
                                                activity,
                                                planId
                                            ) { success, message ->

                                                Toast.makeText(
                                                    context,
                                                    message,
                                                    Toast.LENGTH_LONG
                                                ).show()

                                                if (success) {
                                                    refreshAccountState()
                                                }
                                            }
                                        }
                                    },

                                    onSelectUnlimitedPlan = { offer ->

                                        val planId = when (offer.id) {
                                            "sub_200_1m" -> "p_200"
                                            "sub_999_1y" -> "p_999"
                                            else -> ""
                                        }

                                        val activity =
                                            context.findActivity()

                                        if (FirebaseAuthService.isOwner()) {
                                            Toast.makeText(
                                                context,
                                                "Owner को Unlimited access पहले से है।",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else if (
                                            planId.isBlank() ||
                                            activity == null
                                        ) {
                                            Toast.makeText(
                                                context,
                                                "Payment शुरू नहीं हो पाया।",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            RazorpayPaymentManager.startPayment(
                                                activity,
                                                planId
                                            ) { success, message ->

                                                Toast.makeText(
                                                    context,
                                                    message,
                                                    Toast.LENGTH_LONG
                                                ).show()

                                                if (success) {
                                                    refreshAccountState()
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            "Social Media Title & Hashtag Studio" -> {
                                SocialMediaStudioScreen(
                                    onBack = {
                                        showHome = true
                                    }
                                )
                            }

                            "Video Editor" -> VideoEditorFeatureScreen { showHome = true }
                            "Video Background Remover" -> VideoBackgroundRemoverFeatureScreen(onBack = { showHome = true })
                            "Effects & Filters" -> EffectsFiltersScreen { showHome = true }
                            "Transitions Studio" -> TransitionsStudioScreen { showHome = true }
                            "Text & Subtitle Editor" -> TextSubtitleEditorScreen { showHome = true }
                            "Thumbnail Maker" -> ThumbnailMakerScreen { showHome = true }
                            "Video Compressor" -> VideoCompressorScreen { showHome = true }
                            "Video Converter" -> VideoConverterScreen { showHome = true }
                            "Video History" -> VideoHistoryFeatureScreen { showHome = true }
                            "My Projects" -> MyProjectsFeatureScreen { showHome = true }

                            else -> {
                                StudioFeatureRoute(
                                    toolName = selectedTool,
                                    onBack = {
                                        showHome = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoMasterHomeScreen(
    credits: Int,
    activePlan: String,
    onOpen: (String) -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "DJ GYAN SINGH",
                    color = Gold,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "ALL-IN-ONE PRO STUDIO",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            TextButton(onClick = onLogout) {
                Text(
                    "Logout",
                    color = Color.White
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    PanelBackground,
                    RoundedCornerShape(12.dp)
                )
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Credits: $credits",
                color = Gold,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Plan: $activePlan",
                color = Color.White
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "VIDEO MASTER AI",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold
        )

        Text(
            "आपका All-in-One Creative Studio",
            color = Color.LightGray
        )

        Spacer(Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = studioTools,
                key = { it.name }
            ) { tool ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .clickable {
                            onOpen(tool.name)
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = PanelBackground
                    ),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 3.dp
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            tool.icon,
                            style = MaterialTheme.typography.headlineMedium
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            tool.name,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioFeatureRoute(
    toolName: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹ Home", color = Purple)
        }

        Spacer(Modifier.height(24.dp))

        Text(
            toolName,
            color = Gold,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        Text(
            "Welcome to $toolName",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "इस फीचर का वास्तविक module अभी integrate करना बाकी है।",
            color = Color.LightGray
        )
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
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null
                                )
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
                            Icon(
                                Icons.Default.Email,
                                contentDescription = null
                            )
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
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null
                                )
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
                            Text(
                                "Forgot Password?",
                                color = Purple
                            )
                        }
                    }

                    if (message.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))

                        Text(
                            message,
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

                            if (
                                !isForgotPassword &&
                                password.isBlank()
                            ) {
                                message = "Password भरें"
                                isError = true
                                return@Button
                            }

                            if (
                                isSignUp &&
                                name.isBlank()
                            ) {
                                message = "Name भरें"
                                isError = true
                                return@Button
                            }

                            loading = true
                            message = ""
                            isError = false

                            when {
                                isForgotPassword -> {
                                    FirebaseAuthService.resetPassword(
                                        email
                                    ) { success, result ->

                                        loading = false
                                        isError = !success
                                        message = result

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
                                        message = result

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
                                        message = result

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
                                isForgotPassword ->
                                    "Back to Login"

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
