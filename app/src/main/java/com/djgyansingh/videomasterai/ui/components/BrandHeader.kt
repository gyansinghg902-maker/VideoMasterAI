
package com.djgyansingh.videomasterai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import com.djgyansingh.videomasterai.R
import com.djgyansingh.videomasterai.ui.theme.*

@Composable
fun BrandHeader(
    credits: Int,
    activePlan: String,
    isOnline: Boolean = true
) {
    val isFreePlan = activePlan.equals("free", ignoreCase = true) ||
            activePlan.isBlank()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(
                    id = R.drawable.dj_gyan_singh_logo
                ),
                contentDescription = "DJ Gyan Singh Official Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioObsidian)
                    .border(
                        1.5.dp,
                        DjGyanGold,
                        RoundedCornerShape(12.dp)
                    )
            )

            Spacer(Modifier.width(10.dp))

            Column {
                Text(
                    text = "Video Master AI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "by DJ Gyan Singh",
                    style = MaterialTheme.typography.labelSmall,
                    color = DjGyanGold
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isOnline) Color(0xFF064E3B)
                else Color(0xFF451A03),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isOnline) Color(0xFF10B981)
                    else DjGyanGold
                )
            ) {
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    color = if (isOnline) Color(0xFFA7F3D0)
                    else DjGyanGold,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(
                        horizontal = 8.dp,
                        vertical = 5.dp
                    )
                )
            }

            Surface(
                color = StudioElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    RoyalPurple.copy(alpha = 0.4f)
                )
            ) {
                Text(
                    text = if (isFreePlan) "$credits Cr" else "PRO",
                    color = DjGyanGold,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 6.dp
                    )
                )
            }
        }
    }
}

@Composable
fun StudioSplashOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(
                    id = R.drawable.dj_gyan_singh_logo
                ),
                contentDescription = "Video Master AI by DJ Gyan Singh",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(StudioObsidian)
                    .border(
                        2.dp,
                        DjGyanGold,
                        RoundedCornerShape(24.dp)
                    )
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Video Master AI",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )

            Text(
                text = "by DJ Gyan Singh",
                color = DjGyanGold,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
