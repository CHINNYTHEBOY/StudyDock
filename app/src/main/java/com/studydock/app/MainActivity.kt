package com.studydock.app

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DockFile(val uri: Uri, val name: String, val mime: String)
data class DockTask(val id: Int, val title: String, val done: Boolean = false)
data class DockAlarm(val id: Int, val hour: Int, val minute: Int, val label: String, val daily: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudyDockApp() }
    }
}

@Composable
fun StudyDockApp() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf("Home") }
    val files = remember { mutableStateListOf<DockFile>() }
    val tasks = remember { mutableStateListOf<DockTask>() }
    val alarms = remember { mutableStateListOf<DockAlarm>() }
    var nextId by remember { mutableIntStateOf(1) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var taskText by remember { mutableStateOf("") }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var alarmLabel by remember { mutableStateOf("Study reminder") }
    var alarmTime by remember { mutableStateOf("07:00") }
    var daily by remember { mutableStateOf(true) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: if (mime.startsWith("image/")) "Image" else "PDF document"
            if (files.none { it.uri == uri }) files.add(DockFile(uri, name, mime))
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF315DFF), secondary = Color(0xFF18C7C8),
            tertiary = Color(0xFFB18BFF), background = Color(0xFFF3F7FF),
            surface = Color.White
        )
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFFF3F7FF))) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("STUDYDOCK", color = Color(0xFF315DFF), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                        Text(when(tab) { "Home" -> "Your space, organised."; "Upload" -> "Add your materials."; "Tasks" -> "Make today count."; "Alarms" -> "Never miss a moment."; else -> "Make it yours." },
                            fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17264B))
                    }
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE4E9FF)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF315DFF))
                    }
                }

                when (tab) {
                    "Home" -> HomeScreen(files, tasks, alarms, onOpen = { openFile(context, it) })
                    "Upload" -> UploadScreen(files, onPick = { picker.launch(arrayOf("image/*", "application/pdf")) }, onOpen = { openFile(context, it) })
                    "Tasks" -> TasksScreen(tasks, onAdd = { showTaskDialog = true }, onToggle = { id -> tasks.replaceAll { if (it.id == id) it.copy(done = !it.done) else it } }, onDelete = { id -> tasks.removeAll { it.id == id } })
                    "Alarms" -> AlarmsScreen(alarms, onAdd = { showAlarmDialog = true }, onDelete = { id -> cancelAlarm(context, id); alarms.removeAll { it.id == id } })
                    else -> SettingsScreen()
                }
                Spacer(Modifier.weight(1f))
                NavigationBar(containerColor = Color.White) {
                    listOf("Home", "Upload", "Tasks", "Alarms", "Settings").forEach { item ->
                        val icon = when(item) { "Home" -> Icons.Default.Home; "Upload" -> Icons.Default.AddCircle; "Tasks" -> Icons.Default.CheckCircle; "Alarms" -> Icons.Default.Alarm; else -> Icons.Default.Settings }
                        NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = { Icon(icon, null) }, label = { Text(item) })
                    }
                }
            }
        }

        if (showTaskDialog) AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text("New task") },
            text = { OutlinedTextField(taskText, { taskText = it }, label = { Text("What needs doing?") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (taskText.isNotBlank()) tasks.add(DockTask(nextId++, taskText.trim())); taskText = ""; showTaskDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") } }
        )

        if (showAlarmDialog) AlertDialog(
            onDismissRequest = { showAlarmDialog = false },
            title = { Text("Create alarm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(alarmLabel, { alarmLabel = it }, label = { Text("Alarm name") }, singleLine = true)
                    OutlinedTextField(alarmTime, { alarmTime = it }, label = { Text("Time (24-hour HH:mm)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(daily, { daily = it }); Text("Repeat every day")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parts = alarmTime.split(":")
                    if (parts.size == 2) {
                        val h = parts[0].toIntOrNull(); val m = parts[1].toIntOrNull()
                        if (h != null && m != null && h in 0..23 && m in 0..59) {
                            val alarm = DockAlarm(nextId++, h, m, alarmLabel.ifBlank { "StudyDock alarm" }, daily)
                            alarms.add(alarm); scheduleAlarm(context, alarm)
                            showAlarmDialog = false
                        }
                    }
                }) { Text("Save alarm") }
            },
            dismissButton = { TextButton(onClick = { showAlarmDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun HomeScreen(files: List<DockFile>, tasks: List<DockTask>, alarms: List<DockAlarm>, onOpen: (DockFile) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF315DFF), Color(0xFF18C7C8)))).padding(20.dp)) {
                Column {
                    Text("YOUR STUDY HUB", color = Color.White.copy(alpha = .8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("${files.size} documents · ${tasks.count { !it.done }} tasks left", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Keep everything within reach.", color = Color.White.copy(alpha = .9f))
                }
            }
        }
        item { SectionTitle("Your documents", "${files.size} saved") }
        if (files.isEmpty()) item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, null, tint = Color(0xFF8294C8), modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Your study materials will appear here", fontWeight = FontWeight.SemiBold)
                    Text("Upload images and PDFs from the Upload tab.", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
        items(files) { file ->
            if (file.mime.startsWith("image/")) {
                Card(Modifier.fillMaxWidth().clickable { onOpen(file) }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column {
                        AsyncImage(model = file.uri, contentDescription = file.name, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 310.dp), contentScale = ContentScale.Fit)
                        Text(file.name, Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold, color = Color(0xFF17264B))
                    }
                }
            } else {
                PdfCard(file, onOpen)
            }
        }
        item { SectionTitle("Coming up", "Today") }
        items(tasks.filter { !it.done }.take(3)) { task ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.RadioButtonUnchecked, null, tint = Color(0xFF315DFF))
                Spacer(Modifier.width(10.dp)); Text(task.title, color = Color(0xFF17264B))
            }
        }
        if (alarms.isNotEmpty()) item { Text("Next alarm: ${alarms.first().hour.toString().padStart(2,'0')}:${alarms.first().minute.toString().padStart(2,'0')} · ${alarms.first().label}", color = Color(0xFF53658D), modifier = Modifier.padding(bottom = 8.dp)) }
    }
}

@Composable
fun UploadScreen(files: List<DockFile>, onPick: () -> Unit, onOpen: (DockFile) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color(0xFFE5ECFF)).clickable { onPick() }.padding(28.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.CloudUpload, null, tint = Color(0xFF315DFF), modifier = Modifier.size(48.dp))
                Text("Upload images & PDFs", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF17264B))
                Text("Choose one or more files from your device", color = Color(0xFF64749A), fontSize = 12.sp)
            }
        }
        Text("Recently added", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        files.forEach { PdfOrImageRow(it, onOpen) }
    }
}

@Composable
fun PdfOrImageRow(file: DockFile, onOpen: (DockFile) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { onOpen(file) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (file.mime.startsWith("image/")) Icons.Default.Image else Icons.Default.PictureAsPdf, null, tint = Color(0xFF315DFF))
        Spacer(Modifier.width(12.dp)); Text(file.name, Modifier.weight(1f), fontWeight = FontWeight.Medium, color = Color(0xFF17264B))
        Icon(Icons.Default.OpenInNew, null, tint = Color.Gray)
    }
}

@Composable
fun PdfCard(file: DockFile, onOpen: (DockFile) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onOpen(file) }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFFFE8EF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFE44F7A), modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(file.name, fontWeight = FontWeight.Bold, color = Color(0xFF17264B))
                Text("PDF document · Tap to view", color = Color.Gray, fontSize = 12.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
        }
    }
}

@Composable
fun TasksScreen(tasks: List<DockTask>, onAdd: () -> Unit, onToggle: (Int) -> Unit, onDelete: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add a task") }
        Spacer(Modifier.height(14.dp))
        tasks.forEach { task ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(task.done, { onToggle(task.id) })
                Text(task.title, Modifier.weight(1f), color = Color(0xFF17264B))
                IconButton(onClick = { onDelete(task.id) }) { Icon(Icons.Default.DeleteOutline, null, tint = Color.Gray) }
            }
        }
        if (tasks.isEmpty()) Text("No tasks yet. Add one to get started.", color = Color.Gray)
    }
}

@Composable
fun AlarmsScreen(alarms: List<DockAlarm>, onAdd: () -> Unit, onDelete: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.AlarmAdd, null); Spacer(Modifier.width(8.dp)); Text("Create alarm") }
        Spacer(Modifier.height(16.dp))
        alarms.forEach { alarm ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${alarm.hour.toString().padStart(2,'0')}:${alarm.minute.toString().padStart(2,'0')}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF315DFF))
                    Text("${alarm.label} · ${if (alarm.daily) "Daily" else "Once"}", color = Color.Gray, fontSize = 12.sp)
                }
                IconButton(onClick = { onDelete(alarm.id) }) { Icon(Icons.Default.DeleteOutline, null) }
            }
        }
        if (alarms.isEmpty()) Text("No alarms scheduled.", color = Color.Gray)
    }
}

@Composable
fun SettingsScreen() {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Y2K blue · aqua · lilac", color = Color(0xFF53658D))
        Text("StudyDock stores your documents and tasks locally on this device.", color = Color.Gray)
        Text("Version 1.0.0", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
fun SectionTitle(title: String, trailing: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF17264B))
        Text(trailing, color = Color(0xFF7181A8), fontSize = 12.sp)
    }
}

fun openFile(context: Context, file: DockFile) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(file.uri, file.mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try { context.startActivity(intent) } catch (_: Exception) {
        android.widget.Toast.makeText(context, "No app found to open this file.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

fun scheduleAlarm(context: Context, alarm: DockAlarm) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, AlarmReceiver::class.java).putExtra("label", alarm.label).putExtra("id", alarm.id)
    val pending = PendingIntent.getBroadcast(context, alarm.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, alarm.hour); set(Calendar.MINUTE, alarm.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
    }
    if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
        val settings = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settings)
        return
    }
    if (Build.VERSION.SDK_INT >= 23) manager.setAlarmClock(AlarmManager.AlarmClockInfo(calendar.timeInMillis, pending), pending)
    else manager.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
}

fun cancelAlarm(context: Context, id: Int) {
    val intent = Intent(context, AlarmReceiver::class.java)
    val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
}
