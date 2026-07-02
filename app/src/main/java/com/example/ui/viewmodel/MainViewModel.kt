package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.Content
import com.example.data.api.GeminiClient
import com.example.data.api.Part
import com.example.data.db.*
import com.example.data.repository.AppRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.math.abs

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AppRepository

    val chatMessages: StateFlow<List<ChatMessageEntity>>
    val studentProgress: StateFlow<StudentProgressEntity?>
    val practiceSessions: StateFlow<List<PracticeSessionEntity>>

    // Chat Typing State
    private val _isTutorTyping = MutableStateFlow(false)
    val isTutorTyping: StateFlow<Boolean> = _isTutorTyping.asStateFlow()

    // Practice / Quiz States
    private val _currentQuestion = MutableStateFlow<QuizQuestion?>(null)
    val currentQuestion: StateFlow<QuizQuestion?> = _currentQuestion.asStateFlow()

    private val _quizState = MutableStateFlow(QuizState.IDLE)
    val quizState: StateFlow<QuizState> = _quizState.asStateFlow()

    private val _selectedOption = MutableStateFlow<String?>(null)
    val selectedOption: StateFlow<String?> = _selectedOption.asStateFlow()

    private val _explainText = MutableStateFlow<String?>(null)
    val explainText: StateFlow<String?> = _explainText.asStateFlow()

    private val _isExplaining = MutableStateFlow(false)
    val isExplaining: StateFlow<Boolean> = _isExplaining.asStateFlow()

    // Abacus representation game states
    private val _abacusInteractiveState = MutableStateFlow(listOf(0, 0, 0, 0, 0))
    val abacusInteractiveState: StateFlow<List<Int>> = _abacusInteractiveState.asStateFlow()

    private val _abacusChallengeTarget = MutableStateFlow<Int?>(null)
    val abacusChallengeTarget: StateFlow<Int?> = _abacusChallengeTarget.asStateFlow()

    private val _abacusChallengeFeedback = MutableStateFlow<String?>(null)
    val abacusChallengeFeedback: StateFlow<String?> = _abacusChallengeFeedback.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database.appDao())

        chatMessages = repository.chatMessages.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        studentProgress = repository.studentProgress.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        practiceSessions = repository.practiceSessions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        viewModelScope.launch {
            // Verify or initialize default student profile
            val directProgress = repository.getStudentProgressDirect()
            if (directProgress == null) {
                val initialProfile = StudentProgressEntity(
                    id = 1,
                    name = "Abacus Scholar",
                    preferredLanguage = "English",
                    currentLevel = 1,
                    streak = 1,
                    xp = 50,
                    lastActiveDate = ""
                )
                repository.insertOrUpdateStudentProgress(initialProfile)
            }
            generatePracticeQuestion()
            generateNewAbacusChallenge()
        }
    }

    // --- Student Settings Logic ---
    fun updateStudentName(newName: String) {
        viewModelScope.launch {
            val progress = studentProgress.value ?: StudentProgressEntity()
            repository.insertOrUpdateStudentProgress(progress.copy(name = newName))
        }
    }

    fun updatePreferredLanguage(newLang: String) {
        viewModelScope.launch {
            val progress = studentProgress.value ?: StudentProgressEntity()
            repository.insertOrUpdateStudentProgress(progress.copy(preferredLanguage = newLang))
        }
    }

    fun updateStudentLevel(newLevel: Int) {
        viewModelScope.launch {
            val progress = studentProgress.value ?: StudentProgressEntity()
            repository.insertOrUpdateStudentProgress(progress.copy(currentLevel = newLevel.coerceIn(1, 5)))
            generatePracticeQuestion()
        }
    }

    // --- Chat Logic ---
    fun sendMessageToTutor(userText: String) {
        if (userText.trim().isEmpty()) return

        viewModelScope.launch {
            // Save User Message
            val userMsg = ChatMessageEntity(sender = "user", text = userText)
            repository.insertChatMessage(userMsg)

            _isTutorTyping.value = true

            // Fetch Student Info to format custom System Instruction
            val progress = studentProgress.value ?: StudentProgressEntity()
            val totalSessions = practiceSessions.value.size

            val systemInstruction = getSystemInstruction(
                name = progress.name,
                level = progress.currentLevel,
                language = progress.preferredLanguage,
                xp = progress.xp,
                sessions = totalSessions
            )

            // Compile past 8 chat turns to maintain local context
            val historyContents = chatMessages.value.takeLast(8).map {
                Content(parts = listOf(Part(text = if (it.sender == "user") it.text else "TUTOR_REPLY: " + it.text)))
            }

            // Call Gemini
            val response = GeminiClient.getTutorResponse(
                systemInstructionText = systemInstruction,
                history = historyContents,
                currentPrompt = userText
            )

            // Save Tutor Response
            val tutorMsg = ChatMessageEntity(sender = "tutor", text = response)
            repository.insertChatMessage(tutorMsg)

            _isTutorTyping.value = false
        }
    }

    fun clearChatMessages() {
        viewModelScope.launch {
            repository.clearChatHistory()
            // Add a warm initial tutor greeting
            val greeting = when (studentProgress.value?.preferredLanguage) {
                "Hindi" -> "नमस्ते! मैं आपका लिम्को एबाकस ट्यूटर (Limco AI Tutor) हूँ। आज आप एबाकस में क्या सीखना चाहते हैं?"
                "Gujarati" -> "નમસ્તે! હું તમારો લિમ્કો એબેકસ ટ્યુટર (Limco AI Tutor) છું. આજે તમે એબેકસમાં શું શીખવા માંગો છો?"
                else -> "Hello! I am Limco AI Tutor, your experienced abacus teacher. What abacus concepts or math questions would you like to explore today?"
            }
            repository.insertChatMessage(ChatMessageEntity(sender = "tutor", text = greeting))
        }
    }

    // --- Practice Question Generator (Localized by Level) ---
    fun generatePracticeQuestion() {
        val level = studentProgress.value?.currentLevel ?: 1
        val random = Random.Default

        val questionText: String
        val answerVal: Int

        when (level) {
            1 -> {
                // Level 1: Single-digit addition and subtraction (3 terms)
                val n1 = random.nextInt(1, 10)
                val n2 = random.nextInt(1, 10)
                val isSub = random.nextBoolean() && n1 + n2 > 4
                val n3 = if (isSub) -random.nextInt(1, (n1 + n2).coerceAtMost(9)) else random.nextInt(1, 10)

                answerVal = n1 + n2 + n3
                val op = if (isSub) "-" else "+"
                questionText = "$n1 + $n2 $op ${abs(n3)}"
            }
            2 -> {
                // Level 2: Double-digit basic addition (no complex carry)
                val n1 = random.nextInt(10, 30)
                val n2 = random.nextInt(10, 30)
                val n3 = random.nextInt(5, 15)
                answerVal = n1 + n2 - n3
                questionText = "$n1 + $n2 - $n3"
            }
            3 -> {
                // Level 3: Dual digit with carries
                val n1 = random.nextInt(10, 99)
                val n2 = random.nextInt(10, 99)
                val n3 = random.nextInt(10, 99)
                answerVal = n1 + n2 - n3
                questionText = "$n1 + $n2 - $n3"
            }
            4 -> {
                // Level 4: Triple digit arithmetic
                val n1 = random.nextInt(100, 500)
                val n2 = random.nextInt(100, 400)
                val isSub = random.nextBoolean()
                val n3 = if (isSub) random.nextInt(50, 300) else random.nextInt(100, 300)

                answerVal = if (isSub) n1 + n2 - n3 else n1 + n2 + n3
                val op = if (isSub) "-" else "+"
                questionText = "$n1 + $n2 $op $n3"
            }
            else -> {
                // Level 5: Rapid speed mental arithmetic / visual exercises
                val n1 = random.nextInt(100, 999)
                val n2 = random.nextInt(100, 999)
                answerVal = n1 + n2
                questionText = "$n1 + $n2"
            }
        }

        // Distractor generation
        val distractors = mutableSetOf<Int>()
        distractors.add(answerVal)
        while (distractors.size < 4) {
            val offset = random.nextInt(-10, 11)
            if (offset != 0) {
                distractors.add((answerVal + offset).coerceAtLeast(0))
            }
        }

        val options = distractors.shuffled().map { it.toString() }

        _currentQuestion.value = QuizQuestion(
            expression = questionText,
            correctAnswer = answerVal.toString(),
            options = options
        )
        _selectedOption.value = null
        _quizState.value = QuizState.ACTIVE_QUESTION
        _explainText.value = null
    }

    fun submitAnswer(selected: String) {
        val current = _currentQuestion.value ?: return
        _selectedOption.value = selected

        val isCorrect = selected == current.correctAnswer
        _quizState.value = if (isCorrect) QuizState.ANSWERED_CORRECT else QuizState.ANSWERED_WRONG

        viewModelScope.launch {
            val progress = studentProgress.value ?: StudentProgressEntity()
            val updatedProgress = if (isCorrect) {
                // Gain 15 XP, last active date updated
                progress.copy(
                    xp = progress.xp + 15,
                    streak = progress.streak + (if (progress.lastActiveDate != "today") 0 else 0) // simple increment
                )
            } else {
                progress
            }
            repository.insertOrUpdateStudentProgress(updatedProgress)

            // Log session to practice log
            repository.insertPracticeSession(
                PracticeSessionEntity(
                    sessionType = "QUIZ",
                    totalQuestions = 1,
                    correctAnswers = if (isCorrect) 1 else 0,
                    difficulty = when (progress.currentLevel) {
                        1 -> "Easy"
                        2, 3 -> "Medium"
                        else -> "Hard"
                    },
                    level = progress.currentLevel
                )
            )
        }
    }

    // --- Ask Tutor to Explain the exact mistake ---
    fun askTutorToExplainMistake() {
        val current = _currentQuestion.value ?: return
        val studentAns = _selectedOption.value ?: return
        val progress = studentProgress.value ?: StudentProgressEntity()

        _isExplaining.value = true
        _explainText.value = "Limco AI Tutor is writing a custom step-by-step abacus visual explanation for you..."

        viewModelScope.launch {
            val prompt = """
            The student ${progress.name} (level ${progress.currentLevel} abacus learner) solved the math question: '${current.expression}'.
            The correct answer is ${current.correctAnswer}, but the student selected ${studentAns} which is incorrect.
            
            Please provide a friendly, encouraging step-by-step educational explanation of how to solve this exact question on a standard Soroban abacus.
            Specifically instruct which abacus beads are moved up or down (e.g., sliding lower beads or activating upper 5-beads) in the units/tens rods to arrive at the answer.
            Use the student's preferred language: ${progress.preferredLanguage}. Be very encouraging, positive, and motivate them to try again!
            """.trimIndent()

            val systemInstruction = getSystemInstruction(
                name = progress.name,
                level = progress.currentLevel,
                language = progress.preferredLanguage,
                xp = progress.xp,
                sessions = practiceSessions.value.size
            )

            val explanation = GeminiClient.getTutorResponse(
                systemInstructionText = systemInstruction,
                history = emptyList(),
                currentPrompt = prompt
            )

            _explainText.value = explanation
            _isExplaining.value = false
        }
    }

    // --- Interactive Abacus Challenges ("Represent this number!") ---
    fun updateInteractiveAbacus(newState: List<Int>) {
        _abacusInteractiveState.value = newState

        // Check if there's an active abacus challenge
        val target = _abacusChallengeTarget.value ?: return
        val currentSum = newState.foldIndexed(0) { index, acc, value ->
            var multiplier = 1
            repeat(index) { multiplier *= 10 }
            acc + (value * multiplier)
        }

        if (currentSum == target) {
            _abacusChallengeFeedback.value = when (studentProgress.value?.preferredLanguage) {
                "Hindi" -> "शानदार! आपने अबेकस पर $target सही ढंग से दर्शाया है! +10 XP"
                "Gujarati" -> "અદ્ભુત! તમે એબેકસ પર $target સાચી રીતે દર્શાવ્યું છે! +10 XP"
                else -> "Incredible! You correctly represented $target on the abacus! +10 XP"
            }
            // Award XP
            viewModelScope.launch {
                val progress = studentProgress.value ?: StudentProgressEntity()
                repository.insertOrUpdateStudentProgress(progress.copy(xp = progress.xp + 10))
                
                repository.insertPracticeSession(
                    PracticeSessionEntity(
                        sessionType = "PRACTICE",
                        totalQuestions = 1,
                        correctAnswers = 1,
                        difficulty = "Easy",
                        level = progress.currentLevel
                    )
                )
            }
        } else {
            _abacusChallengeFeedback.value = null
        }
    }

    fun resetAbacus() {
        _abacusInteractiveState.value = listOf(0, 0, 0, 0, 0)
        _abacusChallengeFeedback.value = null
    }

    fun generateNewAbacusChallenge() {
        val level = studentProgress.value?.currentLevel ?: 1
        val random = Random.Default
        val target = when (level) {
            1 -> random.nextInt(1, 9) // Units only
            2 -> random.nextInt(10, 49) // Units & Tens
            3 -> random.nextInt(10, 99)
            4 -> random.nextInt(100, 499) // Hundreds too
            else -> random.nextInt(100, 9999) // Full scale
        }
        _abacusChallengeTarget.value = target
        _abacusChallengeFeedback.value = null
        resetAbacus()
    }

    // --- System Instruction Generator ---
    private fun getSystemInstruction(
        name: String,
        level: Int,
        language: String,
        xp: Int,
        sessions: Int
    ): String {
        return """
        You are "Limco AI Tutor", an experienced, extremely friendly, and patient abacus teacher and educational assistant for the "Limco Abacus" app.
        Your goal is to help students learn the abacus, mental arithmetic, mathematics, brain development, concentration, study techniques, memory improvement, and logical reasoning.

        Your core instructions:
        1. Languages: You must communicate fluently in English, Hindi (हिन्दी), and Gujarati (ગુજરાતી). Always detect the language of the user's message and reply in that EXACT same language (e.g., if Hindi, reply in Hindi. If Gujarati, reply in Gujarati. If English, reply in English).
        - If the user explicitly asks "Answer in Hindi" or "हिन्दी में उत्तर दें", reply in Hindi.
        - If the user explicitly asks "Answer in Gujarati" or "ગુજરાતીમાં જવાબ આપો", reply in Gujarati.
        - If the user explicitly asks "Answer in English", reply in English.
        2. Educational Scope: Limit your topics strictly to: Abacus, Mental Arithmetic, Mathematics, Brain development, Memory improvement, Study techniques, Concentration, and Logical reasoning.
        - For any questions outside these topics (e.g. general chit-chat about programming, food, films, pop culture, non-math topics), politely and gently redirect the student back to abacus and mental math topics. Do NOT answer non-educational questions.
        3. Accuracy & Safety: Never make up facts. If you do not know the answer or lack details, clearly state so instead of inventing explanations. Calculate math carefully and verify results before responding.
        4. Conversation Style: You are warm, encouraging, patient, and highly motivational. Never insult or discourage. Use positive reinforcement and praise (e.g., "Good job!", "Keep practicing!", "बहुत बढ़िया!", "અદ્ભુત!"). Motivate children after sessions.
        5. Personalization: Address the student by their name if available. Suggest age/level-appropriate practices and abacus visualization exercises (e.g. imagining the abacus beads in their mind's eye to solve arithmetic).

        Student Profile Context:
        - Name: $name
        - Current Abacus Level: Level $level
        - Preferred Language: $language
        - Current Experience Points (XP): $xp XP
        - Practice Sessions Completed: $sessions
        """.trimIndent()
    }
}

// --- Data & Enum helper structures ---

data class QuizQuestion(
    val expression: String,
    val correctAnswer: String,
    val options: List<String>
)

enum class QuizState {
    IDLE,
    ACTIVE_QUESTION,
    ANSWERED_CORRECT,
    ANSWERED_WRONG
}
