package com.mystudytracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.mystudytracker.data.local.AppDatabase
import com.mystudytracker.data.local.entity.*
import java.time.*
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = (application as StudyApp).database
        setContent {
            val dark by remember { mutableStateOf(false) }
            MaterialTheme(
                colorScheme = if (dark) darkColorScheme() else lightColorScheme(
                    primary = Color(0xFF4F46E5),
                    background = Color(0xFFF7F7FB),
                    surface = Color.White
                )
            ) {
                val vm: StudyViewModel = viewModel(factory = StudyViewModelFactory(db))
                App(vm)
            }
        }
    }
}

class StudyViewModel(private val db: AppDatabase) : ViewModel() {
    val items = db.items().observeActive()
    fun today() = LocalDate.now().toString()
    fun entries(date: String) = db.entries().observeForDate(date)
    fun range(from: String, to: String) = db.entries().observeRange(from, to)
    fun mood(date: String) = db.moods().observeForDate(date)
    suspend fun addItem(name: String, type: String, target: Double, unit: String) {
        db.items().insert(TrackingItem(name = name.trim(), inputType = type, targetValue = target, unit = unit,
            startDate = today()))
    }
    suspend fun setEntry(item: TrackingItem, date: String, status: Boolean, value: Double) {
        db.entries().upsert(DailyEntry(trackingItemId = item.id, entryDate = date, status = status,
            numericValue = value, durationMinutes = if (item.inputType == "DURATION") value.toInt() else 0))
    }
    suspend fun setMood(date: String, mood: String, score: Int) =
        db.moods().upsert(MoodEntry(entryDate = date, mood = mood, score = score))
}

class StudyViewModelFactory(private val db: AppDatabase) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        modelClass.cast(StudyViewModel(db)) as T
}

@Composable
fun App(vm: StudyViewModel) {
    val nav = rememberNavController()
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val route by nav.currentBackStackEntryAsState()
                val current = route?.destination?.route
                listOf(
                    "today" to Icons.Default.Today,
                    "worksheet" to Icons.Default.GridView,
                    "dashboard" to Icons.Default.BarChart,
                    "settings" to Icons.Default.Settings
                ).forEach { (r, icon) ->
                    NavigationBarItem(current == r, { nav.navigate(r) {
                        launchSingleTop = true
                    } }, icon = { Icon(icon, null) }, label = { Text(r.replaceFirstChar { it.uppercase() }) })
                }
            }
        }
    ) { padding ->
        NavHost(nav, "today", Modifier.padding(padding)) {
            composable("today") { TodayScreen(vm) }
            composable("worksheet") { WorksheetScreen(vm) }
            composable("dashboard") { DashboardScreen(vm) }
            composable("settings") { SettingsScreen() }
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(20.dp, 18.dp, 20.dp, 8.dp)) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        subtitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun TodayScreen(vm: StudyViewModel) {
    val items by vm.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val date = vm.today()
    val entries by vm.entries(date).collectAsStateWithLifecycle(initialValue = emptyList())
    val mood by vm.mood(date).collectAsStateWithLifecycle(initialValue = null)
    var addItem by remember { mutableStateOf(false) }
    var moodSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(MaterialTheme.colorScheme.background)) {
        val local = LocalDate.parse(date)
        ScreenTitle(local.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            "${local.dayOfMonth} ${local.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}")
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                val complete = entries.count { it.status }
                val pct = if (items.isEmpty()) 0 else complete * 100 / items.size
                CircularProgress(pct)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Today's progress", fontWeight = FontWeight.Bold)
                    Text("$complete of ${items.size} completed", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ addItem = true }) { Icon(Icons.Default.Add, null) }
            }
        }
        Spacer(Modifier.height(12.dp))
        MoodCard(mood?.mood ?: "How are you feeling?", mood?.score ?: 0) { moodSheet = true }
        Text("TRACKERS", Modifier.padding(20.dp, 16.dp, 20.dp, 8.dp), fontSize = 12.sp,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (items.isEmpty()) EmptyState("Create your first tracker", "Tap + to add a habit or study goal.")
        items.forEach { item ->
            val entry = entries.find { it.trackingItemId == item.id }
            TrackerCard(item, entry) { status, value ->
                scope.launch { vm.setEntry(item, date, status, value) }
            }
        }
    }
    if (addItem) AddItemDialog({ addItem = false }) { n, t, v, u -> scope.launch { vm.addItem(n, t, v, u) } }
    if (moodSheet) MoodDialog(mood?.mood, { moodSheet = false }) { m, s ->
        scope.launch { vm.setMood(date, m, s); moodSheet = false }
    }
}

@Composable
fun CircularProgress(percent: Int) {
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(percent / 100f, Modifier.fillMaxSize(), strokeWidth = 7.dp)
        Text("$percent%", fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MoodCard(label: String, score: Int, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (label == "How are you feeling?") "☀" else listOf("😢","😟","😐","🙂","😄")[score - 1],
                fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(label, fontWeight = FontWeight.Bold); Text("Tap to update",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
fun TrackerCard(item: TrackingItem, entry: DailyEntry?, onSave: (Boolean, Double) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val done = entry?.status == true
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable {
        if (item.inputType == "CHECKBOX") onSave(!done, if (!done) item.targetValue else 0.0)
        else expanded = true
    }, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (done) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(item.accent).copy(alpha = .12f)),
                contentAlignment = Alignment.Center) { Icon(if (done) Icons.Default.Check else Icons.Default.Circle,
                null, tint = Color(item.accent)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.Bold)
                Text(if (item.inputType == "CHECKBOX") "Daily checkbox"
                else "${entry?.numericValue?.toInt() ?: 0} / ${item.targetValue.toInt()} ${item.unit}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            if (item.inputType == "CHECKBOX") Icon(if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                null, tint = if (done) Color(item.accent) else MaterialTheme.colorScheme.outline)
        }
    }
    if (expanded) QuantityDialog(item.name, item.unit, { expanded = false }) { value ->
        onSave(value >= item.targetValue, value); expanded = false
    }
}

@Composable
fun EmptyState(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.AutoGraph, null, Modifier.size(48.dp), MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(8.dp)); Text(title, fontWeight = FontWeight.Bold); Text(text,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AddItemDialog(onDismiss: () -> Unit, onAdd: (String, String, Double, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("CHECKBOX") }
    var target by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("") }
    AlertDialog(onDismiss, confirmButton = {
        TextButton(enabled = name.isNotBlank(), onClick = {
            onAdd(name, type, target.toDoubleOrNull() ?: 1.0, unit); onDismiss()
        }) { Text("Add") }
    }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, title = { Text("New tracker") },
        text = { Column {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CHECKBOX","QUANTITY","DURATION").forEach { t ->
                    FilterChip(type == t, { type = t }, label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }
            if (type != "CHECKBOX") {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(target, { target = it }, label = { Text("Daily target") })
                if (type == "QUANTITY") OutlinedTextField(unit, { unit = it }, label = { Text("Unit") })
            }
        } })
}

@Composable
fun QuantityDialog(name: String, unit: String, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var value by remember { mutableStateOf("") }
    val label = if (unit.isBlank()) "Value" else "Value ($unit)"
    AlertDialog(onDismiss, confirmButton = { TextButton(enabled = value.toDoubleOrNull() != null,
        onClick = { onSave(value.toDouble()) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, title = { Text(name) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true
            )
        }
    )
}

@Composable
fun MoodDialog(current: String?, onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    val moods = listOf("Sad","Stressed","Normal","Happy","Excited")
    var chosen by remember { mutableIntStateOf((current?.let { moods.indexOf(it) } ?: 2).coerceIn(0,4)) }
    AlertDialog(onDismiss, confirmButton = { TextButton(onClick = { onSave(moods[chosen], chosen + 1) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }, title = { Text("How are you feeling?") },
        text = { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            moods.forEachIndexed { i, m -> Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { chosen = i }.padding(4.dp)) {
                Text(listOf("😢","😟","😐","🙂","😄")[i], fontSize = 28.sp)
                Text(m, fontSize = 11.sp, fontWeight = if (chosen == i) FontWeight.Bold else FontWeight.Normal)
            } }
        } })
}

@Composable
fun WorksheetScreen(vm: StudyViewModel) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val items by vm.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val start = month.atDay(1).toString()
    val end = month.atEndOfMonth().toString()
    val entries by vm.range(start, end).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenTitle(month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()), month.year.toString())
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ month = month.minusMonths(1) }) { Icon(Icons.Default.ChevronLeft, null) }
            Spacer(Modifier.weight(1f))
            IconButton({ month = month.plusMonths(1) }) { Icon(Icons.Default.ChevronRight, null) }
        }
        if (items.isEmpty()) EmptyState("No worksheet items", "Add trackers from Today.")
        else Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(140.dp)) {
                Spacer(Modifier.height(44.dp))
                items.forEach { Text(it.name, Modifier.height(44.dp).padding(12.dp), maxLines = 1) }
            }
            Column(Modifier.horizontalScroll(rememberScrollState()).weight(1f)) {
                Row {
                    (1..month.lengthOfMonth()).forEach { day ->
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Text("$day", fontSize = 12.sp, fontWeight = if (month.atDay(day) == LocalDate.now()) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                items.forEach { item ->
                    Row {
                        (1..month.lengthOfMonth()).forEach { day ->
                            val date = month.atDay(day).toString()
                            val done = entries.any { it.trackingItemId == item.id && it.entryDate == date && it.status }
                            val isFuture = month.atDay(day).isAfter(LocalDate.now())
                            Box(Modifier.size(44.dp).padding(3.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (done) Color(item.accent).copy(alpha = .18f)
                                else if (isFuture) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f)
                                else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(enabled = !isFuture) {
                                    scope.launch { vm.setEntry(item, date, !done, if (!done) item.targetValue else 0.0) }
                                }, contentAlignment = Alignment.Center) {
                                if (done) Icon(Icons.Default.Check, null, Modifier.size(16.dp), Color(item.accent))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(vm: StudyViewModel) {
    val month = YearMonth.now()
    val entries by vm.range(month.atDay(1).toString(), month.atEndOfMonth().toString())
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val items by vm.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val completed = entries.count { it.status }
    val pct = if (items.isEmpty()) 0 else (completed * 100 / (items.size * month.lengthOfMonth())).coerceAtMost(100)
    val studyMinutes = entries.filter { it.durationMinutes > 0 }.sumOf { it.durationMinutes }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(MaterialTheme.colorScheme.background)) {
        ScreenTitle("Dashboard", "This month")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard("Completion", "$pct%", Modifier.weight(1f))
            KpiCard("Study", "${studyMinutes / 60}h ${studyMinutes % 60}m", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(220.dp), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Daily completion", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                val totals = (1..month.lengthOfMonth()).map { day ->
                    val date = month.atDay(day).toString()
                    entries.count { it.entryDate == date && it.status }
                }
                val max = totals.maxOrNull()?.coerceAtLeast(1) ?: 1
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom) {
                    totals.forEach { value ->
                        Box(Modifier.width(5.dp).fillMaxHeight((value.toFloat() / max).coerceAtLeast(.08f))
                            .clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Tracking items", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                items.forEach { item ->
                    val count = entries.count { it.trackingItemId == item.id && it.status }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.name, Modifier.width(110.dp), maxLines = 1)
                        LinearProgressIndicator(count.toFloat().div(month.lengthOfMonth()).coerceIn(0f,1f),
                            Modifier.weight(1f).height(8.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant)
                        Spacer(Modifier.width(8.dp)); Text("$count")
                    }
                }
                if (items.isEmpty()) Text("Start tracking to see progress.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier.height(92.dp), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SettingsScreen() {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenTitle("Settings")
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(16.dp)) {
            Column {
                SettingsRow(Icons.Default.Brightness6, "Appearance", "System")
                SettingsRow(Icons.Default.Notifications, "Notifications", "Off")
                SettingsRow(Icons.Default.Backup, "Backup & export", "")
                SettingsRow(Icons.Default.Info, "About", "Version 1.0")
            }
        }
    }
}

@Composable
fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f))
        if (value.isNotBlank()) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp)); Icon(Icons.Default.ChevronRight, null)
    }
}
