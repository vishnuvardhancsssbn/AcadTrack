package com.acadtrack.app.util

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.acadtrack.app.data.AcadTrackDao
import com.acadtrack.app.data.AcadTrackDatabase
import com.acadtrack.app.data.ClassEntity
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object ExportBackupHelper {

    suspend fun exportClassReportCsv(
        context: Context,
        dao: AcadTrackDao,
        classEntity: ClassEntity,
        outputUri: Uri
    ): Int {
        val students = dao.getStudentsForClass(classEntity.id).first()
        val sessions = dao.getSessionsForClass(classEntity.id).first()
        val recordsBySession = sessions.associate { it.id to dao.getRecordsForSession(it.id) }

        val sb = StringBuilder()
        sb.appendLine("Class,${classEntity.name}")
        sb.appendLine("Roll Number,Student Name,Present Sessions,Total Sessions,Attendance %")

        students.forEach { student ->
            var present = 0
            var total = 0
            sessions.forEach { session ->
                val rec = recordsBySession[session.id]?.find { it.studentId == student.id }
                if (rec != null) {
                    total++
                    if (rec.isPresent) present++
                }
            }
            val pct = if (total == 0) 0 else ((present * 100.0) / total).toInt()
            sb.appendLine("\"${student.rollNumber}\",\"${student.name}\",$present,$total,$pct%")
        }

        context.contentResolver.openOutputStream(outputUri)?.use { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        }
        return students.size
    }

    suspend fun exportClassReportPdf(
        context: Context,
        dao: AcadTrackDao,
        classEntity: ClassEntity,
        outputUri: Uri
    ): Int {
        val students = dao.getStudentsForClass(classEntity.id).first()
        val sessions = dao.getSessionsForClass(classEntity.id).first()
        val recordsBySession = sessions.associate { it.id to dao.getRecordsForSession(it.id) }
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val titlePaint = Paint().apply {
            textSize = 18f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            textSize = 12f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            textSize = 11f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = 50f

        canvas.drawText("AcadTrack - Attendance Report", 40f, y, titlePaint)
        y += 24f
        canvas.drawText("Class: ${classEntity.name}   |   Date: $dateStr   |   Total Sessions: ${sessions.size}", 40f, y, bodyPaint)
        y += 28f

        fun drawHeader() {
            canvas.drawText("Roll No", 40f, y, headerPaint)
            canvas.drawText("Student Name", 130f, y, headerPaint)
            canvas.drawText("Present", 360f, y, headerPaint)
            canvas.drawText("Total", 430f, y, headerPaint)
            canvas.drawText("%", 500f, y, headerPaint)
            y += 8f
            canvas.drawLine(40f, y, 555f, y, headerPaint)
            y += 18f
        }

        drawHeader()

        students.forEach { student ->
            if (y > pageHeight - 50) {
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 50f
                drawHeader()
            }

            var present = 0
            var total = 0
            sessions.forEach { session ->
                val rec = recordsBySession[session.id]?.find { it.studentId == student.id }
                if (rec != null) {
                    total++
                    if (rec.isPresent) present++
                }
            }
            val pct = if (total == 0) 0 else ((present * 100.0) / total).toInt()

            canvas.drawText(student.rollNumber, 40f, y, bodyPaint)
            canvas.drawText(student.name.take(30), 130f, y, bodyPaint)
            canvas.drawText(present.toString(), 370f, y, bodyPaint)
            canvas.drawText(total.toString(), 438f, y, bodyPaint)
            canvas.drawText("$pct%", 500f, y, bodyPaint)
            y += 20f
        }

        pdf.finishPage(page)
        context.contentResolver.openOutputStream(outputUri)?.use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return students.size
    }

    fun backupDatabase(context: Context, outputUri: Uri) {
        val dbFile = context.getDatabasePath("acadtrack_db")
        if (!dbFile.exists()) {
            throw IllegalStateException("No database found yet to back up.")
        }
        FileInputStream(dbFile).use { input ->
            context.contentResolver.openOutputStream(outputUri)?.use { output ->
                input.copyTo(output)
            }
        }
    }

    fun restoreDatabase(context: Context, inputUri: Uri) {
        val dbFile = context.getDatabasePath("acadtrack_db")
        dbFile.parentFile?.mkdirs()
        // Close active DB before replacing file
        AcadTrackDatabase.getDatabase(context).close()
        context.contentResolver.openInputStream(inputUri)?.use { input ->
            FileOutputStream(dbFile).use { output ->
                input.copyTo(output)
            }
        }
        // Remove old WAL/SHM journal files if present
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
    }
}
