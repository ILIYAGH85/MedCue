package com.iliyaghazvini.medcue

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MedCueApp() }
    }
}

private val medicineColors = listOf(
    "#176B5B", "#2196F3", "#03A9F4", "#00BCD4", "#009688", "#4CAF50",
    "#8BC34A", "#CDDC39", "#FFC107", "#FF9800", "#FF5722", "#F44336",
    "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#795548", "#607D8B",
    "#37474F", "#6D4C41", "#AD1457", "#4527A0", "#00695C", "#827717"
)

private fun safeColor(hex: String): Color = try { Color(AndroidColor.parseColor(hex)) } catch (_: Exception) { Color(0xFF176B5B) }
private fun cleanField(value: String) = value.replace("\\r", " ").replace("\\n", " ").trim()

private fun exportSchedules(items: List<Medicine>): String = buildString {
    appendLine("MEDCUE SCHEDULES")
    appendLine("Format: 1")
    appendLine()
    items.forEach { medicine ->
        appendLine("Name: ${cleanField(medicine.name)}")
        appendLine("Dose: ${cleanField(medicine.dosage)}")
        appendLine("Method: Repeat")
        appendLine("Interval method: Hours")
        appendLine("Interval: ${medicine.intervalHours}")
        appendLine("Next reminder: ${medicine.nextDoseAt}")
        appendLine("Color: ${medicine.colorHex}")
        appendLine("Enabled: ${medicine.enabled}")
        appendLine()
    }
}

private fun parseSchedules(text: String): List<Medicine> = text
    .split(Regex("\\n\\s*\\n"))
    .mapNotNull { block ->
        val fields = block.lineSequence().mapNotNull { line ->
            val index = line.indexOf(':')
            if (index <= 0) null else line.substring(0, index).trim().lowercase() to line.substring(index + 1).trim()
        }.toMap()
        val name = fields["name"].orEmpty()
        val dose = fields["dose"].orEmpty()
        val interval = fields["interval"]?.toIntOrNull()
        if (name.isBlank() || dose.isBlank() || interval == null || interval !in 1..168) null
        else Medicine(
            name = name,
            dosage = dose,
            intervalHours = interval,
            nextDoseAt = fields["next reminder"]?.toLongOrNull()?.takeIf { it > System.currentTimeMillis() }
                ?: (System.currentTimeMillis() + 60 * 60 * 1000L),
            enabled = fields["enabled"]?.toBooleanStrictOrNull() ?: true,
            colorHex = fields["color"]?.takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) } ?: "#176B5B"
        )
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedCueApp() {
    val context = LocalContext.current
    val dao = remember { MedCueDatabase.get(context).medicineDao() }
    val medicines by dao.observeMedicines().collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by dao.observeLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf("8") }
    var selectedColor by remember { mutableStateOf("#176B5B") }
    var hue by remember { mutableFloatStateOf(160f) }
    var firstDose by remember { mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L) }
    var showHistory by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(exportSchedules(medicines)) } }
                .onSuccess { message = "Schedule export completed." }
                .onFailure { message = "Could not export schedules: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("The selected file could not be read.")
                val imported = parseSchedules(text)
                require(imported.isNotEmpty()) { "No valid schedules were found in this text file." }
                imported.forEach { medicine ->
                    val id = dao.insert(medicine)
                    AlarmScheduler.schedule(context, medicine.copy(id = id))
                }
                imported.size
            }.onSuccess { message = "Imported $it schedule(s)." }
                .onFailure { message = "Import failed: ${it.message}" }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF176B5B), secondary = Color(0xFF4D8277), background = Color(0xFFF6F8F7))) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("MedCue", fontWeight = FontWeight.Bold) },
                    actions = {
                        TextButton(onClick = { importLauncher.launch(arrayOf("text/plain", "text/*")) }) { Text("Import") }
                        TextButton(onClick = { exportLauncher.launch("MedCue-schedules.txt") }, enabled = medicines.isNotEmpty()) { Text("Export") }
                        TextButton(onClick = { showHistory = !showHistory }) { Text(if (showHistory) "Medicines" else "History") }
                    }
                )
            },
            floatingActionButton = { FloatingActionButton(onClick = { showHistory = false }) { Icon(Icons.Default.Add, contentDescription = "Add medicine") } }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
                if (!showHistory) {
                    item {
                        Text("Your schedule", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Reminders stay on this device. Export a text file to move them to another phone.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item {
                        Card(shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Add a medicine", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Medicine name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Dose (e.g. 500 mg, 1 tablet)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = interval, onValueChange = { interval = it.filter(Char::isDigit).take(3) }, label = { Text("Repeat every (hours)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedButton(onClick = {
                                    val c = Calendar.getInstance().apply { timeInMillis = firstDose }
                                    TimePickerDialog(context, { _, h, m ->
                                        val chosen = Calendar.getInstance().apply {
                                            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                                        }
                                        firstDose = chosen.timeInMillis
                                    }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                                }, modifier = Modifier.fillMaxWidth()) { Text("First reminder: " + formatter.format(Date(firstDose))) }
                                Text("Choose a colour", style = MaterialTheme.typography.labelLarge)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    medicineColors.chunked(8).forEach { rowColors ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            rowColors.forEach { hex ->
                                                Surface(
                                                    modifier = Modifier.size(30.dp),
                                                    shape = CircleShape,
                                                    color = safeColor(hex),
                                                    border = if (selectedColor == hex) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                                                    onClick = { selectedColor = hex }
                                                ) {}
                                            }
                                        }
                                    }
                                }
                                Text("Custom colour spectrum", style = MaterialTheme.typography.labelLarge)
                                Slider(
                                    value = hue,
                                    onValueChange = {
                                        hue = it
                                        selectedColor = String.format("#%06X", 0xFFFFFF and AndroidColor.HSVToColor(floatArrayOf(it, 0.82f, 0.88f)))
                                    },
                                    valueRange = 0f..360f
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(24.dp).background(safeColor(selectedColor), CircleShape))
                                    Text(selectedColor, style = MaterialTheme.typography.bodySmall)
                                }
                                Button(
                                    onClick = {
                                        val hours = interval.toIntOrNull()
                                        if (name.isNotBlank() && dosage.isNotBlank() && hours != null && hours in 1..168) {
                                            scope.launch {
                                                val medicine = Medicine(name = name.trim(), dosage = dosage.trim(), intervalHours = hours, nextDoseAt = firstDose, colorHex = selectedColor)
                                                val id = dao.insert(medicine)
                                                AlarmScheduler.schedule(context, medicine.copy(id = id))
                                                name = ""; dosage = ""; interval = "8"; selectedColor = "#176B5B"
                                                firstDose = System.currentTimeMillis() + 60 * 60 * 1000L
                                            }
                                        }
                                    }, enabled = name.isNotBlank() && dosage.isNotBlank() && (interval.toIntOrNull() ?: 0) in 1..168,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save reminder") }
                            }
                        }
                    }
                    if (medicines.isEmpty()) item { EmptyState() }
                    items(medicines, key = { it.id }) { medicine ->
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(6.dp).height(62.dp).background(safeColor(medicine.colorHex), RoundedCornerShape(8.dp)))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(medicine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(medicine.dosage, style = MaterialTheme.typography.bodyMedium)
                                    Text("Every ${medicine.intervalHours} hours • Next: ${formatter.format(Date(medicine.nextDoseAt))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { scope.launch { AlarmScheduler.cancel(context, medicine.id); dao.delete(medicine.id) } }) { Icon(Icons.Default.Delete, contentDescription = "Delete reminder") }
                            }
                        }
                    }
                } else {
                    item { Text("Dose history", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
                    if (logs.isEmpty()) item { Text("No doses recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(logs, key = { it.id }) { log ->
                        Card { Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(log.medicineName, fontWeight = FontWeight.Bold)
                            Text("${log.dosage} • ${log.status}")
                            Text(formatter.format(Date(log.takenAt)), style = MaterialTheme.typography.bodySmall)
                        } }
                    }
                }
            }
        }
        message?.let { text ->
            AlertDialog(onDismissRequest = { message = null }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }, title = { Text("MedCue") }, text = { Text(text) })
        }
    }
}

@Composable
private fun EmptyState() {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("No reminders yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Add a medicine above to create your first reminder.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
