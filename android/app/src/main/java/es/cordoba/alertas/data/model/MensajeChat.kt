package es.cordoba.alertas.data.model

import java.io.Serializable

// ── Modelo de mensaje en el chat ──────────────────────────────
data class MensajeChat(
    val id: Long? = null,
    val conversacionId: String? = null,
    val origen: String,            // "USUARIO" o "ASISTENTE"
    val contenido: String,
    val fechaEnvio: String? = null,
    val nivelRiesgo: String? = null,
    val esAlertaAutomatica: Boolean = false
) : Serializable

// ── DTO para enviar pregunta al backend ───────────────────────
data class PreguntaChatDTO(
    val mensaje: String,
    val conversacionId: String? = null
)

// ── DTO de respuesta del backend ──────────────────────────────
data class RespuestaChatDTO(
    val idMensaje: Long?,
    val conversacionId: String,
    val respuesta: String,
    val municipioDetectado: String?,
    val nivelRiesgo: String?,
    val recomendaciones: List<String>?,
    val fechaRespuesta: String?,
    val esAlertaAutomatica: Boolean
)
