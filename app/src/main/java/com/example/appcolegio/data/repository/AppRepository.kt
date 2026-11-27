package com.example.appcolegio.data.repository

import com.example.appcolegio.data.model.*
import com.example.appcolegio.data.remote.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(@Suppress("UNUSED_PARAMETER") legacyDb: Any? = null) {
    private val remote = RemoteSchoolRepository(isDebug = true)
    private var subjects = emptyList<SubjectItem>()
    private var units = emptyMap<String, List<UnitItem>>()
    private var questions = emptyMap<String, List<QuizQuestion>>()
    private var profile = UserProfile("","", "", "", "")
    private var approval = UtpApprovalState("PENDIENTE", criteria = emptyList())
    private var config = AssignmentConfig()

    fun login(username: String, password: String): String? = null

    suspend fun loginFromApi(username: String, password: String): String {
        val response = remote.login(username, password)
        profile = profileFor(response.username, response.role)
        return response.role
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val apiSubjects = remote.api.subjects()
        val apiContents = remote.api.contents().map { remote.api.content(it.id) }
        subjects = apiSubjects.mapIndexed { index, item ->
            SubjectItem(item.id, item.nombre, item.subtitulo, 0, subjectColor(index))
        }
        val mapped = apiContents.groupBy { it.subjectId }.mapValues { (_, contents) ->
            contents.mapIndexed { index, content ->
                UnitItem(
                    id = content.id,
                    subjectId = content.subjectId,
                    subjectName = subjects.find { it.id == content.subjectId }?.name ?: "Asignatura",
                    unitNumber = content.unitNumber,
                    unitTitle = content.titulo,
                    description = content.descripcion,
                    progressPercent = content.progreso.coerceIn(0, 100),
                    createdAt = content.createdAt,
                    approvalStatus = content.estado,
                    observations = content.observaciones,
                    isAuthorizedByUtp = content.estado == "AUTORIZADO",
                    learningObjectives = content.objetivos.orEmpty().map { LearningObjective(it.code, it.description) }.toMutableList(),
                    contents = content.recursos.orEmpty().map {
                        ContentItem(it.title, it.title, it.bodyText ?: it.description.orEmpty())
                    }.toMutableList(),
                    interactiveContents = content.interactivos.orEmpty().map {
                        InteractiveItem(it.title, it.title, it.description.orEmpty())
                    }.toMutableList(),
                    quizzes = content.quizzes.orEmpty().map { QuizItem(it.id, it.titulo, emptyList(), it.max, it.used,
                        if (it.mejor_puntaje != null && it.total_preguntas != null) it.mejor_puntaje to it.total_preguntas else null) }.toMutableList()
                )
            }
        }
        units = mapped
        subjects = subjects.map { subject ->
            val subjectUnits = mapped[subject.id].orEmpty()
            val progress = subjectUnits.takeIf { it.isNotEmpty() }
                ?.map { it.progressPercent }
                ?.average()
                ?.toInt()
                ?: subject.progressPercent
            subject.copy(progressPercent = progress.coerceIn(0, 100))
        }
        val loadedQuestions = mutableMapOf<String, List<QuizQuestion>>()
        mapped.values.flatten().flatMap { it.quizzes }.forEach { quiz ->
            val apiQuestions = runCatching { remote.api.questions(quiz.id) }.getOrDefault(emptyList())
            loadedQuestions[quiz.id] = apiQuestions.map {
                QuizQuestion(it.id, title = it.title, contextText = it.contextText, options = it.options, correctIndex = -1)
            }
        }
        val enrichedQuestions = mutableMapOf<String, List<QuizQuestion>>()
        units = units.mapValues { (_, unitList) ->
            unitList.map { unit ->
                unit.copy(
                    quizzes = unit.quizzes.map { quiz ->
                        val quizQuestions = loadedQuestions[quiz.id].orEmpty().map { question ->
                            question.copy(subjectId = unit.subjectId, subjectName = unit.subjectName)
                        }
                        enrichedQuestions[quiz.id] = quizQuestions
                        quiz.copy(questions = quizQuestions)
                    }.toMutableList()
                )
            }
        }
        questions = enrichedQuestions
        approval = approval.copy(status = apiContents.firstOrNull()?.estado ?: "PENDIENTE")
    }

    suspend fun questionsForQuiz(quizId: String): List<QuizQuestion> = withContext(Dispatchers.IO) {
        val quizUnit = units.values.flatten().firstOrNull { unit -> unit.quizzes.any { it.id == quizId } }
        val result = remote.api.questions(quizId).map {
            QuizQuestion(
                it.id,
                subjectId = quizUnit?.subjectId ?: "",
                subjectName = quizUnit?.subjectName ?: "Asignatura",
                title = it.title,
                contextText = it.contextText,
                options = it.options,
                correctIndex = -1
            )
        }
        questions = questions + (quizId to result)
        result
    }

    fun getSubjects() = subjects
    fun getUnitsForSelectedSubject(subjectId: String) = units[subjectId].orEmpty()
    fun getAllUnits() = units.values.flatten()
    fun getQuestionsForSelectedSubject(subjectId: String) =
        units[subjectId].orEmpty().flatMap { it.quizzes }.flatMap { questions[it.id].orEmpty() }
    fun getQuestionsForQuiz(quizId: String) = questions[quizId].orEmpty()
    fun getInitialQuestions() = questions.values.flatten()
    fun getLearningObjectives() = units.values.flatten().flatMap { it.learningObjectives }
    fun getAssignmentConfig() = config
    fun getUtpStatus() = approval
    fun defaultProfiles() = listOf(profile)

    suspend fun saveContent(id: String?, content: NewContent) {
        if (id == null) remote.api.create(content) else remote.api.edit(id, content)
        refresh()
    }

    suspend fun createContent(content: NewContent) {
        remote.api.create(content)
        refresh()
    }

    suspend fun review(id: String, status: String, notes: String?) {
        remote.api.review(id, ReviewContent(status, notes))
        refresh()
    }

    suspend fun setAttempts(id: String, max: Int) {
        remote.api.limit(id, AttemptLimit(max))
        refresh()
    }

    suspend fun submit(quizId: String, answers: Map<Int, Int>) =
        remote.api.submit(quizId, QuizSubmission(answers))

    suspend fun markProgress(contentId: String, type: String, elementId: String = contentId) {
        remote.api.progress(contentId, ProgressRequest(type, elementId))
    }

    fun contentIdForQuiz(quizId: String): String? =
        units.values.flatten().firstOrNull { unit -> unit.quizzes.any { it.id == quizId } }?.id

    fun confirmAttempt(id: String, result: ApiResult) {
        units = units.mapValues { (_, list) -> list.map { unit ->
            unit.copy(quizzes = unit.quizzes.map { quiz ->
                if (quiz.id != id) quiz else quiz.copy(used = result.intento,
                    best = if ((quiz.best?.first ?: -1) > result.puntaje) quiz.best else result.puntaje to result.total)
            }.toMutableList())
        } }
    }

    fun currentProfile() = profile
    suspend fun createQuiz(id: String, quiz: NewQuiz) {
        remote.api.appendQuiz(id, quiz)
        refresh()
    }

    fun addQuizQuestion(question: QuizQuestion) = Unit
    fun updateAssignmentConfig(value: AssignmentConfig) { config = value }
    fun updateUtpStatus(value: String) { approval = approval.copy(status = value) }

    private fun profileFor(username: String, role: String): UserProfile {
        val label = when (role) {
            "UTP" -> "UTP"
            "DOCENTE" -> "Docente"
            else -> "Estudiante"
        }
        return UserProfile(username, username, label, label, username.take(2).uppercase())
    }

    private fun subjectColor(index: Int) = listOf(0xFF2E7D32, 0xFF6A1B9A, 0xFF1565C0, 0xFFD84315)[index % 4]
}
