package com.acadtrack.app.util

import android.content.Context
import android.net.Uri
import com.acadtrack.app.data.StudentEntity
import java.io.BufferedReader
import java.io.InputStreamReader

object CsvImporter {
    fun parseStudentsCsv(context: Context, uri: Uri, classId: Long): List<StudentEntity> {
        val students = mutableListOf<StudentEntity>()
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                var isFirstLine = true
                reader.forEachLine { rawLine ->
                    val line = rawLine.trim()
                    if (line.isBlank()) return@forEachLine

                    val parts = line.split(",").map { it.trim().removeSurrounding("\"") }
                    if (parts.size >= 2) {
                        val roll = parts[0]
                        val name = parts[1]

                        // Skip header row if present
                        if (isFirstLine && (roll.equals("roll", ignoreCase = true) ||
                                    roll.equals("roll number", ignoreCase = true) ||
                                    roll.equals("roll no", ignoreCase = true) ||
                                    roll.equals("rollno", ignoreCase = true))
                        ) {
                            isFirstLine = false
                            return@forEachLine
                        }
                        isFirstLine = false

                        if (roll.isNotBlank() && name.isNotBlank()) {
                            students.add(
                                StudentEntity(
                                    classId = classId,
                                    rollNumber = roll,
                                    name = name
                                )
                            )
                        }
                    }
                }
            }
        }
        return students
    }
}
