package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import es.cordoba.alertas.modelo.enumeracion.TipoAlerta;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa una alerta de inundación emitida a los usuarios.
 * 
 * Las alertas se generan basándose en las predicciones del modelo de IA
 * y se envían a los usuarios ubicados en las zonas afectadas.
 */
@Entity
@Table(name = "alertas", indexes = {
    @Index(name = "idx_zona", columnList = "id_zona"),
    @Index(name = "idx_fecha_emision", columnList = "fecha_emision"),
    @Index(name = "idx_activa", columnList = "activa"),
    @Index(name = "idx_nivel", columnList = "nivel_riesgo")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alerta {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_alerta")
    private Long idAlerta;
    
    @NotNull(message = "La zona es obligatoria")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_zona", nullable = false, foreignKey = @ForeignKey(name = "fk_alerta_zona"))
    private ZonaRiesgo zona;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_prediccion", foreignKey = @ForeignKey(name = "fk_alerta_prediccion"))
    private Prediccion prediccion;
    
    @NotNull(message = "El tipo de alerta es obligatorio")
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_alerta", nullable = false, length = 20)
    private TipoAlerta tipoAlerta;
    
    @NotNull(message = "El nivel de riesgo es obligatorio")
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_riesgo", nullable = false, length = 20)
    private NivelRiesgo nivelRiesgo;
    
    @NotBlank(message = "El título es obligatorio")
    @Size(max = 200, message = "El título no puede exceder 200 caracteres")
    @Column(name = "titulo", nullable = false, length = 200)
    private String titulo;
    
    @NotBlank(message = "El mensaje es obligatorio")
    @Lob
    @Column(name = "mensaje", nullable = false, columnDefinition = "TEXT")
    private String mensaje;
    
    @Lob
    @Column(name = "recomendaciones", columnDefinition = "TEXT")
    private String recomendaciones;
    
    @CreationTimestamp
    @Column(name = "fecha_emision", nullable = false, updatable = false)
    private LocalDateTime fechaEmision;
    
    @NotNull(message = "La fecha de inicio de validez es obligatoria")
    @Column(name = "fecha_inicio_validez", nullable = false)
    private LocalDateTime fechaInicioValidez;
    
    @NotNull(message = "La fecha de fin de validez es obligatoria")
    @Column(name = "fecha_fin_validez", nullable = false)
    private LocalDateTime fechaFinValidez;
    
    @Column(name = "activa", nullable = false)
    private Boolean activa = true;
    
    @Min(value = 0, message = "Los usuarios notificados no pueden ser negativos")
    @Column(name = "usuarios_notificados", nullable = false)
    private Integer usuariosNotificados = 0;
    
    @Min(value = 0, message = "Las confirmaciones no pueden ser negativas")
    @Column(name = "confirmaciones_lectura", nullable = false)
    private Integer confirmacionesLectura = 0;
    
    /**
     * Verifica si la alerta está vigente en este momento.
     * 
     * @return true si está activa y dentro del período de validez
     */
    @Transient
    public boolean estaVigente() {
        LocalDateTime ahora = LocalDateTime.now();
        return activa && 
               !ahora.isBefore(fechaInicioValidez) && 
               !ahora.isAfter(fechaFinValidez);
    }
    
    /**
     * Verifica si la alerta ha expirado.
     * 
     * @return true si la fecha de fin de validez ha pasado
     */
    @Transient
    public boolean haExpirado() {
        return LocalDateTime.now().isAfter(fechaFinValidez);
    }
    
    /**
     * Calcula el porcentaje de usuarios que han confirmado lectura.
     * 
     * @return Porcentaje entre 0 y 100
     */
    @Transient
    public double calcularTasaConfirmacion() {
        if (usuariosNotificados == 0) {
            return 0.0;
        }
        return (confirmacionesLectura * 100.0) / usuariosNotificados;
    }
    
    /**
     * Verifica si es una alerta crítica (nivel rojo).
     * 
     * @return true si el nivel de riesgo es rojo
     */
    @Transient
    public boolean esAlertaCritica() {
        return nivelRiesgo == NivelRiesgo.ROJO;
    }
    
    /**
     * Verifica si es una alerta preventiva (nivel amarillo).
     * 
     * @return true si el nivel de riesgo es amarillo
     */
    @Transient
    public boolean esAlertaPreventiva() {
        return nivelRiesgo == NivelRiesgo.AMARILLO || tipoAlerta == TipoAlerta.PREVENTIVA;
    }
    
    /**
     * Calcula las horas restantes de validez.
     * 
     * @return Horas restantes o 0 si ha expirado
     */
    @Transient
    public long calcularHorasRestantes() {
        if (haExpirado()) {
            return 0;
        }
        return java.time.Duration.between(LocalDateTime.now(), fechaFinValidez).toHours();
    }
    
    /**
     * Incrementa el contador de usuarios notificados.
     */
    public void incrementarUsuariosNotificados() {
        this.usuariosNotificados++;
    }
    
    /**
     * Incrementa el contador de confirmaciones de lectura.
     */
    public void incrementarConfirmacionesLectura() {
        this.confirmacionesLectura++;
    }
    
    /**
     * Desactiva la alerta.
     */
    public void desactivar() {
        this.activa = false;
    }
    
    /**
     * Obtiene un código de color según el nivel de riesgo para visualización.
     * 
     * @return Código hexadecimal del color
     */
    @Transient
    public String obtenerCodigoColor() {
        return switch (nivelRiesgo) {
            case VERDE -> "#4CAF50";
            case AMARILLO -> "#FFC107";
            case NARANJA -> "#FF9800";
            case ROJO -> "#F44336";
        };
    }
    
    /**
     * Genera un resumen breve de la alerta.
     * 
     * @return Texto descriptivo de la alerta
     */
    @Transient
    public String generarResumen() {
        return String.format("Alerta %s - Zona: %s - Nivel: %s - Válida hasta: %s",
                tipoAlerta.name(),
                zona != null ? zona.getNombreZona() : "N/A",
                nivelRiesgo.name(),
                fechaFinValidez);
    }
    
    @PrePersist
    protected void alCrear() {
        if (fechaInicioValidez == null) {
            fechaInicioValidez = LocalDateTime.now();
        }
    }
    
    @Override
    public String toString() {
        return "Alerta{" +
                "idAlerta=" + idAlerta +
                ", zona=" + (zona != null ? zona.getNombreZona() : "null") +
                ", tipoAlerta=" + tipoAlerta +
                ", nivelRiesgo=" + nivelRiesgo +
                ", titulo='" + titulo + '\'' +
                ", activa=" + activa +
                ", fechaEmision=" + fechaEmision +
                '}';
    }
}
