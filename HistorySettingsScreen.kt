package com.djgyansingh.videomasterai.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.djgyansingh.videomasterai.R
import com.djgyansingh.videomasterai.model.APP_LANGUAGES
import com.djgyansingh.videomasterai.ui.theme.*
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun HistorySettingsScreen(state: EditorUiState, vm: EditorViewModel) {
    val context = LocalContext.current
    var nameDraft by remember { mutableStateOf("DJ Gyan Fan") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.dj_gyan_singh_logo),
                        contentDescription = "DJ Gyan Singh Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Video Master AI · DJ Gyan Singh", style = MaterialTheme.typography.titleMedium)
                        Text("Official Protected Branding (Uncropped)", color = DjGyanGold, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Text("Account & Auto-Save", style = MaterialTheme.typography.titleMedium)
            if (state.userName == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nameDraft, onValueChange = { nameDraft = it }, label = { Text("Name") }, modifier = Modifier.weight(1f))
                    Button(onClick = { vm.signInDemo(nameDraft) }) { Text("Sign In") }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Signed in: ${state.userName}")
                    OutlinedButton(onClick = { vm.signOut() }) { Text("Sign Out") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Automatic Project Saving")
                Switch(checked = state.autoSaveEnabled, onCheckedChange = { vm.setAutoSave(it) })
            }
        }

        item {
            Text("Language (10 Indian & International)", style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                APP_LANGUAGES.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { opt ->
                            FilterChip(
                                selected = state.languageCode == opt.code,
                                onClick = { vm.setLanguage(opt.code) },
                                label = { Text(opt.nativeName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item { Text("Exported Video History (${state.exportHistory.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.exportHistory) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title)
                        Text("${item.resolution.label} · ${item.ratio.label}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "video/mp4")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Play Video"))
                    }) {
                        Text("Play")
                    }
                }
            }
        }
    }
}
