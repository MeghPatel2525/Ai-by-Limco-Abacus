package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Chat messages
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatHistory()

    // Student Progress
    @Query("SELECT * FROM student_progress WHERE id = 1 LIMIT 1")
    fun getStudentProgress(): Flow<StudentProgressEntity?>

    @Query("SELECT * FROM student_progress WHERE id = 1 LIMIT 1")
    suspend fun getStudentProgressDirect(): StudentProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStudentProgress(progress: StudentProgressEntity)

    // Practice Sessions
    @Query("SELECT * FROM practice_sessions ORDER BY date DESC")
    fun getAllPracticeSessions(): Flow<List<PracticeSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPracticeSession(session: PracticeSessionEntity)
}
