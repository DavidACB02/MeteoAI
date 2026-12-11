package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.AlertaDTO;
import es.cordoba.alertas.dto.EstadisticasAlertaDTO;
import es.cordoba.alertas.excepcion.RecursoNoEncontradoExcepcion;
import es.cordoba.alertas.excepcion.ValidacionExcepcion;
import es.cordoba.alertas.mapper.MapperAlerta;
import es.cordoba.alertas.modelo.entidad.Alerta;
import es.cordoba.alertas.modelo.entidad.Prediccion;
import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.modelo.entidad.ZonaRiesgo;
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import es.cordoba.alertas.modelo.enumeracion.TipoAlerta;
import es.cordoba.alertas.repositorio.RepositorioAlerta;
import es.cordoba.alertas.repositorio.RepositorioNotificacionEnviada;
import es.cordoba.alertas.repositorio.RepositorioPrediccion;
import es.cordoba.alertas.repositorio.RepositorioUsuario;
import es.cordoba.alertas.repositorio.RepositorioZonaRiesgo;
import es.cordoba.alertas.util.UtilidadesGeograficas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servicio para la gestión de alertas de inundación.
 * 
 * Proporciona operaciones CRUD sobre alertas, generación automática desde predicciones,
 * y notificación a usuarios afectados.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioAlerta {
    
    private final RepositorioAlerta repositorioAlerta;
    private final RepositorioZonaRiesgo repositorioZonaRiesgo;
    private final RepositorioPrediccion repositorioPrediccion;
    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioNotificacionEnviada repositorioNotificacionEnviada;
    private final MapperAlerta mapperAlerta;
    private final ServicioNotificacionesFCM servicioNotificaciones;
    
    @Value("${alertas.radio-notificacion-km}")
    private Integer radioNotificacionKm;
    
    @Value("${alertas.horas-validez-alerta.preventiva}")
    private Integer horasValidezPreventiva;
    
    @Value("${alertas.horas-validez-alerta.activa}")
    private Integer horasValidezActiva;
    
    @Value("${alertas.horas-validez-alerta.critica}")
    private Integer horasValidezCritica;
    
    /**
     * Obtiene todas las alertas activas en la provincia de Córdoba.
     * 
     * @return Lista de alertas activas
     */
    @Transactional(readOnly = true)
    public List<AlertaDTO> obtenerAlertasActivas() {
        log.info("Obteniendo todas las alertas activas");
        
        LocalDateTime ahora = LocalDateTime.now();
        List<Alerta> alertas = repositorioAlerta.findByActivaTrueAndFechaFinValidezAfter(ahora);
        
        log.debug("Se encontraron {} alertas activas", alertas.size());
        
        return alertas.stream()
                .map(mapperAlerta::toDTO)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene las alertas activas para una zona específica.
     * 
     * @param idZona ID de la zona geográfica
     * @return Lista de alertas de la zona
     */
    @Transactional(readOnly = true)
    public List<AlertaDTO> obtenerAlertasPorZona(Integer idZona) {
        log.info("Obteniendo alertas para zona ID: {}", idZona);
        
        ZonaRiesgo zona = repositorioZonaRiesgo.findById(idZona)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Zona no encontrada: " + idZona));
        
        LocalDateTime ahora = LocalDateTime.now();
        List<Alerta> alertas = repositorioAlerta.findByZonaAndActivaTrueAndFechaFinValidezAfter(
                zona, ahora);
        
        log.debug("Se encontraron {} alertas para la zona {}", alertas.size(), zona.getNombreZona());
        
        return alertas.stream()
                .map(mapperAlerta::toDTO)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene las alertas activas cerca de una ubicación geográfica.
     * 
     * @param latitud Latitud del usuario
     * @param longitud Longitud del usuario
     * @param radioKm Radio de búsqueda en kilómetros
     * @return Lista de alertas cercanas
     */
    @Transactional(readOnly = true)
    public List<AlertaDTO> obtenerAlertasCercanas(Double latitud, Double longitud, Integer radioKm) {
        log.info("Obteniendo alertas cercanas a ({}, {}) en radio de {}km", 
                latitud, longitud, radioKm);
        
        // Validar ubicación dentro de Córdoba
        UtilidadesGeograficas.validarUbicacionCordoba(latitud, longitud);
        
        LocalDateTime ahora = LocalDateTime.now();
        List<Alerta> todasAlertas = repositorioAlerta.findByActivaTrueAndFechaFinValidezAfter(ahora);
        
        // Filtrar alertas por distancia
        List<Alerta> alertasCercanas = todasAlertas.stream()
                .filter(alerta -> {
                    double distancia = UtilidadesGeograficas.calcularDistanciaKm(
                            latitud, longitud,
                            alerta.getZona().getLatitudCentro().doubleValue(),
                            alerta.getZona().getLongitudCentro().doubleValue()
                    );
                    return distancia <= radioKm;
                })
                .collect(Collectors.toList());
        
        log.debug("Se encontraron {} alertas cercanas", alertasCercanas.size());
        
        return alertasCercanas.stream()
                .map(mapperAlerta::toDTO)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene una alerta específica por su ID.
     * 
     * @param idAlerta ID de la alerta
     * @return Detalle de la alerta
     */
    @Transactional(readOnly = true)
    public AlertaDTO obtenerAlertaPorId(Long idAlerta) {
        log.info("Obteniendo alerta ID: {}", idAlerta);
        
        Alerta alerta = repositorioAlerta.findById(idAlerta)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Alerta no encontrada: " + idAlerta));
        
        return mapperAlerta.toDTO(alerta);
    }
    
    /**
     * Obtiene el historial de alertas recibidas por un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param limite Número máximo de alertas a retornar
     * @return Historial de alertas
     */
    @Transactional(readOnly = true)
    public List<AlertaDTO> obtenerHistorialUsuario(Long idUsuario, Integer limite) {
        log.info("Obteniendo historial de alertas para usuario ID: {}, límite: {}", 
                idUsuario, limite);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Usuario no encontrado: " + idUsuario));
        
        // Obtener alertas a través de las notificaciones enviadas
        List<Alerta> alertas = repositorioNotificacionEnviada
                .findByUsuarioOrderByFechaEnvioDesc(usuario, PageRequest.of(0, limite))
                .stream()
                .map(notif -> notif.getAlerta())
                .distinct()
                .collect(Collectors.toList());
        
        log.debug("Se encontraron {} alertas en el historial", alertas.size());
        
        return alertas.stream()
                .map(mapperAlerta::toDTO)
                .collect(Collectors.toList());
    }
    
    /**
     * Crea y emite una nueva alerta de inundación.
     * 
     * @param alertaDTO Datos de la alerta a crear
     * @return Alerta creada
     */
    public AlertaDTO crearAlerta(AlertaDTO alertaDTO) {
        log.info("Creando nueva alerta: {}", alertaDTO);
        
        // Validar datos
        validarDatosAlerta(alertaDTO);
        
        // Buscar zona
        ZonaRiesgo zona = repositorioZonaRiesgo.findById(alertaDTO.getIdZona())
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Zona no encontrada: " + alertaDTO.getIdZona()));
        
        // Buscar predicción si existe
        Prediccion prediccion = null;
        if (alertaDTO.getIdPrediccion() != null) {
            prediccion = repositorioPrediccion.findById(alertaDTO.getIdPrediccion())
                    .orElse(null);
        }
        
        // Crear entidad
        Alerta alerta = Alerta.builder()
                .zona(zona)
                .prediccion(prediccion)
                .tipoAlerta(alertaDTO.getTipoAlerta())
                .nivelRiesgo(alertaDTO.getNivelRiesgo())
                .titulo(alertaDTO.getTitulo())
                .mensaje(alertaDTO.getMensaje())
                .recomendaciones(alertaDTO.getRecomendaciones())
                .fechaInicioValidez(alertaDTO.getFechaInicioValidez() != null ? 
                        alertaDTO.getFechaInicioValidez() : LocalDateTime.now())
                .fechaFinValidez(calcularFechaFinValidez(alertaDTO))
                .activa(true)
                .build();
        
        // Guardar alerta
        alerta = repositorioAlerta.save(alerta);
        
        log.info("Alerta creada exitosamente con ID: {}", alerta.getIdAlerta());
        
        // Notificar usuarios de forma asíncrona
        notificarUsuariosAfectados(alerta);
        
        return mapperAlerta.toDTO(alerta);
    }
    
    /**
     * Genera automáticamente una alerta desde una predicción.
     * 
     * @param prediccion Predicción del modelo de IA
     * @return Alerta generada
     */
    public AlertaDTO generarAlertaDesdePrediccion(Prediccion prediccion) {
        log.info("Generando alerta desde predicción ID: {}", prediccion.getIdPrediccion());
        
        // Verificar si ya existe una alerta activa para esta zona
        LocalDateTime ahora = LocalDateTime.now();
        List<Alerta> alertasExistentes = repositorioAlerta
                .findByZonaAndActivaTrueAndFechaFinValidezAfter(prediccion.getZona(), ahora);
        
        if (!alertasExistentes.isEmpty()) {
            log.warn("Ya existe una alerta activa para la zona {}. No se crea nueva alerta.",
                    prediccion.getZona().getNombreZona());
            return mapperAlerta.toDTO(alertasExistentes.get(0));
        }
        
        // Determinar tipo de alerta según horizonte y nivel de riesgo
        TipoAlerta tipoAlerta = TipoAlerta.determinarTipo(
                prediccion.getHorizonteHoras(), 
                prediccion.getNivelRiesgo());
        
        // Generar título y mensaje
        String titulo = generarTituloAlerta(prediccion);
        String mensaje = generarMensajeAlerta(prediccion);
        String recomendaciones = generarRecomendaciones(prediccion.getNivelRiesgo());
        
        // Crear alerta
        Alerta alerta = Alerta.builder()
                .zona(prediccion.getZona())
                .prediccion(prediccion)
                .tipoAlerta(tipoAlerta)
                .nivelRiesgo(prediccion.getNivelRiesgo())
                .titulo(titulo)
                .mensaje(mensaje)
                .recomendaciones(recomendaciones)
                .fechaInicioValidez(LocalDateTime.now())
                .fechaFinValidez(calcularFechaFinValidezSegunTipo(tipoAlerta))
                .activa(true)
                .build();
        
        alerta = repositorioAlerta.save(alerta);
        
        log.info("Alerta generada automáticamente con ID: {}", alerta.getIdAlerta());
        
        // Notificar usuarios
        notificarUsuariosAfectados(alerta);
        
        return mapperAlerta.toDTO(alerta);
    }
    
    /**
     * Confirma la lectura de una alerta por parte de un usuario.
     * 
     * @param idAlerta ID de la alerta
     * @param idUsuario ID del usuario
     */
    public void confirmarLecturaAlerta(Long idAlerta, Long idUsuario) {
        log.info("Confirmando lectura de alerta {} por usuario {}", idAlerta, idUsuario);
        
        Alerta alerta = repositorioAlerta.findById(idAlerta)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Alerta no encontrada: " + idAlerta));
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Usuario no encontrado: " + idUsuario));
        
        // Buscar la notificación enviada
        repositorioNotificacionEnviada
                .findByAlertaAndUsuario(alerta, usuario)
                .ifPresent(notif -> {
                    if (!notif.getLeida()) {
                        notif.setLeida(true);
                        notif.setFechaLectura(LocalDateTime.now());
                        repositorioNotificacionEnviada.save(notif);
                        
                        // Incrementar contador en la alerta
                        alerta.incrementarConfirmacionesLectura();
                        repositorioAlerta.save(alerta);
                        
                        log.info("Lectura confirmada exitosamente");
                    }
                });
    }
    
    /**
     * Desactiva una alerta existente.
     * 
     * @param idAlerta ID de la alerta
     */
    public void desactivarAlerta(Long idAlerta) {
        log.info("Desactivando alerta ID: {}", idAlerta);
        
        Alerta alerta = repositorioAlerta.findById(idAlerta)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Alerta no encontrada: " + idAlerta));
        
        alerta.desactivar();
        repositorioAlerta.save(alerta);
        
        log.info("Alerta {} desactivada exitosamente", idAlerta);
    }
    
    /**
     * Desactiva automáticamente las alertas que han expirado.
     * 
     * @return Número de alertas desactivadas
     */
    public int desactivarAlertasExpiradas() {
        log.info("Desactivando alertas expiradas");
        
        LocalDateTime ahora = LocalDateTime.now();
        List<Alerta> alertasExpiradas = repositorioAlerta
                .findByActivaTrueAndFechaFinValidezBefore(ahora);
        
        alertasExpiradas.forEach(Alerta::desactivar);
        repositorioAlerta.saveAll(alertasExpiradas);
        
        log.info("Se desactivaron {} alertas expiradas", alertasExpiradas.size());
        
        return alertasExpiradas.size();
    }
    
    /**
     * Obtiene estadísticas de una alerta.
     * 
     * @param idAlerta ID de la alerta
     * @return Estadísticas de la alerta
     */
    @Transactional(readOnly = true)
    public EstadisticasAlertaDTO obtenerEstadisticasAlerta(Long idAlerta) {
        log.info("Obteniendo estadísticas de alerta ID: {}", idAlerta);
        
        Alerta alerta = repositorioAlerta.findById(idAlerta)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Alerta no encontrada: " + idAlerta));
        
        return EstadisticasAlertaDTO.builder()
                .idAlerta(alerta.getIdAlerta())
                .usuariosNotificados(alerta.getUsuariosNotificados())
                .confirmacionesLectura(alerta.getConfirmacionesLectura())
                .tasaConfirmacion(alerta.calcularTasaConfirmacion())
                .horasRestantes(alerta.calcularHorasRestantes())
                .activa(alerta.getActiva())
                .build();
    }
    
    /**
     * Notifica a todos los usuarios afectados por una alerta de forma asíncrona.
     * 
     * @param alerta Alerta a notificar
     */
    @Async
    protected void notificarUsuariosAfectados(Alerta alerta) {
        log.info("Notificando usuarios afectados por alerta ID: {}", alerta.getIdAlerta());
        
        // Obtener usuarios cercanos a la zona
        List<Usuario> usuariosAfectados = repositorioUsuario.findUsuariosCercanosAZona(
                alerta.getZona().getLatitudCentro().doubleValue(),
                alerta.getZona().getLongitudCentro().doubleValue(),
                radioNotificacionKm
        );
        
        log.debug("Se encontraron {} usuarios afectados", usuariosAfectados.size());
        
        // Enviar notificaciones
        usuariosAfectados.stream()
                .filter(Usuario::puedeRecibirNotificaciones)
                .forEach(usuario -> {
                    try {
                        servicioNotificaciones.enviarNotificacionAlerta(usuario, alerta);
                        alerta.incrementarUsuariosNotificados();
                    } catch (Exception e) {
                        log.error("Error al notificar usuario {}: {}", 
                                usuario.getIdUsuario(), e.getMessage());
                    }
                });
        
        repositorioAlerta.save(alerta);
        
        log.info("Notificaciones enviadas: {} usuarios", alerta.getUsuariosNotificados());
    }
    
    /**
     * Valida los datos de una alerta antes de crearla.
     */
    private void validarDatosAlerta(AlertaDTO alertaDTO) {
        if (alertaDTO.getIdZona() == null) {
            throw new ValidacionExcepcion("La zona es obligatoria");
        }
        
        if (alertaDTO.getTipoAlerta() == null) {
            throw new ValidacionExcepcion("El tipo de alerta es obligatorio");
        }
        
        if (alertaDTO.getNivelRiesgo() == null) {
            throw new ValidacionExcepcion("El nivel de riesgo es obligatorio");
        }
        
        if (alertaDTO.getTitulo() == null || alertaDTO.getTitulo().isBlank()) {
            throw new ValidacionExcepcion("El título es obligatorio");
        }
        
        if (alertaDTO.getMensaje() == null || alertaDTO.getMensaje().isBlank()) {
            throw new ValidacionExcepcion("El mensaje es obligatorio");
        }
    }
    
    /**
     * Calcula la fecha de fin de validez según el tipo de alerta.
     */
    private LocalDateTime calcularFechaFinValidez(AlertaDTO alertaDTO) {
        if (alertaDTO.getFechaFinValidez() != null) {
            return alertaDTO.getFechaFinValidez();
        }
        
        return calcularFechaFinValidezSegunTipo(alertaDTO.getTipoAlerta());
    }
    
    /**
     * Calcula la fecha de fin de validez según el tipo de alerta.
     */
    private LocalDateTime calcularFechaFinValidezSegunTipo(TipoAlerta tipoAlerta) {
        int horas = switch (tipoAlerta) {
            case PREVENTIVA -> horasValidezPreventiva;
            case ACTIVA -> horasValidezActiva;
            case CRITICA -> horasValidezCritica;
        };
        
        return LocalDateTime.now().plusHours(horas);
    }
    
    /**
     * Genera el título de una alerta basándose en la predicción.
     */
    private String generarTituloAlerta(Prediccion prediccion) {
        String nivelTexto = switch (prediccion.getNivelRiesgo()) {
            case VERDE -> "Situación normal";
            case AMARILLO -> "Riesgo de inundación - Nivel amarillo";
            case NARANJA -> "Alerta de inundación - Nivel naranja";
            case ROJO -> "âš ï¸ ALERTA CRÍTICA DE INUNDACIÓN - Nivel rojo";
        };
        
        return String.format("%s en %s", nivelTexto, prediccion.getZona().getNombreZona());
    }
    
    /**
     * Genera el mensaje de una alerta basándose en la predicción.
     */
    private String generarMensajeAlerta(Prediccion prediccion) {
        StringBuilder mensaje = new StringBuilder();
        
        mensaje.append(String.format("Se ha detectado un riesgo %s de inundación en la zona de %s (%s).\n\n",
                prediccion.getNivelRiesgo().name().toLowerCase(),
                prediccion.getZona().getNombreZona(),
                prediccion.getZona().getMunicipio()));
        
        mensaje.append("Factores de riesgo:\n");
        
        if (prediccion.getPrecipitacionPrevista() != null) {
            mensaje.append(String.format("• Precipitación prevista: %.1f mm\n", 
                    prediccion.getPrecipitacionPrevista()));
        }
        
        if (prediccion.getCaudalEstimado() != null) {
            mensaje.append(String.format("• Caudal estimado: %.1f m³/s\n", 
                    prediccion.getCaudalEstimado()));
        }
        
        mensaje.append(String.format("• Confianza del modelo: %.0f%%\n", 
                prediccion.getConfianzaModelo().doubleValue() * 100));
        
        mensaje.append(String.format("\nHorizonte temporal: %d horas", 
                prediccion.getHorizonteHoras()));
        
        return mensaje.toString();
    }
    
    /**
     * Genera recomendaciones según el nivel de riesgo.
     */
    private String generarRecomendaciones(NivelRiesgo nivelRiesgo) {
        return switch (nivelRiesgo) {
            case VERDE -> "Situación normal. No se requieren acciones específicas.";
            
            case AMARILLO -> """
                    • Manténgase informado sobre la evolución de la situación
                    • Evite estacionarse en zonas cercanas a cauces de ríos
                    • Tenga preparado un kit de emergencia básico
                    • Siga las indicaciones de las autoridades
                    """;
            
            case NARANJA -> """
                    • Evite circular por zonas inundables o vados
                    • No cruce zonas inundadas a pie o en vehículo
                    • Prepare documentación y objetos de valor para evacuación
                    • Mantenga cargado el teléfono móvil
                    • Siga estrictamente las instrucciones de protección civil
                    • Asegure puertas y ventanas
                    """;
            
            case ROJO -> """
                    âš ï¸ SITUACIÓN DE EMERGENCIA:
                    • EVACUE la zona si recibe orden de las autoridades
                    • NO circule por carreteras afectadas bajo NINGÚN concepto
                    • Diríjase a zonas elevadas si es posible
                    • Llame al 112 solo en caso de emergencia vital
                    • No intente rescatar objetos materiales
                    • Permanezca en lugar seguro hasta nueva orden
                    • Ayude a personas vulnerables en su entorno
                    """;
        };
    }
}
