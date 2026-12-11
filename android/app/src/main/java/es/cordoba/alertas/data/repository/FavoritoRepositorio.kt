package es.cordoba.alertas.data.repository

import es.cordoba.alertas.data.api.RetrofitClient
import es.cordoba.alertas.data.model.AgregarFavoritoDTO
import es.cordoba.alertas.data.model.Favorito

class FavoritoRepositorio {

    private val api = RetrofitClient.alertasApi

    private fun bearer(token: String) =
        if (token.startsWith("Bearer ")) token else "Bearer $token"

    // Obtiene todos los favoritos del usuario autenticado
    suspend fun obtenerFavoritos(token: String): Result<List<Favorito>> {
        return try {
            val response = api.obtenerFavoritos(bearer(token))
            if (response.isSuccessful && response.body() != null)
                Result.success(response.body()!!)
            else
                Result.failure(Exception("Error al obtener favoritos: ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Lista de municipios disponibles para agregar (endpoint público)
    suspend fun obtenerMunicipiosDisponibles(): Result<List<String>> {
        return try {
            val response = api.obtenerMunicipiosDisponibles()
            if (response.isSuccessful && response.body() != null)
                Result.success(response.body()!!)
            else
                Result.failure(Exception("Error al obtener municipios disponibles"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Agrega un municipio a los favoritos del usuario
    suspend fun agregarFavorito(token: String, nombreMunicipio: String): Result<Favorito> {
        return try {
            val response = api.agregarFavorito(bearer(token), AgregarFavoritoDTO(nombreMunicipio))
            if (response.isSuccessful && response.body() != null)
                Result.success(response.body()!!)
            else
                Result.failure(Exception("Error al agregar favorito: ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Elimina un favorito por su ID
    suspend fun eliminarFavorito(token: String, id: Long): Result<Unit> {
        return try {
            val response = api.eliminarFavorito(bearer(token), id)
            if (response.isSuccessful)
                Result.success(Unit)
            else
                Result.failure(Exception("Error al eliminar favorito: ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Activa o desactiva las notificaciones de un favorito
    suspend fun actualizarNotificaciones(
        token: String,
        id: Long,
        activas: Boolean
    ): Result<Favorito> {
        return try {
            val response = api.actualizarNotificaciones(bearer(token), id, activas)
            if (response.isSuccessful && response.body() != null)
                Result.success(response.body()!!)
            else
                Result.failure(Exception("Error al actualizar notificaciones: ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
