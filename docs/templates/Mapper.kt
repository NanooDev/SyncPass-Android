package com.example.kotlin_login.docs.templates

/**
 * Plantilla de Mapper puro DTO -> Entidad/Dominio.
 * Las transformaciones viven en data/ (nunca en *Screen ni *ViewModel).
 */
fun RecursoRemoteDto.toDomainModel(): RecursoModel = RecursoModel(
    id = id,
    nombre = nombre,
    estado = estado
)

data class RecursoModel(
    val id: String,
    val nombre: String,
    val estado: String
)
