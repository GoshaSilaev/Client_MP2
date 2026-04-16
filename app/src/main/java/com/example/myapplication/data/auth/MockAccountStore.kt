package com.example.myapplication.data.auth

data class MockAuthAccount(
    val userId: String,
    val email: String,
    val password: String
)

interface MockAccountStore {
    suspend fun getAccount(email: String): MockAuthAccount?
    suspend fun saveAccount(account: MockAuthAccount)
    suspend fun deleteAccount(email: String)
}
