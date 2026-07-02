package com.example.data.repository

import com.example.data.db.*
import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    // Chat
    val chatMessages: Flow<List<ChatMessageEntity>> = appDao.getChatMessages()

    suspend fun insertChatMessage(message: ChatMessageEntity) {
        appDao.insertChatMessage(message)
    }

    suspend fun clearChatHistory() {
        appDao.clearChatHistory()
    }

    // Student Progress
    val studentProgress: Flow<StudentProgressEntity?> = appDao.getStudentProgress()

    suspend fun getStudentProgressDirect(): StudentProgressEntity? {
        return appDao.getStudentProgressDirect()
    }

    suspend fun insertOrUpdateStudentProgress(progress: StudentProgressEntity) {
        appDao.insertOrUpdateStudentProgress(progress)
    }

    // Practice Sessions
    val practiceSessions: Flow<List<PracticeSessionEntity>> = appDao.getAllPracticeSessions()

    suspend fun insertPracticeSession(session: PracticeSessionEntity) {
        appDao.insertPracticeSession(session)
    }
}
