package com.acadtrack.app.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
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
import com.acadtrack.app.data.AttendanceSessionEntity
import com.acadtrack.app.data.ClassEntity
import com.acadtrack.app.ui.theme.*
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

    LaunchedEffect(classes) {
        if (selectedClass == null && classes.isNotEmpty()) {
            selectedClass = classes.first()
        }
    }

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

    LaunchedEffect(students) {
        students.forEach { student ->
            if (!checkedMap.containsKey(student.id)) {
                checkedMap[student.id] = false
            }
        }
    }

    val allSelected = students.isNotEmpty() && students.all { checkedMap[it.id] == true }
    val presentCount = students.count { checkedMap[it.id] == true }
    val absentCount = students.size - presentCount

    Scaffold(
        containerColor = OffWhiteBg,
        topBar = {
            TopAppBar(
                title = { Text("Take Attendance", color = Color.White, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = IndigoPrimary)
            )
        },
        floatingActionButton = {
            if (selectedClass != null && students.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    containerColor = AcademicTeal,
                    contentColor = Color.White,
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
                            Toast.makeText(
                                context,
                                "Saved $sessionType Session #$nextSessionNumber ($presentCount/${records.size} present)",
                                Toast.LENGTH_LONG
                            ).show()
                            onBack()
                        }
                    },
                    icon = { Icon(Icons.Rounded.Check, contentDescription = "Save") },
                    text = { Text("Save Attendance", fontWeight = FontWeight.SemiBold) }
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
                Text("Create a class and add students first before taking attendance.", color = CoolGrayText)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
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
                        .menuAnchor(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite
                    )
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
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(dateFormat.format(Date(selectedDateMillis)), style = MaterialTheme.typography.labelMedium)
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

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$sessionType • Session #$nextSessionNumber",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoPrimary,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Summary Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE8ECFF)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = IndigoPrimary
                        )
                    }
                    Text(
                        text = "P: $presentCount  •  A: $absentCount",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SlateText
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (students.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No students in this class yet.", color = CoolGrayText)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(students, key = { it.id }) { student ->
                        val isPresent = checkedMap[student.id] == true
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderLight),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.rollNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoolGrayText
                                    )
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = SlateText
                                    )
                                }
                                // P / A Toggle Pills
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isPresent) EmeraldPresent else Color(0xFFF1F5F9),
                                        modifier = Modifier.clickable { checkedMap[student.id] = true }
                                    ) {
                                        Text(
                                            text = "P",
                                            color = if (isPresent) Color.White else CoolGrayText,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (!isPresent) CoralAbsent else Color(0xFFF1F5F9),
                                        modifier = Modifier.clickable { checkedMap[student.id] = false }
                                    ) {
                                        Text(
                                            text = "A",
                                            color = if (!isPresent) Color.White else CoolGrayText,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
