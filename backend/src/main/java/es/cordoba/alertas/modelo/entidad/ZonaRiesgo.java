package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.NivelRiesgoBase;
import es.cordoba.alertas.modelo.enumeracion.TipoZona;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad que representa una zona geográfica de riesgo de inundación
 * en la provincia de Córdoba.
 * 
 * Cada zona tiene asociada geometría GeoJSON, características topográficas
 * y un nivel de riesgo base histórico.
 */
@Entity
@Table(name = "zonas_riesgo", indexes = {
    @Index(name = "idx_municipio", columnList = "municipio"),
    @Index(name = "idx_ubicacion", columnList = "latitud_centro, longitud_centro"),
    @Index(name = "idx_tipo", columnList = "tipo_zona")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZonaRiesgo {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_zona")
    private Integer idZona;
    
    @NotBlank(message = "El nombre de la zona es obligatorio")
    @Size(max = 150, message = "El nombre no puede exceder 150 caracteres")
    @Column(name = "nombre_zona", nullable = false, length = 150)
    private String nombreZona;
    
    @NotBlank(message = "El municipio es obligatorio")
    @Size(max = 100, message = "El municipio no puede exceder 100 caracteres")
    @Column(name = "municipio", nullable = false, length = 100)
    private String municipio;
    
    @NotNull(message = "El tipo de zona es obligatorio")
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_zona", nullable = false, length = 20)
    private TipoZona tipoZona;
    
    @NotBlank(message = "La geometría GeoJSON es obligatoria")
    @Lob
    @Column(name = "geometria_geojson", nullable = false, columnDefinition = "TEXT")
    private String geometriaGeojson;
    
    @NotNull(message = "La latitud del centro es obligatoria")
    @DecimalMin(value = "37.0", message = "Latitud fuera del rango de Córdoba")
    @DecimalMax(value = "38.7", message = "Latitud fuera del rango de Córdoba")
    @Column(name = "latitud_centro", nullable = false, precision = 10, scale = 8)
    private BigDecimal latitudCentro;
    
    @NotNull(message = "La longitud del centro es obligatoria")
    @DecimalMin(value = "-5.6", message = "Longitud fuera del rango de Córdoba")
    @DecimalMax(value = "-4.0", message = "Longitud fuera del rango de Córdoba")
    @Column(name = "longitud_centro", nullable = false, precision = 11, scale = 8)
    private BigDecimal longitudCentro;
    
    @DecimalMin(value = "0", message = "La altitud no puede ser negativa")
    @Column(name = "altitud_media", precision = 7, scale = 2)
    private BigDecimal altitudMedia;
    
    @DecimalMin(value = "0", message = "La pendiente no puede ser negativa")
    @DecimalMax(value = "90", message = "La pendiente no puede superar 90 grados")
    @Column(name = "pendiente_media", precision = 5, scale = 2)
    private BigDecimal pendienteMedia;
    
    @DecimalMin(value = "0", message = "La superficie no puede ser negativa")
    @Column(name = "superficie_km2", precision = 8, scale = 3)
    private BigDecimal superficieKm2;
    
    @Min(value = 0, message = "La población no puede ser negativa")
    @Column(name = "poblacion_estimada")
    private Integer poblacionEstimada;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_riesgo_base", length = 20)
    private NivelRiesgoBase nivelRiesgoBase = NivelRiesgoBase.MEDIO;
    
    @Size(max = 100, message = "La cuenca hidrográfica no puede exceder 100 caracteres")
    @Column(name = "cuenca_hidrografica", length = 100)
    private String cuencaHidrografica = "Guadalquivir";
    
    @CreationTimestamp
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
    
    @Column(name = "activa", nullable = false)
    private Boolean activa = true;
    
    /**
     * Calcula la densidad de población de la zona.
     * 
     * @return Población por km² o 0 si no hay datos
     */
    @Transient
    public double calcularDensidadPoblacion() {
        if (poblacionEstimada == null || superficieKm2 == null || 
            superficieKm2.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0;
        }
        return poblacionEstimada / superficieKm2.doubleValue();
    }
    
    /**
     * Verifica si la zona es de alto riesgo.
     * 
     * @return true si el nivel de riesgo base es alto o muy alto
     */
    @Transient
    public boolean esZonaAltoRiesgo() {
        return nivelRiesgoBase == NivelRiesgoBase.ALTO || 
               nivelRiesgoBase == NivelRiesgoBase.MUY_ALTO;
    }
    
    /**
     * Verifica si la zona es urbana.
     * 
     * @return true si el tipo de zona es urbana
     */
    @Transient
    public boolean esZonaUrbana() {
        return tipoZona == TipoZona.URBANA;
    }
    
    /**
     * Obtiene un factor de vulnerabilidad basado en características de la zona.
     * 
     * @return Valor entre 0 y 1 indicando vulnerabilidad
     */
    @Transient
    public double calcularFactorVulnerabilidad() {
        double factor = 0.0;
        
        // Factor por tipo de zona
        switch (tipoZona) {
            case URBANA -> factor += 0.3;
            case RIBERA -> factor += 0.4;
            case EMBALSE -> factor += 0.2;
            case RURAL -> factor += 0.1;
        }
        
        // Factor por altitud (menor altitud = mayor vulnerabilidad)
        if (altitudMedia != null) {
            if (altitudMedia.compareTo(BigDecimal.valueOf(100)) < 0) {
                factor += 0.3;
            } else if (altitudMedia.compareTo(BigDecimal.valueOf(150)) < 0) {
                factor += 0.2;
            } else {
                factor += 0.1;
            }
        }
        
        // Factor por pendiente (menor pendiente = mayor vulnerabilidad)
        if (pendienteMedia != null) {
            if (pendienteMedia.compareTo(BigDecimal.valueOf(5)) < 0) {
                factor += 0.3;
            } else if (pendienteMedia.compareTo(BigDecimal.valueOf(10)) < 0) {
                factor += 0.2;
            } else {
                factor += 0.1;
            }
        }
        
        // Factor por población
        double densidad = calcularDensidadPoblacion();
        if (densidad > 1000) {
            factor += 0.1;
        }
        
        return Math.min(factor, 1.0);
    }
    
    @Override
    public String toString() {
        return "ZonaRiesgo{" +
                "idZona=" + idZona +
                ", nombreZona='" + nombreZona + '\'' +
                ", municipio='" + municipio + '\'' +
                ", tipoZona=" + tipoZona +
                ", nivelRiesgoBase=" + nivelRiesgoBase +
                ", activa=" + activa +
                '}';
    }
}
