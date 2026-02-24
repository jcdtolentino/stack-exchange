package com.example.stackexchange.data.repository

import com.example.stackexchange.data.api.StackExchangeApiService
import com.example.stackexchange.data.model.User
import javax.inject.Inject
import javax.inject.Singleton

data class UsersPage(
    val users: List<User>,
    val hasMore: Boolean
)

@Singleton
class UserRepository @Inject constructor(
    private val apiService: StackExchangeApiService
) {

    suspend fun getUsers(name: String? = null, page: Int = 1): Result<UsersPage> {
        return try {
            val response = apiService.searchUsers(name = name, page = page)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    Result.success(UsersPage(users = body.items, hasMore = body.hasMore))
                } else {
                    Result.failure(Exception("Empty response body"))
                }
            } else {
                Result.failure(Exception("API error: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
