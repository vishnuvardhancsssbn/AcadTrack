package com.acadtrack.app.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acadtrack.app.data.AcadTrackDao
import com.acadtrack.app.data.AttendanceRecordEntity
import com.acadtrack.app.data.ClassEntity
import com.acadtrack.app.data.StudentEntity
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.*

data class StudentReportRow(
    val student: StudentEntity,
    val presentCount: Int,
    val totalSessions: Int,
    val theoryPresent: Int,
    val theoryTotal: Int,
    val practicalPresent: Int,
    val practicalTotal: Int
) {
    val percentage: Int
        get() = if (totalSessions == 0) 0 else ((presentCount * 100.0) / totalSessions).toInt()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    dao: AcadTrackDao,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val classes by dao.getAllClasses().collectAsState(initial = emptyList())
    var selectedClass by remember { mutableStateOf<ClassEntity?>(null) }
    var classMenuExpanded by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    // Default range: last 30 days to today
    var fromDateMillis by remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -30)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        mutableStateOf(cal.timeInMillis)
    }
    var toDateMillis by remember {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        mutableStateOf(cal.timeInMillis)
    }

    LaunchedEffect(classes) {
        if (selectedClass == null && classes.isNotEmpty()) {
            selectedClass = classes.first()
        }
    }

    val studentsFlow = remember(selectedClass) {
        selectedClass?.let { dao.getStudentsForClass(it.id) } ?: flowOf(emptyList())
    }
    val students by studentsFlow.collectAsState(initial = emptyList())

    val sessionsFlow = remember(selectedClass) {
        selectedClass?.let { dao.getSessionsForClass(it.id) } ?: flowOf(emptyList())
    }
    val allSessions by sessionsFlow.collectAsState(initial = emptyList())

    val filteredSessions = remember(allSessions, fromDateMillis, toDateMillis) {
        allSessions.filter { it.dateMillis in fromDateMillis..toDateMillis }
    }

    var reportRows by remember { mutableStateOf<List<StudentReportRow>>(emptyList()) }
    var allRecordsMap by remember { mutableStateOf(emptyMap<Long, List<AttendanceRecordEntity>>()) }
    var selectedStudentForDetail by remember { mutableStateOf<StudentReportRow?>(null) }

    LaunchedEffect(students, filteredSessions) {
        val recordsBySession = mutableMapOf<Long, List<AttendanceRecordEntity>>()
        filteredSessions.forEach { session ->
            recordsBySession[session.id] = dao.getRecordsForSession(session.id)
        }
        allRecordsMap = recordsBySession

        reportRows = students.map { student ->
            var total = 0
            var present = 0
            var theoryTotal = 0
            var theoryPresent = 0
            var practicalTotal = 0
            var practicalPresent = 0

            filteredSessions.forEach { session ->
                val record = recordsBySession[session.id]?.find { it.studentId == student.id }
                if (record != null) {
                    total++
                    if (record.isPresent) present++
                    if (session.sessionType == "Theory") {
                        theoryTotal++
                        if (record.isPresent) theoryPresent++
                    } else {
                        practicalTotal++
                        if (record.isPresent) practicalPresent++
                    }
                }
            }
            StudentReportRow(
                student = student,
                presentCount = present,
                totalSessions = total,
                theoryPresent = theoryPresent,
                theoryTotal = theoryTotal,
                practicalPresent = practicalPresent,
                practicalTotal = practicalTotal
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance Reports") },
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
                Text("No classes found. Create a class and record attendance first.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Class Selector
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

            Spacer(modifier = Modifier.height(10.dp))

            // Custom Date Range Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = fromDateMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val picked = Calendar.getInstance().apply {
                                    set(y, m, d, 0, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                fromDateMillis = picked.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("From: ${dateFormat.format(Date(fromDateMillis))}", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = toDateMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val picked = Calendar.getInstance().apply {
                                    set(y, m, d, 23, 59, 59)
                                    set(Calendar.MILLISECOND, 999)
                                }
                                toDateMillis = picked.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("To: ${dateFormat.format(Date(toDateMillis))}", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Sessions in range: ${filteredSessions.size}  •  Tap a student for details",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            if (reportRows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No students in this class yet.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(reportRows, key = { it.student.id }) { row ->
                        val badgeColor = if (row.percentage >= 75) Color(0xFF2E7D32) else Color(0xFFC62828)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStudentForDetail = row },
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.student.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Roll No: ${row.student.rollNumber}  •  ${row.presentCount}/${row.totalSessions} sessions",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${row.percentage}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Individual Student Detail Dialog
    selectedStudentForDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = { selectedStudentForDetail = null },
            title = { Text("${detail.student.name} (${detail.student.rollNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Overall: ${detail.presentCount}/${detail.totalSessions} (${detail.percentage}%)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Theory: ${detail.theoryPresent}/${detail.theoryTotal}")
                    Text("Practical: ${detail.practicalPresent}/${detail.practicalTotal}")
                    HorizontalDivider()
                    Text("Recent Sessions:", style = MaterialTheme.typography.labelLarge)
                    filteredSessions.take(8).forEach { session ->
                        val rec = allRecordsMap[session.id]?.find { it.studentId == detail.student.id }
                        val status = when (rec?.isPresent) {
                            true -> "Present"
                            false -> "Absent"
                            null -> "N/A"
                        }
                        Text(
                            text = "${dateFormat.format(Date(session.dateMillis))} (${session.sessionType} #${session.sessionNumber}): $status",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStudentForDetail = null }) {
                    Text("Close")
                }
            }
        )
    }
}
