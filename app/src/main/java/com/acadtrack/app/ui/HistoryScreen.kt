package com.acadtrack.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    dao: AcadTrackDao,
    onBack: () -> Unit,
    onEditSession: (AttendanceSessionEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    val sessions by dao.getAllSessions().collectAsState(initial = emptyList())
    val classes by dao.getAllClasses().collectAsState(initial = emptyList())
    val classMap = remember(classes) { classes.associateBy { it.id } }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance History") },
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
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No attendance sessions recorded yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val className = classMap[session.classId]?.name ?: "Unknown Class"
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditSession(session) },
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = className,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${dateFormat.format(Date(session.dateMillis))} • ${session.sessionType} #${session.sessionNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (session.note.isNotBlank()) {
                                    Text(
                                        text = session.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onEditSession(session) }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit Session",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                scope.launch { dao.deleteSession(session) }
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Session",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAttendanceScreen(
    dao: AcadTrackDao,
    session: AttendanceSessionEntity,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val students by dao.getStudentsForClass(session.classId).collectAsState(initial = emptyList())
    val checkedMap = remember { mutableStateMapOf<Long, Boolean>() }
    var loaded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    LaunchedEffect(session.id) {
        val records = dao.getRecordsForSession(session.id)
        records.forEach { checkedMap[it.studentId] = it.isPresent }
        loaded = true
    }

    val allSelected = students.isNotEmpty() && students.all { checkedMap[it.id] == true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Edit Attendance")
                        Text(
                            text = "${dateFormat.format(Date(session.dateMillis))} • ${session.sessionType} #${session.sessionNumber}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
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
            if (students.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        scope.launch {
                            dao.deleteRecordsForSession(session.id)
                            val updatedRecords = students.map { student ->
                                AttendanceRecordEntity(
                                    sessionId = session.id,
                                    studentId = student.id,
                                    isPresent = checkedMap[student.id] == true
                                )
                            }
                            dao.insertRecords(updatedRecords)
                            val presentCount = updatedRecords.count { it.isPresent }
                            Toast.makeText(
                                context,
                                "Updated ($presentCount/${updatedRecords.size} present)",
                                Toast.LENGTH_SHORT
                            ).show()
                            onBack()
                        }
                    },
                    icon = { Icon(Icons.Default.Save, contentDescription = "Update") },
                    text = { Text("Save Changes") }
                )
            }
        }
    ) { innerPadding ->
        if (!loaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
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
                                Text(student.name, style = MaterialTheme.typography.titleMedium)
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
