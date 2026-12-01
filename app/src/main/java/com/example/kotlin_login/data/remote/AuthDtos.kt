package com.example.kotlin_login.data.remote

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("username") val username: String,
    @SerializedName("password") val password: String,
    @SerializedName("email") val email: String = username
)

data class RegisterRequest(
    @SerializedName("nombre") val nombre: String,
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("roles") val roles: List<String> = listOf("attendee"),
    @SerializedName("action") val action: String = "register"
)

data class AuthSessionUserDto(
    val id: String? = null,
    val email: String? = null,
    val name: String? = null,
    val roles: List<String> = emptyList()
)

data class AuthSessionDataDto(
    @SerializedName("accessToken") val accessToken: String? = null,
    @SerializedName("idToken") val idToken: String? = null,
    @SerializedName("user") val user: AuthSessionUserDto? = null
)

data class LoginResponse(
    val access_token: String = "",
    val token_type: String = "Bearer",
    val expires_in: Long = 3600,
    val user: UserDto? = null,
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("mensaje") val mensaje: String? = null,
    @SerializedName("error") val error: String? = null,
    @SerializedName("data") val data: AuthSessionDataDto? = null
) {
    fun resolvedAccessToken(): String =
        access_token.ifBlank { data?.accessToken.orEmpty() }.ifBlank { data?.idToken.orEmpty() }

    fun resolvedMessage(): String? =
        listOfNotNull(mensaje, message, error).firstOrNull { it.isNotBlank() }
}

data class UserDto(
    val id: Int? = null,
    val username: String? = null,
    val email: String? = null
)
