package com.example.kotlin_login.docs.templates

import com.google.gson.annotations.SerializedName

/**
 * Plantilla estándar de DTO remoto en SyncPass (Retrofit + Gson).
 * No exponer DTOs fuera de la capa data/.
 */
data class RecursoRemoteDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val nombre: String = "",
    @SerializedName("status") val estado: String = "Activo"
)
