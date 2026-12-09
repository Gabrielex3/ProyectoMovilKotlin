package com.example.appcolegio.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class ApiSubject(val id: String, val nombre: String, val subtitulo: String)
data class ApiContent(
    val id: String,
    @SerializedName("asignatura_id") val subjectId: String,
    val titulo: String,
    val descripcion: String,
    @SerializedName("progreso_personalizado") val progreso: Double = 0.0,
    val estado: String,
    val observaciones: String?,
    val recursos: List<ApiResource>?,
    val interactivos: List<ApiResource>?,
    val objetivos: List<ApiObjective>?,
    @SerializedName("numero_unidad") val unitNumber: Int,
    @SerializedName("creado_en") val createdAt: String?,
    val quizzes: List<ApiQuiz>?,
    @SerializedName("informe_validado") val reportValidated: Int = 0
)
data class ApiResource(val title: String, val bodyText: String?, val description: String?)
data class ApiObjective(val code: String, val description: String)
data class ApiQuiz(
    val id: String,
    val titulo: String,
    @SerializedName("max_intentos") val max: Int,
    @SerializedName("intentos_realizados") val used: Int,
    val mejor_puntaje: Int?, val total_preguntas: Int?
)
data class ApiQuestion(val id: Int, val title: String, val contextText: String, val options: List<String>, val correctIndex: Int? = null)
data class ApiFeedbackQuestion(
    val id: Int,
    val title: String,
    val contextText: String,
    val options: List<String>,
    val correctIndex: Int,
    val userSelectedIndex: Int?
)
data class NewQuestion(val title: String, val contextText: String, val options: List<String>, val correctIndex: Int)
data class NewQuiz(val title: String, val maxIntentos: Int, val questions: List<NewQuestion>)
data class NewContent(
    val subjectId: String,
    val unitNumber: Int,
    val title: String,
    val description: String,
    val quizzes: List<NewQuiz>,
    val recursos: List<Map<String, Any?>> = emptyList(),
    val interactivos: List<Map<String, Any?>> = emptyList(),
    val objetivos: List<Map<String, Any?>> = emptyList()
)
data class ReviewContent(val estado: String, val observaciones: String?)
data class AttemptLimit(val maxIntentos: Int)
data class QuizSubmission(val answers: Map<Int, Int>)
data class ProgressRequest(val tipo: String, val elementoId: String, val porcentaje: Int = 0)
data class ApiResult(
    val intento: Int,
    val puntaje: Int,
    val total: Int,
    val correctAnswers: Map<Int, Int> = emptyMap()
)

data class CourseProgress(val estudiante: String, val asignatura: String, val total: Long, val completados: Long)

data class StudentCatalog(val subjects: List<ApiSubject>, val contents: List<ApiContent>)

data class LoginRequest(val username: String, val password: String)
data class LoginResponse(val id: Long, val username: String, val role: String)

interface SchoolRest {
    @GET("api/estudiante/catalogo") suspend fun studentCatalog(): StudentCatalog
    @GET("api/docente/progreso") suspend fun courseProgress(): List<CourseProgress>
    @POST("api/auth/login") suspend fun login(@Body request: LoginRequest): LoginResponse
    @GET("api/asignaturas") suspend fun subjects(): List<ApiSubject>
    @GET("api/contenidos") suspend fun contents(): List<ApiContent>
    @GET("api/contenidos/{id}") suspend fun content(@Path("id") id: String): ApiContent
    @PUT("api/contenidos/{id}") suspend fun edit(@Path("id") id: String, @Body content: NewContent)
    @POST("api/contenidos/{id}/quizzes") suspend fun appendQuiz(@Path("id") id: String, @Body quiz: NewQuiz)
    @POST("api/contenidos") suspend fun create(@Body content: NewContent): Map<String, String>
    @PATCH("api/contenidos/{id}/autorizar") suspend fun review(@Path("id") id: String, @Body review: ReviewContent)
    @PATCH("api/actividades/{id}/intentos") suspend fun limit(@Path("id") id: String, @Body limit: AttemptLimit)
    @GET("api/actividades/{id}/preguntas") suspend fun questions(@Path("id") id: String): List<ApiQuestion>
    @GET("api/actividades/{id}/retroalimentacion") suspend fun feedback(@Path("id") id: String): List<ApiFeedbackQuestion>
    @POST("api/actividades/{id}/intentos") suspend fun submit(@Path("id") id: String, @Body answers: QuizSubmission): ApiResult
    @POST("api/progreso/{id}") suspend fun progress(@Path("id") id: String, @Body request: ProgressRequest)
    @POST("api/docente/informes/{id}/validar") suspend fun validate(@Path("id") id: String)
    @GET("api/docente/informes/{id}/descargar") suspend fun download(@Path("id") id: String): ResponseBody
}

class RemoteSchoolRepository(isDebug: Boolean, baseUrl: String = "http://localhost:8080/") {
    @Volatile private var authorization: String? = null
    val api: SchoolRest = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(OkHttpClient.Builder().apply {
            addInterceptor { chain ->
                val request = chain.request()
                val credential = authorization
                chain.proceed(if (credential == null) request else request.newBuilder()
                    .header("Authorization", credential).build())
            }
            if (isDebug) {
                addInterceptor(HttpLoggingInterceptor().apply {
                    redactHeader("Authorization")
                    level = HttpLoggingInterceptor.Level.BASIC
                })
            }
        }.build())
        .addConverterFactory(GsonConverterFactory.create())
        .build().create(SchoolRest::class.java)

    suspend fun login(username: String, password: String): LoginResponse {
        val response = api.login(LoginRequest(username, password))
        authorization = Credentials.basic(username, password, Charsets.UTF_8)
        return response
    }

    fun logout() {
        authorization = null
    }
}
