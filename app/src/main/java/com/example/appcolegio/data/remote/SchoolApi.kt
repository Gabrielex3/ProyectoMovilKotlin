package com.example.appcolegio.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

data class LoginRequest(val username: String, val password: String)
data class LoginResponse(val id: Long, val username: String, val role: String)
data class SubjectDto(val id: Long, val name: String)
data class QuizDto(val id: Long, val title: String, val subject: SubjectDto, val maxAttempts: Int, val authorized: Boolean)
data class AttemptDto(val id: Long, val username: String, val quizId: Long, val score: Int, val createdAt: String)

interface SchoolApi {
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @GET("api/estudiante/contenidos")
    suspend fun studentContent(): String

    @POST("api/utp/contenidos/{id}/autorizar")
    suspend fun authorizeContent(@Path("id") id: Long): String

    @POST("api/docente/contenidos")
    suspend fun createContent(@Body content: Map<String, String>): Map<String, String>

    @GET("api/docente/informes/{id}/descargar")
    suspend fun downloadReport(@Path("id") id: Long): String

    @POST("api/docente/actividades/{id}/intentos")
    suspend fun defineAttempts(@Path("id") id: Long, @Query("max") max: Int): String

    @GET("api/asignaturas")
    suspend fun subjects(): List<SubjectDto>

    @GET("api/asignaturas/{id}/quizzes")
    suspend fun quizzes(@Path("id") subjectId: Long): List<QuizDto>

    @POST("api/estudiante/quizzes/{id}/intentos")
    suspend fun submitAttempt(@Path("id") quizId: Long, @Query("username") username: String, @Query("score") score: Int): AttemptDto

    @GET("api/docente/quizzes/{id}/intentos")
    suspend fun attempts(@Path("id") quizId: Long): List<AttemptDto>
}

object SchoolApiProvider {
    // En desarrollo, adb reverse conecta el localhost del teléfono con el backend del computador.
    private const val BASE_URL = "http://localhost:8080/"
    val api: SchoolApi by lazy {
        Retrofit.Builder().baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create()).build()
            .create(SchoolApi::class.java)
    }
}