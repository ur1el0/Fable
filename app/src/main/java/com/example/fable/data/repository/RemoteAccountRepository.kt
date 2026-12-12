package com.example.fable.data.repository

import com.example.fable.data.local.SecureSessionStore
import com.example.fable.data.remote.FableApiService
import com.example.fable.data.remote.dto.LoginRequestDto
import com.example.fable.data.remote.dto.PasswordResetConfirmRequestDto
import com.example.fable.data.remote.dto.PasswordResetRequestDto
import com.example.fable.data.remote.dto.ProfileUpdateRequestDto
import com.example.fable.data.remote.dto.RegisterRequestDto
import com.example.fable.data.remote.dto.toDomain
import com.example.fable.domain.model.Story
import com.example.fable.domain.model.UserProfile
import com.example.fable.domain.repository.AccountRepository
import com.example.fable.domain.util.suspendRunCatching

class RemoteAccountRepository(
    private val api: FableApiService,
    private val sessionStore: SecureSessionStore
) : AccountRepository {
    override fun hasSession(): Boolean = !sessionStore.readAccessToken().isNullOrBlank()

    override suspend fun currentUser(): Result<UserProfile> = suspendRunCatching {
        api.fetchCurrentUser().toDomain()
    }

    override suspend fun myStories(): Result<List<Story>> = suspendRunCatching {
        api.fetchMyStories().map { it.toDomain() }
    }

    override suspend fun signIn(email: String, password: String): Result<UserProfile> = suspendRunCatching {
        val response = api.login(LoginRequestDto(email.trim(), password))
        sessionStore.writeAccessToken(response.accessToken)
        response.user.toDomain()
    }

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        handle: String
    ): Result<UserProfile> = suspendRunCatching {
        val response = api.register(RegisterRequestDto(email.trim(), password, name.trim(), handle.trim()))
        sessionStore.writeAccessToken(response.accessToken)
        response.user.toDomain()
    }

    override suspend fun updateProfile(name: String, handle: String, bio: String): Result<UserProfile> = suspendRunCatching {
        api.updateProfile(ProfileUpdateRequestDto(name.trim(), handle.trim(), bio.trim())).toDomain()
    }

    override suspend fun requestPasswordReset(email: String): Result<String?> = suspendRunCatching {
        api.requestPasswordReset(PasswordResetRequestDto(email.trim())).recoveryToken
            ?.takeIf(String::isNotBlank)
    }

    override suspend fun confirmPasswordReset(token: String, newPassword: String): Result<Unit> = suspendRunCatching {
        api.confirmPasswordReset(PasswordResetConfirmRequestDto(token.trim(), newPassword))
    }

    override suspend fun signOut(): Result<Unit> = suspendRunCatching {
        val remoteResult = suspendRunCatching { api.logout() }
        sessionStore.clear()
        remoteResult.getOrThrow()
    }

    override suspend fun deleteAccount(): Result<Unit> = suspendRunCatching {
        api.deleteAccount()
        sessionStore.clear()
    }

    override fun clearLocalSession() {
        sessionStore.clear()
    }
}
