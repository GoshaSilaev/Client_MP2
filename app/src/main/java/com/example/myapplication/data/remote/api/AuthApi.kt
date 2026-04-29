package com.example.myapplication.data.remote.api

import com.example.myapplication.data.remote.dto.AuthResponseDto
import com.example.myapplication.data.remote.dto.LoginRequestDto
import com.example.myapplication.data.remote.dto.RegisterRequestDto
import com.example.myapplication.data.remote.dto.UserProfileResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApi {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @GET("api/auth/me")
    suspend fun getProfile(): UserProfileResponseDto
}
