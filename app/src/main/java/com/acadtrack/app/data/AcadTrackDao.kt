package com.acadtrack.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AcadTrackDao {
    // Classes
    @Query("SELECT * FROM classes ORDER BY name ASC")
    fun getAllClasses(): Flow<List<ClassEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClass(classEntity: ClassEntity): Long

    @Update
    suspend fun updateClass(classEntity: ClassEntity)

    @Delete
    suspend fun deleteClass(classEntity: ClassEntity)

    // Students
    @Query("SELECT * FROM students WHERE classId = :classId ORDER BY rollNumber ASC")
    fun getStudentsForClass(classId: Long): Flow<List<StudentEntity>>

    @Query("SELECT COUNT(*) FROM students WHERE classId = :classId")
    fun getStudentCountForClass(classId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>)

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    // Attendance Sessions
    @Query("SELECT COUNT(*) FROM attendance_sessions WHERE classId = :classId AND dateMillis = :dateMillis AND sessionType = :sessionType")
    suspend fun getSessionCountForDay(classId: Long, dateMillis: Long, sessionType: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: AttendanceSessionEntity): Long

    @Query("SELECT * FROM attendance_sessions ORDER BY dateMillis DESC, sessionNumber DESC")
    fun getAllSessions(): Flow<List<AttendanceSessionEntity>>

    @Query("SELECT * FROM attendance_sessions WHERE classId = :classId ORDER BY dateMillis DESC, sessionNumber DESC")
    fun getSessionsForClass(classId: Long): Flow<List<AttendanceSessionEntity>>

    @Delete
    suspend fun deleteSession(session: AttendanceSessionEntity)

    // Attendance Records
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<AttendanceRecordEntity>)

    @Query("SELECT * FROM attendance_records WHERE sessionId = :sessionId")
    suspend fun getRecordsForSession(sessionId: Long): List<AttendanceRecordEntity>

    @Query("DELETE FROM attendance_records WHERE sessionId = :sessionId")
    suspend fun deleteRecordsForSession(sessionId: Long)
}
