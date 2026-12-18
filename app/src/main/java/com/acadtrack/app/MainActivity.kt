package com.acadtrack.app

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acadtrack.app.data.AcadTrackDao
import com.acadtrack.app.data.AcadTrackDatabase
import com.acadtrack.app.data.AttendanceSessionEntity
import com.acadtrack.app.data.ClassEntity
import com.acadtrack.app.data.StudentEntity
import com.acadtrack.app.ui.EditAttendanceScreen
import com.acadtrack.app.ui.ExportBackupScreen
import com.acadtrack.app.ui.HistoryScreen
import com.acadtrack.app.ui.ReportsScreen
import com.acadtrack.app.ui.TakeAttendanceScreen
import com.acadtrack.app.util.CsvImporter
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AcadTrackDatabase.getDatabase(this).dao()
        setContent {
            MaterialTheme {
                AcadTrackApp(dao)
            }
        }
    }
}

sealed class Screen {
    data object Dashboard : Screen()
    data object Classes : Screen()
    data class Students(val classEntity: ClassEntity) : Screen()
    data object TakeAttendance : Screen()
    data object History : Screen()
    data class EditAttendance(val session: AttendanceSessionEntity) : Screen()
    data object Reports : Screen()
    data object ExportBackup : Screen()
}

@Composable
fun AcadTrackApp(dao: AcadTrackDao) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }

    when (val screen = currentScreen) {
        is Screen.Dashboard -> {
            AcadTrackDashboard(
                onOpenClasses = { currentScreen = Screen.Classes },
                onOpenAttendance = { currentScreen = Screen.TakeAttendance },
                onOpenHistory = { currentScreen = Screen.History },
                onOpenReports = { currentScreen = Screen.Reports },
                onOpenExportBackup = { currentScreen = Screen.ExportBackup }
            )
        }
        is Screen.Classes -> {
            ClassesScreen(
                dao = dao,
                onBack = { currentScreen = Screen.Dashboard },
                onOpenStudents = { cls -> currentScreen = Screen.Students(cls) }
            )
        }
        is Screen.Students -> {
            StudentsScreen(
                dao = dao,
                classEntity = screen.classEntity,
                onBack = { currentScreen = Screen.Classes }
            )
        }
        is Screen.TakeAttendance -> {
            TakeAttendanceScreen(
                dao = dao,
                onBack = { currentScreen = Screen.Dashboard }
            )
        }
        is Screen.History -> {
            HistoryScreen(
                dao = dao,
                onBack = { currentScreen = Screen.Dashboard },
                onEditSession = { session -> currentScreen = Screen.EditAttendance(session) }
            )
        }
        is Screen.EditAttendance -> {
            EditAttendanceScreen(
                dao = dao,
                session = screen.session,
                onBack = { currentScreen = Screen.History }
            )
        }
        is Screen.Reports -> {
            ReportsScreen(
                dao = dao,
                onBack = { currentScreen = Screen.Dashboard }
            )
        }
        is Screen.ExportBackup -> {
            ExportBackupScreen(
                dao = dao,
                onBack = { currentScreen = Screen.Dashboard }
            )
        }
    }
}

data class DashboardItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcadTrackDashboard(
    onOpenClasses: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenExportBackup: () -> Unit
) {
    val items = listOf(
        DashboardItem("Classes", "Create & manage classes", Icons.Default.Class, true, onOpenClasses),
        DashboardItem("Students", "Add or import CSV", Icons.Default.Groups, true, onOpenClasses),
        DashboardItem("Take Attendance", "Theory & Practical", Icons.Default.CheckCircle, true, onOpenAttendance),
        DashboardItem("History & Edit", "View or modify records", Icons.Default.History, true, onOpenHistory),
        DashboardItem("Reports", "Class & date-range", Icons.Default.Assessment, true, onOpenReports),
        DashboardItem("Export & Backup", "CSV, PDF & backup", Icons.Default.SaveAlt, true, onOpenExportBackup)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AcadTrack",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Academic Tracking System",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text(
                text = "Welcome to AcadTrack",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Offline Student Attendance Management",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items) { item ->
                    DashboardCard(item)
                }
            }
        }
    }
}

@Composable
fun DashboardCard(item: DashboardItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clickable(enabled = item.enabled) { item.onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassesScreen(
    dao: AcadTrackDao,
    onBack: () -> Unit,
    onOpenStudents: (ClassEntity) -> Unit
) {
    val classes by dao.getAllClasses().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Classes") },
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
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Class")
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
                Text(
                    text = "No classes yet. Tap + to create your first class.",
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
                items(classes, key = { it.id }) { cls ->
                    val count by dao.getStudentCountForClass(cls.id).collectAsState(initial = 0)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStudents(cls) },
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
                                    text = cls.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (cls.subject.isNotBlank()) {
                                    Text(
                                        text = cls.subject,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$count student(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                scope.launch { dao.deleteClass(cls) }
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Class",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var className by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Create New Class") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it },
                        label = { Text("Class Name (e.g., B.Sc CS - Sem 1)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (className.isNotBlank()) {
                            scope.launch {
                                dao.insertClass(
                                    ClassEntity(
                                        name = className.trim(),
                                        subject = subject.trim()
                                    )
                                )
                            }
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentsScreen(
    dao: AcadTrackDao,
    classEntity: ClassEntity,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val students by dao.getStudentsForClass(classEntity.id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val imported = CsvImporter.parseStudentsCsv(context, uri, classEntity.id)
                    if (imported.isNotEmpty()) {
                        dao.insertStudents(imported)
                        Toast.makeText(
                            context,
                            "Imported ${imported.size} student(s)",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            "No valid rows found. Use format: RollNo,Name",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Import failed: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(classEntity.name)
                        if (classEntity.subject.isNotBlank()) {
                            Text(
                                text = classEntity.subject,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "*/*"))
                    }) {
                        Icon(Icons.Default.UploadFile, contentDescription = "Import CSV")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Add Student")
            }
        }
    ) { innerPadding ->
        if (students.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No students in this class yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap + to add manually, or tap the upload icon above to import a CSV (RollNo,Name).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(students, key = { it.id }) { student ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Roll No: ${student.rollNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                scope.launch { dao.deleteStudent(student) }
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Student",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var rollNumber by remember { mutableStateOf("") }
        var studentName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Student") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = rollNumber,
                        onValueChange = { rollNumber = it },
                        label = { Text("Roll Number") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = it },
                        label = { Text("Student Name") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rollNumber.isNotBlank() && studentName.isNotBlank()) {
                            scope.launch {
                                dao.insertStudent(
                                    StudentEntity(
                                        classId = classEntity.id,
                                        rollNumber = rollNumber.trim(),
                                        name = studentName.trim()
                                    )
                                )
                            }
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
