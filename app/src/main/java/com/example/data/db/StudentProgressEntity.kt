package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "student_progress")
data class StudentProgressEntity(
    @PrimaryKey val id: Int = 1, // Single profile local database
    val name: String = "Student",
    val preferredLanguage: String = "English", // "English", "Hindi", "Gujarati"
    val currentLevel: Int = 1, // Level 1 to 5
    val streak: Int = 1,
    val xp: Int = 0,
    val lastActiveDate: String = ""
)
