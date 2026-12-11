package es.cordoba.alertas.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import es.cordoba.alertas.modelo.enumeracion.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ============================================================================
 * DTO: Alerta
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertaDTO {
    
    private Long idAlerta;
    
    @NotNull(message = "La zona es obligatoria")
    private Integer idZona;
    
    private String nombreZona;
    private String municipio;
    
    private Long idPrediccion;
    
    @NotNull(message = "El tipo de alerta es obligatorio")
    private TipoAlerta tipoAlerta;
    
    @NotNull(message = "El nivel de riesgo es obligatorio")
    private NivelRiesgo nivelRiesgo;
    
    @NotBlank(message = "El título es obligatorio")
    @Size(max = 200, message = "El título no puede exceder 200 caracteres")
    private String titulo;
    
    @NotBlank(message = "El mensaje es obligatorio")
    private String mensaje;
    
    private String recomendaciones;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaEmision;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaInicioValidez;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaFinValidez;
    
    private Boolean activa;
    private Integer usuariosNotificados;
    private Integer confirmacionesLectura;
    private Double tasaConfirmacion;
    
    // Información adicional
    private String codigoColor;
    private Long horasRestantes;
}


/**
 * ============================================================================
 * DTO: Usuario
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioDTO {
    
    private Long idUsuario;
    
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    private String nombre;
    
    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150)
    private String apellidos;
    
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe ser válido")
    private String email;
    
    @Pattern(regexp = "^(\\+34)?[6789]\\d{8}$", message = "Teléfono inválido")
    private String telefono;
    
    private Double latitud;
    private Double longitud;
    private String municipio;
    private String tokenFcm;
    private Boolean notificacionesActivas;
    private Boolean ubicacionCompartida;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaRegistro;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime ultimoAcceso;
    
    private Boolean activo;
    
    // Campo calculado
    private String nombreCompleto;
}


/**
 * ============================================================================
 * DTO: Zona de Riesgo
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZonaRiesgoDTO {
    
    private Integer idZona;
    
    @NotBlank(message = "El nombre de la zona es obligatorio")
    private String nombreZona;
    
    @NotBlank(message = "El municipio es obligatorio")
    private String municipio;
    
    @NotNull(message = "El tipo de zona es obligatorio")
    private TipoZona tipoZona;
    
    @NotBlank(message = "La geometría GeoJSON es obligatoria")
    private String geometriaGeojson;
    
    @NotNull(message = "La latitud del centro es obligatoria")
    private Double latitudCentro;
    
    @NotNull(message = "La longitud del centro es obligatoria")
    private Double longitudCentro;
    
    private Double altitudMedia;
    private Double pendienteMedia;
    private Double superficieKm2;
    private Integer poblacionEstimada;
    private NivelRiesgoBase nivelRiesgoBase;
    private String cuencaHidrografica;
    private Boolean activa;
    
    // Información adicional
    private NivelRiesgo nivelRiesgoActual;
    private String alertaActiva;
    private Double densidadPoblacion;
    private Double factorVulnerabilidad;
}


/**
 * ============================================================================
 * DTO: Predicción
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrediccionDTO {
    
    private Long idPrediccion;
    private Integer idZona;
    private String nombreZona;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaPrediccion;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaObjetivo;
    
    @NotNull(message = "El horizonte es obligatorio")
    private Integer horizonteHoras;
    
    @NotNull(message = "El nivel de riesgo es obligatorio")
    private NivelRiesgo nivelRiesgo;
    
    @NotNull(message = "La probabilidad es obligatoria")
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private Double probabilidad;
    
    private Double precipitacionPrevista;
    private Double caudalEstimado;
    private String factoresPrincipales;
    private List<String> factoresPrincipalesList;
    
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private Double confianzaModelo;
    
    private String versionModelo;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaCalculo;
    
    private Boolean validada;
    private NivelRiesgo resultadoReal;
    private Boolean esAcertada;
    private Integer nivelUrgencia;
}


/**
 * ============================================================================
 * DTO: Respuesta Genérica
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RespuestaDTO<T> {
    
    private Boolean exito;
    private String mensaje;
    private T datos;
    private LocalDateTime timestamp;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime getTimestamp() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
        return timestamp;
    }
}


/**
 * ============================================================================
 * DTO: Solicitud de Login
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequestDTO {
    
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "Email inválido")
    private String email;
    
    @NotBlank(message = "La contraseña es obligatoria")
    private String contrasena;
}


/**
 * ============================================================================
 * DTO: Respuesta de Login
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginResponseDTO {
    
    private String token;
    private String tipoToken;
    private Long idUsuario;
    private String email;
    private String nombreCompleto;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaExpiracion;
}


/**
 * ============================================================================
 * DTO: Solicitud de Registro
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistroRequestDTO {
    
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    private String nombre;
    
    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150)
    private String apellidos;
    
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "Email inválido")
    private String email;
    
    @Pattern(regexp = "^(\\+34)?[6789]\\d{8}$", message = "Teléfono inválido")
    private String telefono;
    
    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
        message = "La contraseña debe contener mayúsculas, minúsculas y números"
    )
    private String contrasena;
    
    private String contrasenaConfirmacion;
    
    private Double latitud;
    private Double longitud;
    private String municipio;
    private Boolean aceptaTerminos;
}


/**
 * ============================================================================
 * DTO: Solicitud de Predicción
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudPrediccionDTO {
    
    @NotNull
    private Double precipitacionAcumulada;
    
    @NotNull
    private Double intensidadLluvia;
    
    @NotNull
    private Double caudalRio;
    
    @NotNull
    private Double nivelEmbalse;
    
    @NotNull
    private Double altitudZona;
    
    @NotNull
    private Double pendienteTerreno;
    
    @NotNull
    private Double latitud;
    
    @NotNull
    private Double longitud;
    
    @NotNull
    @Min(1) @Max(12)
    private Integer mes;
    
    @NotNull
    @Min(0) @Max(3)
    private Integer estacion;
    
    @NotNull
    @Min(0)
    private Integer eventosHistoricos;
    
    private Double humedad;
    private Double temperatura;
}


/**
 * ============================================================================
 * DTO: Datos Meteorológicos
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatosMeteorologicosDTO {
    
    private Long idDato;
    private String idEstacion;
    private String nombreEstacion;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaHora;
    
    private Double temperatura;
    private Double humedad;
    private Double precipitacionMm;
    private Double precipitacionAcumulada24h;
    private Double intensidadLluvia;
    private Double presionAtmosferica;
    private Double velocidadViento;
    private Integer direccionViento;
    private Double visibilidadKm;
}


/**
 * ============================================================================
 * DTO: Datos Hidrológicos
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatosHidrologicosDTO {
    
    private Long idHidro;
    private String idAforo;
    private String nombreEstacion;
    private String tipo;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaHora;
    
    private Double caudalM3s;
    private Double nivelAguaM;
    private Double volumenEmbalseHm3;
    private Double porcentajeLlenado;
    private TendenciaHidrologica tendencia;
    
    // Umbrales
    private Double caudalAlerta;
    private Double caudalDesbordamiento;
    private String estadoActual; // NORMAL, VIGILANCIA, ALERTA, CRÍTICO
}


/**
 * ============================================================================
 * DTO: Estadísticas de Alerta
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EstadisticasAlertaDTO {
    
    private Long idAlerta;
    private Integer usuariosNotificados;
    private Integer confirmacionesLectura;
    private Double tasaConfirmacion;
    private Long horasRestantes;
    private Boolean activa;
}


/**
 * ============================================================================
 * DTO: Notificación
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificacionDTO {
    
    private Long idNotificacion;
    private Long idAlerta;
    private String titulo;
    private String mensaje;
    private NivelRiesgo nivelRiesgo;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaEnvio;
    
    private Boolean leida;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaLectura;
    
    private String icono;
    private String codigoColor;
}


/**
 * ============================================================================
 * DTO: Actualización de Ubicación
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActualizacionUbicacionDTO {
    
    @NotNull(message = "La latitud es obligatoria")
    @DecimalMin("37.0") @DecimalMax("38.7")
    private Double latitud;
    
    @NotNull(message = "La longitud es obligatoria")
    @DecimalMin("-5.6") @DecimalMax("-4.0")
    private Double longitud;
    
    private String municipio;
    private Boolean compartirUbicacion;
}


/**
 * ============================================================================
 * DTO: Configuración de Usuario
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfiguracionUsuarioDTO {
    
    private Boolean notificacionesActivas;
    private Boolean ubicacionCompartida;
    private Boolean notificacionesNocturnas;
    private Integer radioNotificacionKm;
    private List<String> municipiosInteres;
}


/**
 * ============================================================================
 * DTO: Resumen de Dashboard
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardDTO {
    
    private Integer alertasActivas;
    private Integer alertasCriticas;
    private Integer zonasEnRiesgo;
    private NivelRiesgo nivelRiesgoMaximo;
    
    private List<AlertaDTO> alertasRecientes;
    private List<ZonaRiesgoDTO> zonasAfectadas;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime ultimaActualizacion;
}


/**
 * ============================================================================
 * DTO: Error
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorDTO {
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;
    
    private Integer codigo;
    private String error;
    private String mensaje;
    private String path;
    private List<String> detalles;
}


/**
 * ============================================================================
 * DTO: Validación de Predicción
 * ============================================================================
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ValidacionPrediccionDTO {
    
    @NotNull(message = "El ID de predicción es obligatorio")
    private Long idPrediccion;
    
    @NotNull(message = "El nivel real observado es obligatorio")
    private NivelRiesgo nivelRealObservado;
    
    private String observaciones;
    private String validadoPor;
}
