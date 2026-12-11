package es.cordoba.alertas.data.repository

import es.cordoba.alertas.data.api.RetrofitClient
import es.cordoba.alertas.data.model.PreguntaChatDTO
import es.cordoba.alertas.data.model.RespuestaChatDTO

class ChatRepositorio {

    private val api = RetrofitClient.alertasApi

    // Añade "Bearer " al token si no lo tiene ya
    private fun bearer(token: String) =
        if (token.startsWith("Bearer ")) token else "Bearer $token"

    // Envía una pregunta al asistente IA
    suspend fun enviarPregunta(
        token: String,
        mensaje: String,
        conversacionId: String? = null
    ): Result<RespuestaChatDTO> {
        return try {
            val peticion = PreguntaChatDTO(mensaje, conversacionId)
            val response = api.preguntarChat(bearer(token), peticion)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Error en el chat: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Obtiene la lista de IDs de conversaciones recientes
    suspend fun obtenerConversaciones(token: String): Result<List<String>> {
        return try {
            val response = api.obtenerConversaciones(bearer(token))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Error al obtener conversaciones"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Obtiene el historial de mensajes de una conversación concreta
    suspend fun obtenerHistorial(
        token: String,
        conversacionId: String
    ): Result<List<Map<String, Any>>> {
        return try {
            val response = api.obtenerHistorialChat(bearer(token), conversacionId)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Error al obtener historial"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
