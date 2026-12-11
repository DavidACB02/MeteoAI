package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.TipoEstacion;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad para estaciones meteorológicas de AEMET.
 */
@Entity
@Table(name = "estaciones_meteorologicas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EstacionMeteorologica {
    
    @Id
    @Column(name = "id_estacion", length = 10)
    private String idEstacion;
    
    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;
    
    @Column(name = "municipio", nullable = false, length = 100)
    private String municipio;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_estacion", nullable = false)
    private TipoEstacion tipoEstacion;
    
    @Column(name = "latitud", nullable = false, precision = 10, scale = 6)
    private BigDecimal latitud;
    
    @Column(name = "longitud", nullable = false, precision = 10, scale = 6)
    private BigDecimal longitud;
    
    @Column(name = "altitud", precision = 6, scale = 2)
    private BigDecimal altitud;
    
    @Column(name = "provincia", length = 50)
    private String provincia;
    
    @Column(name = "fecha_alta")
    private LocalDateTime fechaAlta;
    
    @Column(name = "activa", nullable = false)
    @Builder.Default
    private Boolean activa = true;
    
    /**
     * Verifica si la estación está operativa.
     */
    public boolean estaOperativa() {
        return activa != null && activa;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.entidad;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad para datos meteorológicos registrados por estaciones AEMET.
 */
@Entity
@Table(name = "datos_meteorologicos", 
       indexes = {
           @Index(name = "idx_datos_meteo_fecha", columnList = "fecha_hora"),
           @Index(name = "idx_datos_meteo_estacion_fecha", 
                  columnList = "id_estacion, fecha_hora")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatosMeteorologicos {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_dato")
    private Long idDato;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estacion", nullable = false)
    private EstacionMeteorologica estacion;
    
    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;
    
    @Column(name = "temperatura", precision = 5, scale = 2)
    private BigDecimal temperatura;
    
    @Column(name = "humedad", precision = 5, scale = 2)
    private BigDecimal humedad;
    
    @Column(name = "precipitacion_mm", precision = 6, scale = 2)
    private BigDecimal precipitacionMm;
    
    @Column(name = "precipitacion_acumulada_24h", precision = 8, scale = 2)
    private BigDecimal precipitacionAcumulada24h;
    
    @Column(name = "intensidad_lluvia", precision = 6, scale = 2)
    private BigDecimal intensidadLluvia;
    
    @Column(name = "presion_atmosferica", precision = 7, scale = 2)
    private BigDecimal presionAtmosferica;
    
    @Column(name = "velocidad_viento", precision = 5, scale = 2)
    private BigDecimal velocidadViento;
    
    @Column(name = "direccion_viento")
    private Integer direccionViento;
    
    @Column(name = "visibilidad_km", precision = 5, scale = 2)
    private BigDecimal visibilidadKm;
    
    /**
     * Verifica si hay precipitación significativa.
     */
    public boolean hayPrecipitacionSignificativa() {
        return precipitacionMm != null && 
               precipitacionMm.compareTo(BigDecimal.valueOf(5.0)) >= 0;
    }
    
    /**
     * Verifica si la intensidad de lluvia es alta.
     */
    public boolean lluviaIntensa() {
        return intensidadLluvia != null && 
               intensidadLluvia.compareTo(BigDecimal.valueOf(10.0)) >= 0;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.TipoEstacionAforo;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad para estaciones de aforo del SAIH.
 */
@Entity
@Table(name = "estaciones_aforo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EstacionAforo {
    
    @Id
    @Column(name = "id_aforo", length = 10)
    private String idAforo;
    
    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;
    
    @Column(name = "municipio", nullable = false, length = 100)
    private String municipio;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false)
    private TipoEstacionAforo tipo;
    
    @Column(name = "rio", length = 100)
    private String rio;
    
    @Column(name = "cuenca", nullable = false, length = 100)
    private String cuenca;
    
    @Column(name = "latitud", nullable = false, precision = 10, scale = 6)
    private BigDecimal latitud;
    
    @Column(name = "longitud", nullable = false, precision = 10, scale = 6)
    private BigDecimal longitud;
    
    @Column(name = "caudal_alerta", precision = 8, scale = 2)
    private BigDecimal caudalAlerta;
    
    @Column(name = "caudal_desbordamiento", precision = 8, scale = 2)
    private BigDecimal caudalDesbordamiento;
    
    @Column(name = "capacidad_embalse_hm3", precision = 10, scale = 3)
    private BigDecimal capacidadEmbalseHm3;
    
    @Column(name = "fecha_alta")
    private LocalDateTime fechaAlta;
    
    @Column(name = "activa", nullable = false)
    @Builder.Default
    private Boolean activa = true;
    
    /**
     * Verifica si es una estación de río.
     */
    public boolean esRio() {
        return tipo == TipoEstacionAforo.RIO;
    }
    
    /**
     * Verifica si es una estación de embalse.
     */
    public boolean esEmbalse() {
        return tipo == TipoEstacionAforo.EMBALSE;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.TendenciaHidrologica;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entidad para datos hidrológicos registrados por estaciones SAIH.
 */
@Entity
@Table(name = "datos_hidrologicos",
       indexes = {
           @Index(name = "idx_datos_hidro_fecha", columnList = "fecha_hora"),
           @Index(name = "idx_datos_hidro_estacion_fecha", 
                  columnList = "id_aforo, fecha_hora")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatosHidrologicos {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_hidro")
    private Long idHidro;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_aforo", nullable = false)
    private EstacionAforo estacion;
    
    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;
    
    @Column(name = "caudal_m3s", precision = 10, scale = 3)
    private BigDecimal caudalM3s;
    
    @Column(name = "nivel_agua_m", precision = 6, scale = 3)
    private BigDecimal nivelAguaM;
    
    @Column(name = "volumen_embalse_hm3", precision = 10, scale = 3)
    private BigDecimal volumenEmbalseHm3;
    
    @Column(name = "porcentaje_llenado", precision = 5, scale = 2)
    private BigDecimal porcentajeLlenado;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "tendencia")
    private TendenciaHidrologica tendencia;
    
    /**
     * Verifica si el caudal está en nivel de alerta.
     */
    public boolean estaEnAlerta() {
        if (caudalM3s == null || estacion == null || estacion.getCaudalAlerta() == null) {
            return false;
        }
        return caudalM3s.compareTo(estacion.getCaudalAlerta()) >= 0;
    }
    
    /**
     * Verifica si el caudal está en nivel de desbordamiento.
     */
    public boolean estaEnDesbordamiento() {
        if (caudalM3s == null || estacion == null || 
            estacion.getCaudalDesbordamiento() == null) {
            return false;
        }
        return caudalM3s.compareTo(estacion.getCaudalDesbordamiento()) >= 0;
    }
    
    /**
     * Verifica si el embalse está muy lleno (>90%).
     */
    public boolean embalseEnNivelCritico() {
        return porcentajeLlenado != null && 
               porcentajeLlenado.compareTo(BigDecimal.valueOf(90.0)) >= 0;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.GravedadEvento;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Entidad para eventos históricos de inundaciones.
 */
@Entity
@Table(name = "eventos_historicos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventoHistorico {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_evento")
    private Integer idEvento;
    
    @Column(name = "fecha_evento", nullable = false)
    private LocalDate fechaEvento;
    
    @Column(name = "municipio", nullable = false, length = 100)
    private String municipio;
    
    @Column(name = "zona_afectada", length = 200)
    private String zonaAfectada;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "gravedad", nullable = false)
    private GravedadEvento gravedad;
    
    @Column(name = "precipitacion_mm", precision = 6, scale = 2)
    private BigDecimal precipitacionMm;
    
    @Column(name = "caudal_pico_m3s", precision = 10, scale = 3)
    private BigDecimal caudalPicoM3s;
    
    @Column(name = "danos_estimados_euros", precision = 12, scale = 2)
    private BigDecimal danosEstimadosEuros;
    
    @Column(name = "personas_afectadas")
    private Integer personasAfectadas;
    
    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;
    
    @Column(name = "fuente_datos", length = 200)
    private String fuenteDatos;
    
    /**
     * Verifica si fue un evento grave o muy grave.
     */
    public boolean fueEventoGrave() {
        return gravedad == GravedadEvento.GRAVE || 
               gravedad == GravedadEvento.MUY_GRAVE;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.entidad;

import es.cordoba.alertas.modelo.enumeracion.EstadoEnvio;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entidad para registro de notificaciones enviadas.
 */
@Entity
@Table(name = "notificaciones_enviadas",
       indexes = {
           @Index(name = "idx_notif_usuario", columnList = "id_usuario"),
           @Index(name = "idx_notif_fecha", columnList = "fecha_envio")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificacionEnviada {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_notificacion")
    private Long idNotificacion;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_alerta", nullable = false)
    private Alerta alerta;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;
    
    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_envio", nullable = false)
    @Builder.Default
    private EstadoEnvio estadoEnvio = EstadoEnvio.PENDIENTE;
    
    @Column(name = "leida", nullable = false)
    @Builder.Default
    private Boolean leida = false;
    
    @Column(name = "fecha_lectura")
    private LocalDateTime fechaLectura;
    
    @Column(name = "intentos_envio")
    @Builder.Default
    private Integer intentosEnvio = 0;
    
    /**
     * Verifica si la notificación fue entregada exitosamente.
     */
    public boolean fueEntregada() {
        return estadoEnvio == EstadoEnvio.ENVIADA;
    }
    
    /**
     * Verifica si la notificación fue leída por el usuario.
     */
    public boolean fueLeida() {
        return leida != null && leida;
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion;

/**
 * Tipos de estación meteorológica.
 */
public enum TipoEstacion {
    AUTOMATICA,
    PRINCIPAL,
    SECUNDARIA,
    PLUVIOMETRICA
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion;

/**
 * Tipos de estación de aforo.
 */
public enum TipoEstacionAforo {
    RIO,
    EMBALSE
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion;

/**
 * Gravedad de un evento histórico de inundación.
 */
public enum GravedadEvento {
    LEVE,
    MODERADA,
    GRAVE,
    MUY_GRAVE
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion;

/**
 * Estado de envío de una notificación.
 */
public enum EstadoEnvio {
    PENDIENTE,
    ENVIADA,
    FALLIDA
}
