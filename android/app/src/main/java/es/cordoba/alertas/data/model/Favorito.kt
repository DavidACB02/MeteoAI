package es.cordoba.alertas.data.model

import java.io.Serializable

// ── Modelo de municipio favorito ──────────────────────────────
data class Favorito(
    val id: Long,
    val nombreMunicipio: String,
    val latitud: Double,
    val longitud: Double,
    val ultimoNivelRiesgo: String,
    val notificacionesActivas: Boolean,
    val fechaAgregado: String?
) : Serializable {

    // Devuelve el color ARGB según el nivel de riesgo actual
    fun getNivelColor(): Int {
        return when (ultimoNivelRiesgo.lowercase()) {
            "rojo"     -> android.graphics.Color.parseColor("#F44336")
            "naranja"  -> android.graphics.Color.parseColor("#FF7043")
            "amarillo" -> android.graphics.Color.parseColor("#FFCA28")
            else       -> android.graphics.Color.parseColor("#00E676")
        }
    }

    // Texto legible del nivel
    fun getNivelTexto(): String {
        return when (ultimoNivelRiesgo.lowercase()) {
            "rojo"     -> "RIESGO EXTREMO"
            "naranja"  -> "RIESGO ALTO"
            "amarillo" -> "RIESGO MODERADO"
            else       -> "SIN RIESGO"
        }
    }
}

// ── DTO para añadir un favorito ───────────────────────────────
data class AgregarFavoritoDTO(
    val nombreMunicipio: String
)
