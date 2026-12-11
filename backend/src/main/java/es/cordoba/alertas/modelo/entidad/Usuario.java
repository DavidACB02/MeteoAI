package es.cordoba.alertas.modelo.entidad;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad que representa un usuario del sistema de alertas.
 * 
 * Un usuario puede recibir notificaciones de alertas basadas en su ubicación
 * y preferencias configuradas.
 */
@Entity
@Table(name = "usuarios", indexes = {
    @Index(name = "idx_email", columnList = "email"),
    @Index(name = "idx_ubicacion", columnList = "latitud, longitud"),
    @Index(name = "idx_municipio", columnList = "municipio")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Long idUsuario;
    
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede exceder 100 caracteres")
    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;
    
    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150, message = "Los apellidos no pueden exceder 150 caracteres")
    @Column(name = "apellidos", nullable = false, length = 150)
    private String apellidos;
    
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe ser válido")
    @Size(max = 150, message = "El email no puede exceder 150 caracteres")
    @Column(name = "email", nullable = false, unique = true, length = 150)
    private String email;
    
    @Pattern(regexp = "^(\\+34)?[6789]\\d{8}$", message = "El teléfono debe ser un número español válido")
    @Column(name = "telefono", length = 15)
    private String telefono;
    
    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 60, max = 255, message = "Hash de contraseña inválido")
    @Column(name = "contrasena_hash", nullable = false, length = 255)
    private String contrasenaHash;
    
    @DecimalMin(value = "37.0", message = "Latitud fuera del rango de Córdoba")
    @DecimalMax(value = "38.7", message = "Latitud fuera del rango de Córdoba")
    @Column(name = "latitud", precision = 10, scale = 8)
    private BigDecimal latitud;
    
    @DecimalMin(value = "-5.6", message = "Longitud fuera del rango de Córdoba")
    @DecimalMax(value = "-4.0", message = "Longitud fuera del rango de Córdoba")
    @Column(name = "longitud", precision = 11, scale = 8)
    private BigDecimal longitud;
    
    @Size(max = 100, message = "El municipio no puede exceder 100 caracteres")
    @Column(name = "municipio", length = 100)
    private String municipio;
    
    @Size(max = 255, message = "El token FCM no puede exceder 255 caracteres")
    @Column(name = "token_fcm", length = 255)
    private String tokenFcm;
    
    @Column(name = "notificaciones_activas", nullable = false)
    private Boolean notificacionesActivas = true;
    
    @Column(name = "ubicacion_compartida", nullable = false)
    private Boolean ubicacionCompartida = false;
    
    @CreationTimestamp
    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;
    
    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;
    
    @Column(name = "activo", nullable = false)
    private Boolean activo = true;
    
    /**
     * Obtiene el nombre completo del usuario.
     * 
     * @return Nombre y apellidos concatenados
     */
    @Transient
    public String getNombreCompleto() {
        return nombre + " " + apellidos;
    }
    
    /**
     * Verifica si el usuario tiene una ubicación válida configurada.
     * 
     * @return true si latitud y longitud están definidas
     */
    @Transient
    public boolean tieneUbicacionValida() {
        return latitud != null && longitud != null;
    }
    
    /**
     * Verifica si el usuario puede recibir notificaciones.
     * 
     * @return true si está activo, tiene notificaciones activas y token FCM
     */
    @Transient
    public boolean puedeRecibirNotificaciones() {
        return activo && notificacionesActivas && tokenFcm != null && !tokenFcm.isBlank();
    }
    
    @Override
    public String toString() {
        return "Usuario{" +
                "idUsuario=" + idUsuario +
                ", nombre='" + nombre + '\'' +
                ", apellidos='" + apellidos + '\'' +
                ", email='" + email + '\'' +
                ", municipio='" + municipio + '\'' +
                ", activo=" + activo +
                '}';
    }
}
