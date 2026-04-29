package com.example.myapplication.data.remote.dto

data class RegisterRequestDto(
    val email: String,
    val password: String
)

data class LoginRequestDto(
    val email: String,
    val password: String
)

data class UserProfileResponseDto(
    val id: String,
    val email: String,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class AuthResponseDto(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val user: UserProfileResponseDto
)
