package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val ProjectsBg = Color(0xFF100B1D)
private val ProjectsCard = Color(0xFF211832)
private val ProjectsPurple = Color(0xFF8B5CF6)
private val ProjectsGold = Color(0xFFD6B66A)
private const val PROJECTS_PREFS = "video_master_ai_projects"
private const val PROJECTS_KEY = "saved_projects"

private data class SavedProject(
    val id: String,
    val title: String,
    val uri: String,
    val updatedAt: Long
)

@Composable
fun MyProjectsFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val projects = remember { mutableStateListOf<SavedProject>() }
    var searchText by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SavedProject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<SavedProject?>(null) }

    fun reload() {
        projects.clear()
        projects.addAll(readSavedProjects(context).sortedByDescending { it.updatedAt })
    }

    fun persist() = writeSavedProjects(context, projects.toList())

    LaunchedEffect(Unit) { reload() }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            val displayName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBefore('?')
                ?.takeIf { it.isNotBlank() }
                ?: "नया वीडियो प्रोजेक्ट"
            val project = SavedProject(
                id = "${System.currentTimeMillis()}_${uri.hashCode()}",
                title = displayName,
                uri = uri.toString(),
                updatedAt = System.currentTimeMillis()
            )
            projects.add(0, project)
            persist()
            Toast.makeText(context, "प्रोजेक्ट सेव हो गया", Toast.LENGTH_SHORT).show()
        }
    }

    val filteredProjects = projects.filter {
        it.title.contains(searchText, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProjectsBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹",
                color = Color.White,
                fontSize = 34.sp,
                modifier = Modifier
                    .clickable(onClick = onBack)
                    .padding(end = 14.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "मेरे प्रोजेक्ट्स",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${projects.size} सेव किए गए प्रोजेक्ट",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
            Button(
                onClick = { videoPicker.launch(arrayOf("video/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = ProjectsPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+ जोड़ें", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(18.dp))

        Surface(
            color = ProjectsCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⌕", color = ProjectsGold, fontSize = 23.sp)
                Spacer(Modifier.size(9.dp))
                BasicTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(ProjectsGold),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (searchText.isEmpty()) {
                            Text("प्रोजेक्ट खोजें…", color = Color.Gray, fontSize = 14.sp)
                        }
                        inner()
                    }
                )
                if (searchText.isNotEmpty()) {
                    Text(
                        "✕",
                        color = Color.LightGray,
                        modifier = Modifier.clickable { searchText = "" }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("आपकी लाइब्रेरी", color = ProjectsGold, fontWeight = FontWeight.Bold)
            Text("नवीनतम पहले", color = Color.Gray, fontSize = 11.sp)
        }

        Spacer(Modifier.height(10.dp))

        if (filteredProjects.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("▣", color = ProjectsPurple, fontSize = 54.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (searchText.isBlank()) "अभी कोई प्रोजेक्ट नहीं है"
                        else "कोई मैच नहीं मिला",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "वीडियो चुनकर अपनी प्रोजेक्ट लाइब्रेरी में जोड़ें।",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { videoPicker.launch(arrayOf("video/*")) }
                    ) {
                        Text("वीडियो जोड़ें", color = ProjectsGold)
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredProjects, key = { it.id }) { project ->
                    ProjectRow(
                        project = project,
                        onOpen = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(project.uri), "video/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context, "इस वीडियो को खोला नहीं जा सका",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onRename = {
                            renameTarget = project
                            renameText = project.title
                        },
                        onDelete = { deleteTarget = project }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ProjectsCard,
            title = { Text("प्रोजेक्ट का नाम बदलें", color = Color.White) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("नाम") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameText.trim()
                    if (newName.isNotEmpty()) {
                        val index = projects.indexOfFirst { it.id == target.id }
                        if (index >= 0) {
                            projects[index] = projects[index].copy(
                                title = newName,
                                updatedAt = System.currentTimeMillis()
                            )
                            persist()
                        }
                    }
                    renameTarget = null
                }) { Text("सेव", color = ProjectsGold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("रद्द करें", color = Color.LightGray)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = ProjectsCard,
            title = { Text("प्रोजेक्ट हटाएँ?", color = Color.White) },
            text = {
                Text(
                    "“${target.title}” को इस सूची से हटाया जाएगा। मूल वीडियो फ़ाइल डिलीट नहीं होगी।",
                    color = Color.LightGray
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    projects.removeAll { it.id == target.id }
                    persist()
                    deleteTarget = null
                }) { Text("हटाएँ", color = Color(0xFFFF7777)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("रद्द करें", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
private fun ProjectRow(
    project: SavedProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ProjectsCard),
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .background(Color(0xFF35264C), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = ProjectsGold, fontSize = 22.sp)
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        project.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "अपडेट: ${formatProjectDate(project.updatedAt)}",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }
                Text(
                    "⋮",
                    color = ProjectsGold,
                    fontSize = 24.sp,
                    modifier = Modifier.clickable(onClick = onRename).padding(5.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Divider(color = Color(0xFF40334F))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onOpen) {
                    Text("▶ खोलें", color = ProjectsGold)
                }
                Row {
                    TextButton(onClick = onRename) {
                        Text("नाम बदलें", color = Color.LightGray)
                    }
                    TextButton(onClick = onDelete) {
                        Text("हटाएँ", color = Color(0xFFFF8888))
                    }
                }
            }
        }
    }
}

private fun readSavedProjects(context: Context): List<SavedProject> {
    val raw = context.getSharedPreferences(PROJECTS_PREFS, Context.MODE_PRIVATE)
        .getString(PROJECTS_KEY, null) ?: return emptyList()
    return try {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val title = item.optString("title")
                val uri = item.optString("uri")
                if (id.isNotBlank() && title.isNotBlank() && uri.isNotBlank()) {
                    add(
                        SavedProject(
                            id = id,
                            title = title,
                            uri = uri,
                            updatedAt = item.optLong("updatedAt")
                        )
                    )
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun writeSavedProjects(context: Context, projects: List<SavedProject>) {
    val array = JSONArray()
    projects.forEach { project ->
        array.put(
            JSONObject().apply {
                put("id", project.id)
                put("title", project.title)
                put("uri", project.uri)
                put("updatedAt", project.updatedAt)
            }
        )
    }
    context.getSharedPreferences(PROJECTS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(PROJECTS_KEY, array.toString())
        .apply()
}

private fun formatProjectDate(timestamp: Long): String {
    if (timestamp <= 0L) return "तारीख उपलब्ध नहीं"
    return java.text.SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        java.util.Locale("hi", "IN")
    ).format(java.util.Date(timestamp))
}
