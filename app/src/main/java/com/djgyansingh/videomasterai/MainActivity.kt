package com.djgyansingh.videomasterai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.Track
import com.djgyansingh.videomasterai.ui.editor.VideoMasterEditorScreen
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import com.djgyansingh.videomasterai.ui.theme.VideoMasterTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            VideoMasterTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    VideoMasterRoot()
                }
            }
        }
    }
}

private enum class RootScreen {
    EDITOR,
    AI_GENERATOR,
    BILLING,
    EXPORT
}

@Composable
fun VideoMasterRoot(
    modifier: Modifier = Modifier
) {
    val billingManager = remember { BillingManager() }
    val billingState by billingManager.state.collectAsState()
    var currentScreen by remember { mutableStateOf(RootScreen.EDITOR) }

    val initialTimeline = remember {
        TimelineState(
            tracks = listOf(
                Track(
                    id = "v1",
                    label = "Main Video",
                    clips = listOf(
                        Clip(
                            id = "clip_1",
                            label = "Main Clip",
                            startTimeMs = 0L,
                            endTimeMs = 15_000L,
                            durationMs = 15_000L
                        )
                    )
                ),
                Track(id = "pip1", label = "PIP / Mask", clips = emptyList()),
                Track(id = "txt1", label = "Captions", clips = emptyList())
            ),
            beatMarkersMs = emptyList()
        )
    }

    when (currentScreen) {
        RootScreen.EDITOR -> {
            VideoMasterEditorScreen(
                timelineState = initialTimeline,
                billingState = billingState,
                onOpenAiGenerator = { currentScreen = RootScreen.AI_GENERATOR },
                onOpenBillingScreen = { currentScreen = RootScreen.BILLING },
                onOpenExportScreen = { currentScreen = RootScreen.EXPORT },
                modifier = modifier
            )
        }

        RootScreen.AI_GENERATOR -> {
            RootSubScreen(
                title = "AI Video & Smart Studio",
                subtitle = "Text-to-Video, Image-to-Video, Smart Cut & Auto Captions",
                onBack = { currentScreen = RootScreen.EDITOR },
                modifier = modifier
            )
        }

        RootScreen.BILLING -> {
            RootSubScreen(
                title = "Credits & Unlimited Plans",
                subtitle = "Owner Free Access: ${billingState.isOwnerFreeAccess} | Packs: ₹20/₹50/₹100/₹150 | Unlimited: ₹200 (1m) / ₹999 (1y)",
                onBack = { currentScreen = RootScreen.EDITOR },
                modifier = modifier
            )
        }

        RootScreen.EXPORT -> {
            RootSubScreen(
                title = "Media3 Video Export",
                subtitle = "High-FPS / 1080p-4K Export Pipeline",
                onBack = { currentScreen = RootScreen.EDITOR },
                modifier = modifier
            )
        }
    }
}

@Composable
private fun RootSubScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Back to Editor", color = TextPrimary)
            }
            Button(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalPurple,
                    contentColor = Color.White
                )
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}
