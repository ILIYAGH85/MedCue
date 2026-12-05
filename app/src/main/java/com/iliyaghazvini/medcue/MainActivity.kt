package com.iliyaghazvini.medcue

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    var firstDose by remember { mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L) }
    var showHistory by remember { mutableStateOf(false) }
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF176B5B), secondary = androidx.compose.ui.graphics.Color(0xFF4D8277), background = androidx.compose.ui.graphics.Color(0xFFF6F8F7))) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("MedCue", fontWeight = FontWeight.Bold) }, actions = { TextButton(onClick = { showHistory = !showHistory }) { Text(if (showHistory) "Medicines" else "History") } }) },
            floatingActionButton = { FloatingActionButton(onClick = { showHistory = false }) { Icon(Icons.Default.Add, contentDescription = "Add medicine") } }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
                if (!showHistory) {
                    item {
                        Text("Your schedule", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Reminders stay on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Button(
                                    onClick = {
                                        val hours = interval.toIntOrNull()
                                        if (name.isNotBlank() && dosage.isNotBlank() && hours != null && hours in 1..168) {
                                            scope.launch {
                                                val medicine = Medicine(name = name.trim(), dosage = dosage.trim(), intervalHours = hours, nextDoseAt = firstDose)
                                                val id = dao.insert(medicine)
                                                AlarmScheduler.schedule(context, medicine.copy(id = id))
                                                name = ""; dosage = ""; interval = "8"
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
