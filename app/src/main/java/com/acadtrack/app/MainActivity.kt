package com.acadtrack.app

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.acadtrack.app.ui.theme.*
import com.acadtrack.app.util.CsvImporter
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AcadTrackDatabase.getDatabase(this).dao()
        setContent {
            AcadTrackTheme {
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
                dao = dao,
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
    val badgeBg: Color,
    val iconTint: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcadTrackDashboard(
    dao: AcadTrackDao,
    onOpenClasses: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenExportBackup: () -> Unit
) {
    val classes by dao.getAllClasses().collectAsState(initial = emptyList())
    val sessions by dao.getAllSessions().collectAsState(initial = emptyList())
    var totalStudents by remember { mutableStateOf(0) }

    LaunchedEffect(classes) {
        var sum = 0
        classes.forEach { cls ->
            dao.getStudentCountForClass(cls.id).collect { count ->
                sum += count
                totalStudents = sum
            }
        }
    }

    val items = listOf(
        DashboardItem(
            "Classes", "${classes.size} active classes", Icons.Rounded.Class,
            Color(0xFFE8ECFF), IndigoPrimary, onOpenClasses
        ),
        DashboardItem(
            "Students", "Add & import CSV", Icons.Rounded.Groups,
            Color(0xFFCCFBF1), AcademicTeal, onOpenClasses
        ),
        DashboardItem(
            "Take Attendance", "Theory & Practical", Icons.Rounded.CheckCircle,
            Color(0xFFDCFCE7), EmeraldPresent, onOpenAttendance
        ),
        DashboardItem(
            "History & Edit", "Review past sessions", Icons.Rounded.History,
            Color(0xFFDBEAFE), Color(0xFF2563EB), onOpenHistory
        ),
        DashboardItem(
            "Reports", "Class & date-range", Icons.Rounded.Assessment,
            Color(0xFFFFEDD5), Color(0xFFEA580C), onOpenReports
        ),
        DashboardItem(
            "Export & Backup", "Excel, PDF & backup", Icons.Rounded.CloudUpload,
            Color(0xFFF3E8FF), Color(0xFF7C3AED), onOpenExportBackup
        )
    )

    Scaffold(
        containerColor = OffWhiteBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.acadtrack_logo),
                            contentDescription = "AcadTrack Logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "AcadTrack",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Academic Tracking System",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = IndigoPrimary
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
            // Overview Stats Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(IndigoPrimary, Color(0xFF4F46E5))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Text(
                            text = "Overview",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OverviewStat(classes.size.toString(), "Classes")
                            OverviewStat(sessions.size.toString(), "Sessions")
                            OverviewStat(totalStudents.toString(), "Students")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Manage & Track",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = SlateText
            )
            Spacer(modifier = Modifier.height(12.dp))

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
fun OverviewStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

@Composable
fun DashboardCard(item: DashboardItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clickable { item.onClick() },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(item.badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = SlateText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CoolGrayText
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
        containerColor = OffWhiteBg,
        topBar = {
            TopAppBar(
                title = { Text("Classes", color = Color.White, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = IndigoPrimary)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AcademicTeal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Class")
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
                    color = CoolGrayText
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
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderLight),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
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
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateText
                                )
                                if (cls.subject.isNotBlank()) {
                                    Text(
                                        text = cls.subject,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoolGrayText
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$count student(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IndigoPrimary
                                )
                            }
                            IconButton(onClick = { scope.launch { dao.deleteClass(cls) } }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Class", tint = CoralAbsent)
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
                                dao.insertClass(ClassEntity(name = className.trim(), subject = subject.trim()))
                            }
                            showAddDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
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
                        Toast.makeText(context, "Imported ${imported.size} student(s)", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "No valid rows found. Use format: RollNo,Name", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Import failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        containerColor = OffWhiteBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(classEntity.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        if (classEntity.subject.isNotBlank()) {
                            Text(classEntity.subject, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "*/*"))
                    }) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "Import CSV", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = IndigoPrimary)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AcademicTeal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add Student")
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
                    Text("No students in this class yet.", style = MaterialTheme.typography.bodyLarge, color = CoolGrayText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Tap + to add manually, or tap the upload icon above to import a CSV (RollNo,Name).", style = MaterialTheme.typography.bodySmall, color = CoolGrayText)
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
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderLight),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(student.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = SlateText)
                                Text("Roll No: ${student.rollNumber}", style = MaterialTheme.typography.bodySmall, color = CoolGrayText)
                            }
                            IconButton(onClick = { scope.launch { dao.deleteStudent(student) } }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Student", tint = CoralAbsent)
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
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
