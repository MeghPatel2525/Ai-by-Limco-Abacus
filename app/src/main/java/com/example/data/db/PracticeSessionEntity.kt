package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "practice_sessions")
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionType: String, // "PRACTICE", "SPEED_TEST", "QUIZ"
    val date: Long = System.currentTimeMillis(),
    val totalQuestions: Int,
    val correctAnswers: Int,
    val difficulty: String, // "Easy", "Medium", "Hard"
    val level: Int
)
