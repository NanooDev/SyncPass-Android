package com.example.kotlin_login.data.remote

import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApiService {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("api/auth/registro")
    suspend fun register(@Body body: RegisterRequest): LoginResponse
}
