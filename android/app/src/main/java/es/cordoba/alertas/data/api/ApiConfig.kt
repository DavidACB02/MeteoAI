package es.cordoba.alertas.data.api

object ApiConfig {

    // IP de la Torre vía Tailscale
    private const val SERVER_IP = "TU_IP_DEL_SERVIDOR"

    // Spring Boot: Apache hace proxy en :8081 → VM:8080
    // El context-path de Spring Boot es /api/, por lo que
    // las URLs de Retrofit ya incluyen los endpoints sin /api/
    const val BASE_URL_BACKEND = "http://$SERVER_IP:8081/api/"

    // Motor IA Python (si se usa directamente)
    const val BASE_URL_IA = "http://$SERVER_IP:5002/"

    // Panel de administración Python
    const val BASE_URL_ADMIN = "http://$SERVER_IP:5050/"

    // Timeout de conexión en segundos
    const val TIMEOUT_SEGUNDOS = 30L
}
