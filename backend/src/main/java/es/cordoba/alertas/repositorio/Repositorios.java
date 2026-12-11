package es.cordoba.alertas.repositorio;

import es.cordoba.alertas.modelo.entidad.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * REPOSITORIO: Alertas
 * ============================================================================
 */
@Repository
public interface RepositorioAlerta extends JpaRepository<Alerta, Long> {
    
    /**
     * Encuentra alertas activas que aún están vigentes.
     */
    List<Alerta> findByActivaTrueAndFechaFinValidezAfter(LocalDateTime fecha);
    
    /**
     * Encuentra alertas activas de una zona específica.
     */
    List<Alerta> findByZonaAndActivaTrueAndFechaFinValidezAfter(
            ZonaRiesgo zona, LocalDateTime fecha);
    
    /**
     * Encuentra alertas expiradas que aún están marcadas como activas.
     */
    List<Alerta> findByActivaTrueAndFechaFinValidezBefore(LocalDateTime fecha);
    
    /**
     * Encuentra alertas por nivel de riesgo.
     */
    List<Alerta> findByNivelRiesgoAndActivaTrue(
            es.cordoba.alertas.modelo.enumeracion.NivelRiesgo nivelRiesgo);
    
    /**
     * Cuenta alertas activas por zona.
     */
    long countByZonaAndActivaTrueAndFechaFinValidezAfter(
            ZonaRiesgo zona, LocalDateTime fecha);
    
    /**
     * Encuentra alertas recientes ordenadas por fecha de emisión.
     */
    List<Alerta> findTop10ByActivaTrueOrderByFechaEmisionDesc();
}


/**
 * ============================================================================
 * REPOSITORIO: Usuarios
 * ============================================================================
 */
@Repository
public interface RepositorioUsuario extends JpaRepository<Usuario, Long> {
    
    /**
     * Busca un usuario por email.
     */
    Optional<Usuario> findByEmail(String email);
    
    /**
     * Busca un usuario por email y que esté activo.
     */
    Optional<Usuario> findByEmailAndActivoTrue(String email);
    
    /**
     * Verifica si existe un usuario con el email dado.
     */
    boolean existsByEmail(String email);
    
    /**
     * Encuentra usuarios por municipio.
     */
    List<Usuario> findByMunicipioAndActivoTrue(String municipio);
    
    /**
     * Encuentra usuarios con notificaciones activas.
     */
    List<Usuario> findByNotificacionesActivasTrueAndActivoTrue();
    
    /**
     * Encuentra usuarios cercanos a una ubicación usando cálculo de distancia.
     */
    @Query("""
            SELECT u FROM Usuario u
            WHERE u.activo = true
            AND u.ubicacionCompartida = true
            AND u.latitud IS NOT NULL
            AND u.longitud IS NOT NULL
            AND (6371 * acos(cos(radians(:latitud)) * cos(radians(u.latitud)) * 
                cos(radians(u.longitud) - radians(:longitud)) + 
                sin(radians(:latitud)) * sin(radians(u.latitud)))) <= :radioKm
            """)
    List<Usuario> findUsuariosCercanosAZona(
            @Param("latitud") Double latitud,
            @Param("longitud") Double longitud,
            @Param("radioKm") Integer radioKm
    );
    
    /**
     * Encuentra usuarios que no han accedido en los últimos X días.
     */
    List<Usuario> findByUltimoAccesoBefore(LocalDateTime fecha);
}


/**
 * ============================================================================
 * REPOSITORIO: Zonas de Riesgo
 * ============================================================================
 */
@Repository
public interface RepositorioZonaRiesgo extends JpaRepository<ZonaRiesgo, Integer> {
    
    /**
     * Encuentra zonas activas.
     */
    List<ZonaRiesgo> findByActivaTrue();
    
    /**
     * Encuentra zonas por municipio.
     */
    List<ZonaRiesgo> findByMunicipioAndActivaTrue(String municipio);
    
    /**
     * Encuentra zonas por tipo.
     */
    List<ZonaRiesgo> findByTipoZonaAndActivaTrue(
            es.cordoba.alertas.modelo.enumeracion.TipoZona tipoZona);
    
    /**
     * Encuentra zonas con nivel de riesgo base alto o muy alto.
     */
    @Query("""
            SELECT z FROM ZonaRiesgo z
            WHERE z.activa = true
            AND (z.nivelRiesgoBase = 'ALTO' OR z.nivelRiesgoBase = 'MUY_ALTO')
            """)
    List<ZonaRiesgo> findZonasAltoRiesgo();
    
    /**
     * Encuentra zonas dentro de un área geográfica.
     */
    @Query("""
            SELECT z FROM ZonaRiesgo z
            WHERE z.activa = true
            AND z.latitudCentro BETWEEN :latMin AND :latMax
            AND z.longitudCentro BETWEEN :lonMin AND :lonMax
            """)
    List<ZonaRiesgo> findZonasEnArea(
            @Param("latMin") Double latMin,
            @Param("latMax") Double latMax,
            @Param("lonMin") Double lonMin,
            @Param("lonMax") Double lonMax
    );
}


/**
 * ============================================================================
 * REPOSITORIO: Predicciones
 * ============================================================================
 */
@Repository
public interface RepositorioPrediccion extends JpaRepository<Prediccion, Long> {
    
    /**
     * Encuentra la última predicción de una zona.
     */
    Optional<Prediccion> findFirstByZonaOrderByFechaPrediccionDesc(ZonaRiesgo zona);
    
    /**
     * Encuentra predicciones recientes de una zona.
     */
    List<Prediccion> findByZonaAndFechaPrediccionAfterOrderByFechaPrediccionDesc(
            ZonaRiesgo zona, LocalDateTime desde);
    
    /**
     * Encuentra predicciones por nivel de riesgo.
     */
    List<Prediccion> findByNivelRiesgoAndFechaPrediccionAfter(
            es.cordoba.alertas.modelo.enumeracion.NivelRiesgo nivelRiesgo,
            LocalDateTime desde);
    
    /**
     * Encuentra predicciones validadas en un período.
     */
    List<Prediccion> findByValidadaTrueAndFechaPrediccionAfter(LocalDateTime desde);
    
    /**
     * Encuentra predicciones no expiradas.
     */
    @Query("""
            SELECT p FROM Prediccion p
            WHERE p.fechaPrediccion >= :ahora
            OR FUNCTION('TIMESTAMPADD', HOUR, p.horizonteHoras, p.fechaPrediccion) >= :ahora
            """)
    List<Prediccion> findPrediccionesVigentes(@Param("ahora") LocalDateTime ahora);
    
    /**
     * Encuentra predicciones con baja confianza para revisión.
     */
    @Query("""
            SELECT p FROM Prediccion p
            WHERE p.confianzaModelo < :umbral
            AND p.fechaPrediccion >= :desde
            ORDER BY p.fechaPrediccion DESC
            """)
    List<Prediccion> findPrediccionesBajaConfianza(
            @Param("umbral") Double umbral,
            @Param("desde") LocalDateTime desde
    );
}


/**
 * ============================================================================
 * REPOSITORIO: Estaciones Meteorológicas
 * ============================================================================
 */
@Repository
public interface RepositorioEstacionMeteorologica 
        extends JpaRepository<EstacionMeteorologica, String> {
    
    /**
     * Encuentra estaciones activas.
     */
    List<EstacionMeteorologica> findByActivaTrue();
    
    /**
     * Encuentra estaciones por municipio.
     */
    List<EstacionMeteorologica> findByMunicipioAndActivaTrue(String municipio);
    
    /**
     * Encuentra estaciones por tipo.
     */
    List<EstacionMeteorologica> findByTipoEstacionAndActivaTrue(
            es.cordoba.alertas.modelo.enumeracion.TipoEstacion tipoEstacion);
    
    /**
     * Encuentra estaciones cercanas a una ubicación.
     */
    @Query("""
            SELECT e FROM EstacionMeteorologica e
            WHERE e.activa = true
            AND (6371 * acos(cos(radians(:latitud)) * cos(radians(e.latitud)) * 
                cos(radians(e.longitud) - radians(:longitud)) + 
                sin(radians(:latitud)) * sin(radians(e.latitud)))) <= :radioKm
            ORDER BY (6371 * acos(cos(radians(:latitud)) * cos(radians(e.latitud)) * 
                cos(radians(e.longitud) - radians(:longitud)) + 
                sin(radians(:latitud)) * sin(radians(e.latitud))))
            """)
    List<EstacionMeteorologica> findEstacionesCercanas(
            @Param("latitud") Double latitud,
            @Param("longitud") Double longitud,
            @Param("radioKm") Integer radioKm
    );
}


/**
 * ============================================================================
 * REPOSITORIO: Datos Meteorológicos
 * ============================================================================
 */
@Repository
public interface RepositorioDatosMeteorologicos 
        extends JpaRepository<DatosMeteorologicos, Long> {
    
    /**
     * Encuentra datos recientes de una estación.
     */
    List<DatosMeteorologicos> findByEstacionAndFechaHoraAfterOrderByFechaHoraDesc(
            EstacionMeteorologica estacion, LocalDateTime desde);
    
    /**
     * Encuentra el último dato de una estación.
     */
    Optional<DatosMeteorologicos> findFirstByEstacionOrderByFechaHoraDesc(
            EstacionMeteorologica estacion);
    
    /**
     * Encuentra datos en un rango de fechas.
     */
    List<DatosMeteorologicos> findByEstacionAndFechaHoraBetweenOrderByFechaHora(
            EstacionMeteorologica estacion, LocalDateTime desde, LocalDateTime hasta);
    
    /**
     * Encuentra datos con precipitación significativa.
     */
    @Query("""
            SELECT d FROM DatosMeteorologicos d
            WHERE d.precipitacionMm > :umbral
            AND d.fechaHora >= :desde
            ORDER BY d.fechaHora DESC
            """)
    List<DatosMeteorologicos> findDatosConPrecipitacionSignificativa(
            @Param("umbral") Double umbral,
            @Param("desde") LocalDateTime desde
    );
    
    /**
     * Calcula la precipitación acumulada de una estación en un período.
     */
    @Query("""
            SELECT COALESCE(SUM(d.precipitacionMm), 0.0)
            FROM DatosMeteorologicos d
            WHERE d.estacion = :estacion
            AND d.fechaHora BETWEEN :desde AND :hasta
            """)
    Double calcularPrecipitacionAcumulada(
            @Param("estacion") EstacionMeteorologica estacion,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta
    );
}


/**
 * ============================================================================
 * REPOSITORIO: Estaciones de Aforo
 * ============================================================================
 */
@Repository
public interface RepositorioEstacionAforo 
        extends JpaRepository<EstacionAforo, String> {
    
    /**
     * Encuentra estaciones activas.
     */
    List<EstacionAforo> findByActivaTrue();
    
    /**
     * Encuentra estaciones por tipo (río o embalse).
     */
    List<EstacionAforo> findByTipoAndActivaTrue(
            es.cordoba.alertas.modelo.enumeracion.TipoEstacionAforo tipo);
    
    /**
     * Encuentra estaciones de un río específico.
     */
    List<EstacionAforo> findByRioAndActivaTrue(String rio);
    
    /**
     * Encuentra estaciones por municipio.
     */
    List<EstacionAforo> findByMunicipioAndActivaTrue(String municipio);
}


/**
 * ============================================================================
 * REPOSITORIO: Datos Hidrológicos
 * ============================================================================
 */
@Repository
public interface RepositorioDatosHidrologicos 
        extends JpaRepository<DatosHidrologicos, Long> {
    
    /**
     * Encuentra datos recientes de una estación de aforo.
     */
    List<DatosHidrologicos> findByEstacionAndFechaHoraAfterOrderByFechaHoraDesc(
            EstacionAforo estacion, LocalDateTime desde);
    
    /**
     * Encuentra el último dato de una estación.
     */
    Optional<DatosHidrologicos> findFirstByEstacionOrderByFechaHoraDesc(
            EstacionAforo estacion);
    
    /**
     * Encuentra datos en un rango de fechas.
     */
    List<DatosHidrologicos> findByEstacionAndFechaHoraBetweenOrderByFechaHora(
            EstacionAforo estacion, LocalDateTime desde, LocalDateTime hasta);
    
    /**
     * Encuentra datos con caudal por encima del umbral de alerta.
     */
    @Query("""
            SELECT d FROM DatosHidrologicos d
            JOIN d.estacion e
            WHERE d.caudalM3s >= e.caudalAlerta
            AND d.fechaHora >= :desde
            ORDER BY d.fechaHora DESC
            """)
    List<DatosHidrologicos> findDatosEnAlerta(@Param("desde") LocalDateTime desde);
}


/**
 * ============================================================================
 * REPOSITORIO: Eventos Históricos
 * ============================================================================
 */
@Repository
public interface RepositorioEventoHistorico 
        extends JpaRepository<EventoHistorico, Integer> {
    
    /**
     * Encuentra eventos por municipio.
     */
    List<EventoHistorico> findByMunicipioOrderByFechaEventoDesc(String municipio);
    
    /**
     * Encuentra eventos por gravedad.
     */
    List<EventoHistorico> findByGravedadOrderByFechaEventoDesc(
            es.cordoba.alertas.modelo.enumeracion.GravedadEvento gravedad);
    
    /**
     * Encuentra eventos en un rango de fechas.
     */
    List<EventoHistorico> findByFechaEventoBetweenOrderByFechaEventoDesc(
            java.time.LocalDate desde, java.time.LocalDate hasta);
    
    /**
     * Cuenta eventos por municipio.
     */
    long countByMunicipio(String municipio);
    
    /**
     * Encuentra eventos recientes (últimos N años).
     */
    @Query("""
            SELECT e FROM EventoHistorico e
            WHERE e.fechaEvento >= :desde
            ORDER BY e.fechaEvento DESC
            """)
    List<EventoHistorico> findEventosRecientes(@Param("desde") java.time.LocalDate desde);
}


/**
 * ============================================================================
 * REPOSITORIO: Notificaciones Enviadas
 * ============================================================================
 */
@Repository
public interface RepositorioNotificacionEnviada 
        extends JpaRepository<NotificacionEnviada, Long> {
    
    /**
     * Encuentra notificaciones de un usuario.
     */
    List<NotificacionEnviada> findByUsuarioOrderByFechaEnvioDesc(
            Usuario usuario, Pageable pageable);
    
    /**
     * Encuentra notificación específica de alerta y usuario.
     */
    Optional<NotificacionEnviada> findByAlertaAndUsuario(Alerta alerta, Usuario usuario);
    
    /**
     * Encuentra notificaciones por estado de envío.
     */
    List<NotificacionEnviada> findByEstadoEnvioAndFechaEnvioAfter(
            EstadoEnvio estadoEnvio, LocalDateTime desde);
    
    /**
     * Cuenta notificaciones no leídas de un usuario.
     */
    long countByUsuarioAndLeidaFalse(Usuario usuario);
    
    /**
     * Encuentra notificaciones fallidas para reintento.
     */
    @Query("""
            SELECT n FROM NotificacionEnviada n
            WHERE n.estadoEnvio = 'FALLIDA'
            AND n.fechaEnvio >= :desde
            ORDER BY n.fechaEnvio DESC
            """)
    List<NotificacionEnviada> findNotificacionesFallidas(
            @Param("desde") LocalDateTime desde
    );
}


/**
 * ============================================================================
 * REPOSITORIO: Configuración del Sistema
 * ============================================================================
 */
@Repository
public interface RepositorioConfiguracionSistema 
        extends JpaRepository<ConfiguracionSistema, Integer> {
    
    /**
     * Busca configuración por parámetro.
     */
    Optional<ConfiguracionSistema> findByParametro(String parametro);
    
    /**
     * Verifica si existe un parámetro.
     */
    boolean existsByParametro(String parametro);
}


/**
 * ============================================================================
 * REPOSITORIO: Logs del Sistema
 * ============================================================================
 */
@Repository
public interface RepositorioLogsSistema extends JpaRepository<LogsSistema, Long> {
    
    /**
     * Encuentra logs por nivel.
     */
    List<LogsSistema> findByNivelOrderByFechaHoraDesc(
            es.cordoba.alertas.modelo.enumeracion.NivelLog nivel);
    
    /**
     * Encuentra logs por componente.
     */
    List<LogsSistema> findByComponenteOrderByFechaHoraDesc(String componente);
    
    /**
     * Encuentra logs en un rango de fechas.
     */
    List<LogsSistema> findByFechaHoraBetweenOrderByFechaHoraDesc(
            LocalDateTime desde, LocalDateTime hasta);
    
    /**
     * Encuentra logs de error y críticos recientes.
     */
    @Query("""
            SELECT l FROM LogsSistema l
            WHERE (l.nivel = 'ERROR' OR l.nivel = 'CRITICAL')
            AND l.fechaHora >= :desde
            ORDER BY l.fechaHora DESC
            """)
    List<LogsSistema> findLogsErroresRecientes(@Param("desde") LocalDateTime desde);
    
    /**
     * Elimina logs antiguos (para mantenimiento).
     */
    void deleteByFechaHoraBefore(LocalDateTime fecha);
}
