package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad que representa una predicción de riesgo de inundación
 * generada por el modelo de inteligencia artificial.
 * 
 * Cada predicción se asocia a una zona específica y contiene el nivel
 * de riesgo, probabilidades y factores que influyeron en la predicción.
 */
@Entity
@Table(name = "predicciones", indexes = {
    @Index(name = "idx_zona_fecha", columnList = "id_zona, fecha_prediccion"),
    @Index(name = "idx_nivel", columnList = "nivel_riesgo"),
    @Index(name = "idx_fecha", columnList = "fecha_prediccion")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prediccion {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_prediccion")
    private Long idPrediccion;
    
    @NotNull(message = "La zona es obligatoria")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_zona", nullable = false, foreignKey = @ForeignKey(name = "fk_prediccion_zona"))
    private ZonaRiesgo zona;
    
    @NotNull(message = "La fecha de predicción es obligatoria")
    @Column(name = "fecha_prediccion", nullable = false)
    private LocalDateTime fechaPrediccion;
    
    @NotNull(message = "El horizonte de predicción es obligatorio")
    @Min(value = 1, message = "El horizonte debe ser al menos 1 hora")
    @Max(value = 168, message = "El horizonte no puede superar 168 horas (7 días)")
    @Column(name = "horizonte_horas", nullable = false)
    private Integer horizonteHoras;
    
    @NotNull(message = "El nivel de riesgo es obligatorio")
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_riesgo", nullable = false, length = 20)
    private NivelRiesgo nivelRiesgo;
    
    @NotNull(message = "La probabilidad es obligatoria")
    @DecimalMin(value = "0.0", message = "La probabilidad debe ser entre 0 y 1")
    @DecimalMax(value = "1.0", message = "La probabilidad debe ser entre 0 y 1")
    @Column(name = "probabilidad", nullable = false, precision = 5, scale = 2)
    private BigDecimal probabilidad;
    
    @DecimalMin(value = "0", message = "La precipitación no puede ser negativa")
    @Column(name = "precipitacion_prevista", precision = 7, scale = 2)
    private BigDecimal precipitacionPrevista;
    
    @DecimalMin(value = "0", message = "El caudal no puede ser negativo")
    @Column(name = "caudal_estimado", precision = 10, scale = 2)
    private BigDecimal caudalEstimado;
    
    @Lob
    @Column(name = "factores_principales", columnDefinition = "TEXT")
    private String factoresPrincipales;
    
    @DecimalMin(value = "0.0", message = "La confianza debe ser entre 0 y 1")
    @DecimalMax(value = "1.0", message = "La confianza debe ser entre 0 y 1")
    @Column(name = "confianza_modelo", precision = 5, scale = 2)
    private BigDecimal confianzaModelo;
    
    @Size(max = 20, message = "La versión del modelo no puede exceder 20 caracteres")
    @Column(name = "version_modelo", length = 20)
    private String versionModelo;
    
    @CreationTimestamp
    @Column(name = "fecha_calculo", nullable = false, updatable = false)
    private LocalDateTime fechaCalculo;
    
    @Column(name = "validada", nullable = false)
    private Boolean validada = false;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "resultado_real", length = 20)
    private NivelRiesgo resultadoReal;
    
    /**
     * Calcula la fecha y hora objetivo de la predicción.
     * 
     * @return Fecha de predicción más el horizonte temporal
     */
    @Transient
    public LocalDateTime calcularFechaObjetivo() {
        return fechaPrediccion.plusHours(horizonteHoras);
    }
    
    /**
     * Verifica si la predicción ya ha expirado.
     * 
     * @return true si la fecha objetivo es anterior a ahora
     */
    @Transient
    public boolean haExpirado() {
        return calcularFechaObjetivo().isBefore(LocalDateTime.now());
    }
    
    /**
     * Verifica si la predicción es de alta confianza.
     * 
     * @return true si la confianza es >= 0.75
     */
    @Transient
    public boolean esAltaConfianza() {
        return confianzaModelo != null && 
               confianzaModelo.compareTo(BigDecimal.valueOf(0.75)) >= 0;
    }
    
    /**
     * Verifica si la predicción requiere alerta.
     * 
     * @return true si el nivel de riesgo es amarillo, naranja o rojo
     */
    @Transient
    public boolean requiereAlerta() {
        return nivelRiesgo != NivelRiesgo.VERDE;
    }
    
    /**
     * Calcula la precisión de la predicción si ha sido validada.
     * 
     * @return true si la predicción coincide con el resultado real
     */
    @Transient
    public boolean esPrediccionAcertada() {
        return validada && resultadoReal != null && nivelRiesgo == resultadoReal;
    }
    
    /**
     * Obtiene el nivel de urgencia basado en el riesgo y el horizonte.
     * 
     * @return Valor de 0 (sin urgencia) a 10 (urgencia máxima)
     */
    @Transient
    public int calcularNivelUrgencia() {
        int factorRiesgo = switch (nivelRiesgo) {
            case VERDE -> 0;
            case AMARILLO -> 3;
            case NARANJA -> 7;
            case ROJO -> 10;
        };
        
        // Reducir urgencia según el horizonte temporal
        int factorTiempo = 10;
        if (horizonteHoras > 48) {
            factorTiempo = 3;
        } else if (horizonteHoras > 24) {
            factorTiempo = 6;
        } else if (horizonteHoras > 12) {
            factorTiempo = 8;
        }
        
        return Math.min(10, (factorRiesgo * factorTiempo) / 10);
    }
    
    @Override
    public String toString() {
        return "Prediccion{" +
                "idPrediccion=" + idPrediccion +
                ", zona=" + (zona != null ? zona.getNombreZona() : "null") +
                ", nivelRiesgo=" + nivelRiesgo +
                ", probabilidad=" + probabilidad +
                ", horizonteHoras=" + horizonteHoras +
                ", fechaCalculo=" + fechaCalculo +
                '}';
    }
}
