package com.studydock.app

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private val Blue = Color(0xFF315DFF)
private val Aqua = Color(0xFF18C7C8)
private val Lilac = Color(0xFFB18BFF)
private val LightBg = Color(0xFFF2F6FF)
private val DarkBg = Color(0xFF10172B)
private val LightInk = Color(0xFF17264B)
private val DarkInk = Color(0xFFEAF0FF)

data class DockFile(val uri: Uri, val name: String, val mime: String)
data class DockTask(val id: Int, val title: String, val done: Boolean = false, val priority: String = "Normal", val due: String = "")
data class DockAlarm(val id: Int, val hour: Int, val minute: Int, val label: String, val daily: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { StudyDockApp() } }
}

@Composable
fun StudyDockApp() {
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val prefs = remember { context.getSharedPreferences("studydock", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf("Home") }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    val files = remember { mutableStateListOf<DockFile>().apply { addAll(loadFiles(prefs)) } }
    val tasks = remember { mutableStateListOf<DockTask>().apply { addAll(loadTasks(prefs)) } }
    val alarms = remember { mutableStateListOf<DockAlarm>().apply { addAll(loadAlarms(prefs)) } }
    var nextId by remember { mutableIntStateOf((tasks.map { it.id } + alarms.map { it.id }).maxOrNull()?.plus(1) ?: 1) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var taskText by remember { mutableStateOf("") }
    var taskPriority by remember { mutableStateOf("Normal") }
    var taskDue by remember { mutableStateOf("") }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var alarmLabel by remember { mutableStateOf("Study reminder") }
    var alarmTime by remember { mutableStateOf("07:00") }
    var daily by remember { mutableStateOf(true) }

    fun saveAll() { saveFiles(prefs, files); saveTasks(prefs, tasks); saveAlarms(prefs, alarms); prefs.edit().putBoolean("dark", dark).apply() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = queryName(context, uri) ?: if (mime.startsWith("image/")) "Image" else "PDF document"
            if (files.none { it.uri == uri }) files.add(DockFile(uri, name, mime))
        }
        saveAll()
    }
    val colors = if (dark) darkColorScheme(primary = Color(0xFF8DA5FF), secondary = Aqua, tertiary = Lilac, background = DarkBg, surface = Color(0xFF1A2440))
        else lightColorScheme(primary = Blue, secondary = Aqua, tertiary = Lilac, background = LightBg, surface = Color.White)

    MaterialTheme(colorScheme = colors) {
        val bg = if (dark) DarkBg else LightBg
        val ink = if (dark) DarkInk else LightInk
        Scaffold(containerColor = bg, bottomBar = {
            NavigationBar(containerColor = if (dark) Color(0xFF18223B) else Color.White, tonalElevation = 8.dp) {
                listOf("Home", "Upload", "Tasks", "Alarms", "Settings").forEach { item ->
                    val icon = when (item) { "Home" -> Icons.Default.Home; "Upload" -> Icons.Default.CloudUpload; "Tasks" -> Icons.Default.CheckCircle; "Alarms" -> Icons.Default.Alarm; else -> Icons.Default.Settings }
                    NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = { Icon(icon, null) }, label = { Text(item, fontSize = 10.sp) }, alwaysShowLabel = true)
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("STUDYDOCK", color = if (dark) Color(0xFF9CB0FF) else Blue, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                        Text(when (tab) { "Home" -> "Your space, organised."; "Upload" -> "Add your materials."; "Tasks" -> "Make today count."; "Alarms" -> "Never miss a moment."; else -> "Make it yours." }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
                    }
                    Box(Modifier.size(42.dp).clip(CircleShape).background(if (dark) Color(0xFF26365E) else Color(0xFFE4E9FF)), contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = if (dark) Color(0xFFB8C7FF) else Blue) }
                }
                AnimatedContent(targetState = tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab-transition", modifier = Modifier.weight(1f)) { page ->
                    when (page) {
                        "Home" -> HomeScreen(files, tasks, alarms, dark, onOpen = { openFile(context, it) }, onGo = { tab = it })
                        "Upload" -> UploadScreen(files, dark, onPick = { picker.launch(arrayOf("image/*", "application/pdf")) }, onOpen = { openFile(context, it) }, onRemove = { file -> files.remove(file); saveAll() })
                        "Tasks" -> TasksScreen(tasks, dark, onAdd = { showTaskDialog = true }, onToggle = { id -> val i = tasks.indexOfFirst { it.id == id }; if (i >= 0) tasks[i] = tasks[i].copy(done = !tasks[i].done); saveAll() }, onDelete = { id -> tasks.removeAll { it.id == id }; saveAll() }, onMove = { from, to -> if (from in tasks.indices && to in tasks.indices) { val item = tasks.removeAt(from); tasks.add(to, item); saveAll() } })
                        "Alarms" -> AlarmsScreen(alarms, dark, onAdd = { showAlarmDialog = true }, onDelete = { id -> cancelAlarm(context, id); alarms.removeAll { it.id == id }; saveAll() })
                        else -> SettingsScreen(dark, onDarkChange = { dark = it; saveAll() })
                    }
                }
            }
        }
        if (showTaskDialog) AlertDialog(onDismissRequest = { showTaskDialog = false }, title = { Text("New task") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(taskText, { taskText = it }, label = { Text("What needs doing?") }, singleLine = true)
                Text("Priority", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Low", "Normal", "High").forEach { FilterChip(selected = taskPriority == it, onClick = { taskPriority = it }, label = { Text(it) }) } }
                OutlinedTextField(taskDue, { taskDue = it }, label = { Text("Due date (e.g. 24 Dec)") }, singleLine = true)
            }
        }, confirmButton = { TextButton(onClick = { if (taskText.isNotBlank()) { tasks.add(DockTask(nextId++, taskText.trim(), priority = taskPriority, due = taskDue.trim())); saveAll() }; taskText = ""; taskDue = ""; taskPriority = "Normal"; showTaskDialog = false }) { Text("Add task") } }, dismissButton = { TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") } })
        if (showAlarmDialog) AlertDialog(onDismissRequest = { showAlarmDialog = false }, title = { Text("Create alarm") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(alarmLabel, { alarmLabel = it }, label = { Text("Alarm name") }, singleLine = true)
                OutlinedTextField(alarmTime, { alarmTime = it }, label = { Text("Time (24-hour HH:mm)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(daily, { daily = it }); Text("Repeat every day") }
            }
        }, confirmButton = { TextButton(onClick = {
            val p = alarmTime.split(":"); val h = p.getOrNull(0)?.toIntOrNull(); val m = p.getOrNull(1)?.toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) { val a = DockAlarm(nextId++, h, m, alarmLabel.ifBlank { "StudyDock alarm" }, daily); alarms.add(a); scheduleAlarm(context, a); saveAll(); showAlarmDialog = false }
        }) { Text("Save alarm") } }, dismissButton = { TextButton(onClick = { showAlarmDialog = false }) { Text("Cancel") } })
    }
}

@Composable
fun HomeScreen(files: List<DockFile>, tasks: List<DockTask>, alarms: List<DockAlarm>, dark: Boolean, onOpen: (DockFile) -> Unit, onGo: (String) -> Unit) {
    val card = if (dark) Color(0xFF1A2440) else Color.White; val ink = if (dark) DarkInk else LightInk
    LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item { Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Blue, Aqua))).padding(20.dp)) { Column { Text("YOUR STUDY HUB", color = Color.White.copy(.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp); Text("${files.size} materials · ${tasks.count { !it.done }} tasks left", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("Everything for your next study session.", color = Color.White.copy(.9f)) } } }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Text("Your materials", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink); TextButton(onClick = { onGo("Upload") }) { Text("Add new +") } } }
        if (files.isEmpty()) item { Card(colors = CardDefaults.cardColors(containerColor = card)) { Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.FolderOpen, null, tint = Blue, modifier = Modifier.size(34.dp)); Text("No materials yet", color = ink, fontWeight = FontWeight.SemiBold); Text("Upload your timetable, syllabus or notes.", color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
        items(files, key = { it.uri.toString() }) { f -> if (f.mime.startsWith("image/")) Card(Modifier.fillMaxWidth().clickable { onOpen(f) }, colors = CardDefaults.cardColors(containerColor = card)) { Column { AsyncImage(f.uri, f.name, Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 300.dp), contentScale = ContentScale.Fit); Text(f.name, Modifier.padding(12.dp), color = ink, fontWeight = FontWeight.Medium) } } else PdfCard(f, dark, onOpen) }
        item { Text("Today's tasks", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink) }
        items(tasks.filter { !it.done }.take(3), key = { it.id }) { t -> Card(colors = CardDefaults.cardColors(containerColor = card)) { Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.RadioButtonUnchecked, null, tint = Blue); Spacer(Modifier.width(10.dp)); Text(t.title, color = ink) } } }
        if (alarms.isNotEmpty()) item { Text("Next alarm · ${alarms.first().hour.toString().padStart(2,'0')}:${alarms.first().minute.toString().padStart(2,'0')} · ${alarms.first().label}", color = ink) }
    }
}

@Composable
fun UploadScreen(files: List<DockFile>, dark: Boolean, onPick: () -> Unit, onOpen: (DockFile) -> Unit, onRemove: (DockFile) -> Unit) {
    val card = if (dark) Color(0xFF1A2440) else Color.White; val ink = if (dark) DarkInk else LightInk
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF26365E) else Color(0xFFE5ECFF)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CloudUpload, null, tint = Blue, modifier = Modifier.size(42.dp)); Text("Upload images & PDFs", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ink); Text("Choose one or more files from your device", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onPick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Choose files") }
            }
        }
        Spacer(Modifier.height(16.dp)); Text("Recently added · ${files.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink); Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 12.dp)) { items(files, key = { it.uri.toString() }) { f -> Card(colors = CardDefaults.cardColors(containerColor = card)) { Row(Modifier.fillMaxWidth().clickable { onOpen(f) }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (f.mime.startsWith("image/")) Icons.Default.Image else Icons.Default.PictureAsPdf, null, tint = Blue); Spacer(Modifier.width(10.dp)); Text(f.name, Modifier.weight(1f), color = ink, maxLines = 2); IconButton(onClick = { onRemove(f) }) { Icon(Icons.Default.DeleteOutline, "Remove", tint = Color.Gray) } } } } }
    }
}

@Composable
fun TasksScreen(tasks: List<DockTask>, dark: Boolean, onAdd: () -> Unit, onToggle: (Int) -> Unit, onDelete: (Int) -> Unit, onMove: (Int, Int) -> Unit) {
    val ink = if (dark) DarkInk else LightInk; val card = if (dark) Color(0xFF1A2440) else Color.White
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Button(onClick = onAdd, Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add a task") }
        Text("Swipe left or right to delete · drag up or down to reorder", Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        if (tasks.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No tasks yet. Add your first one!", color = ink) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(tasks, key = { it.id }) { task ->
                var dragTotal by remember(task.id) { mutableFloatStateOf(0f) }; var swipeTotal by remember(task.id) { mutableFloatStateOf(0f) }
                Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth().pointerInput(task.id, tasks.size) { detectDragGestures(onDragStart = { dragTotal = 0f; swipeTotal = 0f }, onDrag = { change, amount -> change.consume(); dragTotal += amount.y; swipeTotal += amount.x; if (swipeTotal < -125f || swipeTotal > 125f) { onDelete(task.id) } else if (dragTotal > 48f) { val i = tasks.indexOfFirst { it.id == task.id }; onMove(i, (i + 1).coerceAtMost(tasks.lastIndex)); dragTotal = 0f } else if (dragTotal < -48f) { val i = tasks.indexOfFirst { it.id == task.id }; onMove(i, (i - 1).coerceAtLeast(0)); dragTotal = 0f } }) }) {
                    Row(Modifier.fillMaxWidth().clickable { onToggle(task.id) }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = task.done, onCheckedChange = { onToggle(task.id) }); Column(Modifier.weight(1f)) { Text(task.title, color = ink, fontWeight = FontWeight.SemiBold); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(task.priority, color = when (task.priority) { "High" -> Color(0xFFE65C76); "Low" -> Aqua; else -> Blue }, fontSize = 11.sp); if (task.due.isNotBlank()) Text("Due ${task.due}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp) } }; Icon(Icons.Default.DragIndicator, "Drag to reorder", tint = Color.Gray); IconButton(onClick = { onDelete(task.id) }) { Icon(Icons.Default.DeleteOutline, "Delete task", tint = Color.Gray) }
                    }
                }
            }
        }
    }
}

@Composable
fun AlarmsScreen(alarms: List<DockAlarm>, dark: Boolean, onAdd: () -> Unit, onDelete: (Int) -> Unit) {
    val ink = if (dark) DarkInk else LightInk; val card = if (dark) Color(0xFF1A2440) else Color.White
    Column(Modifier.fillMaxSize().padding(18.dp)) { Button(onClick = onAdd, Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) { Icon(Icons.Default.AlarmAdd, null); Spacer(Modifier.width(8.dp)); Text("Create alarm") }; Spacer(Modifier.height(14.dp)); if (alarms.isEmpty()) Text("No alarms scheduled.", color = ink) else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) { items(alarms, key = { it.id }) { a -> Card(colors = CardDefaults.cardColors(containerColor = card)) { Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${a.hour.toString().padStart(2,'0')}:${a.minute.toString().padStart(2,'0')}", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Blue); Text("${a.label} · ${if (a.daily) "Daily" else "Once"}", color = ink) }; IconButton(onClick = { onDelete(a.id) }) { Icon(Icons.Default.DeleteOutline, null) } } } } } }
}

@Composable
fun SettingsScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Dark mode", fontWeight = FontWeight.Bold); Text("Switch between light and dark Y2K themes", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }; Switch(dark, onDarkChange) } }
        Card { Column(Modifier.fillMaxWidth().padding(16.dp)) { Text("Your data", fontWeight = FontWeight.Bold); Text("Documents, tasks, theme preference and alarms are saved locally on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        Text("StudyDock · Y2K edition · Version 1.1", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
fun PdfCard(file: DockFile, dark: Boolean, onOpen: (DockFile) -> Unit) { Card(Modifier.fillMaxWidth().clickable { onOpen(file) }, colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF1A2440) else Color.White), shape = RoundedCornerShape(20.dp)) { Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFE65C76), modifier = Modifier.size(34.dp)); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(file.name, fontWeight = FontWeight.Bold); Text("PDF · Tap to open", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null) } } }

private fun queryName(context: Context, uri: Uri): String? = try { context.contentResolver.query(uri, null, null, null, null)?.use { c -> val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0 && c.moveToFirst()) c.getString(i) else null } } catch (_: Exception) { null }
fun openFile(context: Context, file: DockFile) { try { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, file.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } catch (_: Exception) { android.widget.Toast.makeText(context, "No app found to open this file.", android.widget.Toast.LENGTH_SHORT).show() } }

private fun saveFiles(p: android.content.SharedPreferences, list: List<DockFile>) { val a = JSONArray(); list.forEach { a.put(JSONObject().put("uri", it.uri.toString()).put("name", it.name).put("mime", it.mime)) }; p.edit().putString("files", a.toString()).apply() }
private fun loadFiles(p: android.content.SharedPreferences): List<DockFile> = try { val a = JSONArray(p.getString("files", "[]")); (0 until a.length()).mapNotNull { val o = a.getJSONObject(it); DockFile(Uri.parse(o.getString("uri")), o.getString("name"), o.getString("mime")) } } catch (_: Exception) { emptyList() }
private fun saveTasks(p: android.content.SharedPreferences, list: List<DockTask>) { val a = JSONArray(); list.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("done", it.done).put("priority", it.priority).put("due", it.due)) }; p.edit().putString("tasks", a.toString()).apply() }
private fun loadTasks(p: android.content.SharedPreferences): List<DockTask> = try { val a = JSONArray(p.getString("tasks", "[]")); (0 until a.length()).map { val o = a.getJSONObject(it); DockTask(o.getInt("id"), o.getString("title"), o.optBoolean("done"), o.optString("priority", "Normal"), o.optString("due")) } } catch (_: Exception) { emptyList() }
private fun saveAlarms(p: android.content.SharedPreferences, list: List<DockAlarm>) { val a = JSONArray(); list.forEach { a.put(JSONObject().put("id", it.id).put("hour", it.hour).put("minute", it.minute).put("label", it.label).put("daily", it.daily)) }; p.edit().putString("alarms", a.toString()).apply() }
private fun loadAlarms(p: android.content.SharedPreferences): List<DockAlarm> = try { val a = JSONArray(p.getString("alarms", "[]")); (0 until a.length()).map { val o = a.getJSONObject(it); DockAlarm(o.getInt("id"), o.getInt("hour"), o.getInt("minute"), o.getString("label"), o.optBoolean("daily")) } } catch (_: Exception) { emptyList() }

fun scheduleAlarm(context: Context, alarm: DockAlarm) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, AlarmReceiver::class.java).putExtra("label", alarm.label).putExtra("id", alarm.id).putExtra("daily", alarm.daily)
    val pi = PendingIntent.getBroadcast(context, alarm.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, alarm.hour); set(Calendar.MINUTE, alarm.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1) }
    if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) { context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
    if (Build.VERSION.SDK_INT >= 23) manager.setAlarmClock(AlarmManager.AlarmClockInfo(cal.timeInMillis, pi), pi) else manager.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
}
fun cancelAlarm(context: Context, id: Int) { val pi = PendingIntent.getBroadcast(context, id, Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE); (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi) }
