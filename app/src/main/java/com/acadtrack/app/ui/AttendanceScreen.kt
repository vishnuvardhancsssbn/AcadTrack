package com.acadtrack.app.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acadtrack.app.data.AcadTrackDao
import com.acadtrack.app.data.AttendanceRecordEntity
import com.acadtrack.app.data.AttendanceSessionEntity
import com.acadtrack.app.data.ClassEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private fun startOfDayMillis(timeMillis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMillis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TakeAttendanceScreen(
    dao: AcadTrackDao,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val classes by dao.getAllClasses().collectAsState(initial = emptyList())

    var selectedClass by remember { mutableStateOf<ClassEntity?>(null) }
    var classMenuExpanded by remember { mutableStateOf(false) }

    var sessionType by remember { mutableStateOf("Theory") }
    var selectedDateMillis by remember { mutableStateOf(startOfDayMillis(System.currentTimeMillis())) }
    var nextSessionNumber by remember { mutableStateOf(1) }
    var note by remember { mutableStateOf("") }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    // Auto-select first class if none selected
    LaunchedEffect(classes) {
        if (selectedClass == null && classes.isNotEmpty()) {
            selectedClass = classes.first()
        }
    }

    // Automatically calculate session number for the chosen class + date + type
    LaunchedEffect(selectedClass, selectedDateMillis, sessionType) {
        val cls = selectedClass
        if (cls != null) {
            val count = dao.getSessionCountForDay(cls.id, selectedDateMillis, sessionType)
            nextSessionNumber = count + 1
        }
    }

    val students by remember(selectedClass) {
        selectedClass?.let { dao.getStudentsForClass(it.id) }
    }?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val checkedMap = remember { mutableStateMapOf<Long, Boolean>() }

    // Initialize checkboxes whenever the student list changes
    LaunchedEffect(students) {
        students.forEach { student ->
            if (!checkedMap.containsKey(student.id)) {
                checkedMap[student.id] = false
            }
        }
    }

    val allSelected = students.isNotEmpty() && students.all { checkedMap[it.id] == true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Take Attendance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            if (selectedClass != null && students.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        val cls = selectedClass ?: return@ExtendedFloatingActionButton
                        scope.launch {
                            val sessionId = dao.insertSession(
                                AttendanceSessionEntity(
                                    classId = cls.id,
                                    dateMillis = selectedDateMillis,
                                    sessionType = sessionType,
                                    sessionNumber = nextSessionNumber,
                                    note = note.trim()
                                )
                            )
                            val records = students.map { student ->
                                AttendanceRecordEntity(
                                    sessionId = sessionId,
                                    studentId = student.id,
                                    isPresent = checkedMap[student.id] == true
                                )
                            }
                            dao.insertRecords(records)
                            val presentCount = records.count { it.isPresent }
                            Toast.makeText(
                                context,
                                "Saved $sessionType Session #$nextSessionNumber ($presentCount/${records.size} present)",
                                Toast.LENGTH_LONG
                            ).show()
                            onBack()
                        }
                    },
                    icon = { Icon(Icons.Default.Save, contentDescription = "Save") },
                    text = { Text("Save Attendance") }
                )
            }
        }
    ) { innerPadding ->
        if (classes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Create a class and add students first before taking attendance.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Class Selector Dropdown
            ExposedDropdownMenuBox(
                expanded = classMenuExpanded,
                onExpandedChange = { classMenuExpanded = !classMenuExpanded }
            ) {
                OutlinedTextField(
                    value = selectedClass?.name ?: "Select Class",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Class") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = classMenuExpanded,
                    onDismissRequest = { classMenuExpanded = false }
                ) {
                    classes.forEach { cls ->
                        DropdownMenuItem(
                            text = { Text(cls.name) },
                            onClick = {
                                selectedClass = cls
                                classMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Date Picker + Theory/Practical Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val picked = Calendar.getInstance().apply {
                                    set(year, month, day, 0, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                selectedDateMillis = picked.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(dateFormat.format(Date(selectedDateMillis)))
                }

                FilterChip(
                    selected = sessionType == "Theory",
                    onClick = { sessionType = "Theory" },
                    label = { Text("Theory") }
                )
                FilterChip(
                    selected = sessionType == "Practical",
                    onClick = { sessionType = "Practical" },
                    label = { Text("Practical") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Session number badge + optional note
            Text(
                text = "$sessionType • Session #$nextSessionNumber for this day",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Topic / Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Select All / Unselect All Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        val newValue = !allSelected
                        students.forEach { checkedMap[it.id] = newValue }
                    }
                ) {
                    Checkbox(
                        checked = allSelected,
                        onCheckedChange = { checked ->
                            students.forEach { checkedMap[it.id] = checked }
                        }
                    )
                    Text(
                        text = if (allSelected) "Unselect All" else "Select All",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val presentCount = students.count { checkedMap[it.id] == true }
                Text(
                    text = "Present: $presentCount / ${students.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            if (students.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No students in this class yet.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(students, key = { it.id }) { student ->
                        val isPresent = checkedMap[student.id] == true
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { checkedMap[student.id] = !isPresent },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPresent) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isPresent,
                                    onCheckedChange = { checkedMap[student.id] = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Roll No: ${student.rollNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isPresent) "P" else "A",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPresent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
