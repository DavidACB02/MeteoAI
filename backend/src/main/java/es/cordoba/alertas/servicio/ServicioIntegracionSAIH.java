package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.DatosHidrologicosDTO;
import es.cordoba.alertas.excepcion.IntegracionAPIExcepcion;
import es.cordoba.alertas.mapper.MapperDatosHidrologicos;
import es.cordoba.alertas.modelo.entidad.DatosHidrologicos;
import es.cordoba.alertas.modelo.entidad.EstacionAforo;
import es.cordoba.alertas.modelo.enumeracion.TendenciaHidrologica;
import es.cordoba.alertas.repositorio.RepositorioDatosHidrologicos;
import es.cordoba.alertas.repositorio.RepositorioEstacionAforo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio de integración con SAIH Guadalquivir (Sistema Automático de Información Hidrológica).
 * 
 * Obtiene datos de caudales, niveles de agua y estados de embalses
 * de las estaciones de aforo en la cuenca del Guadalquivir.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioIntegracionSAIH {
    
    private final RepositorioEstacionAforo repositorioEstaciones;
    private final RepositorioDatosHidrologicos repositorioDatos;
    private final MapperDatosHidrologicos mapperDatos;
    private final WebClient.Builder webClientBuilder;
    
    @Value("${apis.saih.url-base}")
    private String urlBase;
    
    @Value("${apis.saih.cuenca}")
    private String cuenca;
    
    @Value("${apis.saih.timeout-segundos}")
    private Integer timeoutSegundos;
    
    /**
     * Obtiene datos hidrológicos actualizados de SAIH automáticamente.
     * Se ejecuta cada 30 minutos según configuración.
     */
    @Scheduled(fixedDelayString = "${apis.saih.frecuencia-consulta-minutos}000",
               initialDelay = 30000)
    public void obtenerDatosAutomaticamente() {
        log.info("Iniciando obtención automática de datos SAIH");
        
        try {
            List<EstacionAforo> estaciones = repositorioEstaciones.findByActivaTrue();
            
            log.info("Consultando {} estaciones de aforo", estaciones.size());
            
            int datosObtenidos = 0;
            
            for (EstacionAforo estacion : estaciones) {
                try {
                    DatosHidrologicos datos = obtenerDatosEstacion(estacion);
                    if (datos != null) {
                        // Calcular tendencia antes de guardar
                        datos.setTendencia(calcularTendencia(estacion, datos));
                        repositorioDatos.save(datos);
                        datosObtenidos++;
                    }
                } catch (Exception e) {
                    log.error("Error al obtener datos de estación {}: {}", 
                            estacion.getIdAforo(), e.getMessage());
                }
            }
            
            log.info("Datos SAIH actualizados: {} estaciones procesadas, {} datos obtenidos",
                    estaciones.size(), datosObtenidos);
            
        } catch (Exception e) {
            log.error("Error en obtención automática de datos SAIH", e);
        }
    }
    
    /**
     * Obtiene los datos hidrológicos actuales de una estación de aforo.
     * 
     * @param estacion Estación de aforo
     * @return Datos hidrológicos o null si no se pudieron obtener
     */
    public DatosHidrologicos obtenerDatosEstacion(EstacionAforo estacion) {
        log.debug("Obteniendo datos de estación de aforo: {}", estacion.getIdAforo());
        
        try {
            // Construir URL según tipo de estación
            String endpoint = estacion.getTipo().name().equals("RIO") ? 
                    "/tiempo-real/caudal" : "/tiempo-real/embalse";
            
            WebClient webClient = webClientBuilder
                    .baseUrl(urlBase)
                    .build();
            
            // Realizar petición a SAIH
            Map<String, Object> respuesta = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(endpoint)
                            .queryParam("estacion", estacion.getIdAforo())
                            .queryParam("cuenca", cuenca)
                            .build())
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
            
            if (respuesta == null || respuesta.isEmpty()) {
                log.warn("No hay datos disponibles para estación {}", estacion.getIdAforo());
                return null;
            }
            
            return construirDatosHidrologicos(estacion, respuesta);
            
        } catch (Exception e) {
            log.error("Error al consultar API SAIH para estación {}: {}", 
                    estacion.getIdAforo(), e.getMessage());
            throw new IntegracionAPIExcepcion("SAIH", 
                    "No se pudieron obtener datos hidrológicos", e);
        }
    }
    
    /**
     * Obtiene datos hidrológicos recientes de una zona.
     * 
     * @param idZona ID de la zona de riesgo
     * @return Datos hidrológicos promedio de la zona
     */
    @Transactional(readOnly = true)
    public DatosHidrologicosDTO obtenerDatosRecientesZona(Integer idZona) {
        log.debug("Obteniendo datos hidrológicos para zona {}", idZona);
        
        // Obtener estaciones de aforo de la zona
        // Por simplicidad, obtenemos todas las activas de Córdoba
        List<EstacionAforo> estaciones = repositorioEstaciones.findByActivaTrue();
        
        if (estaciones.isEmpty()) {
            log.warn("No se encontraron estaciones de aforo activas");
            return crearDatosVacios();
        }
        
        // Obtener último dato de cada estación
        LocalDateTime hace2h = LocalDateTime.now().minusHours(2);
        List<DatosHidrologicos> datosRecientes = estaciones.stream()
                .map(repositorioDatos::findFirstByEstacionOrderByFechaHoraDesc)
                .filter(opt -> opt.isPresent() && opt.get().getFechaHora().isAfter(hace2h))
                .map(opt -> opt.get())
                .collect(Collectors.toList());
        
        if (datosRecientes.isEmpty()) {
            log.warn("No hay datos hidrológicos recientes");
            return crearDatosVacios();
        }
        
        // Calcular promedios y máximos
        return calcularEstadisticasDatos(datosRecientes);
    }
    
    /**
     * Construye una entidad DatosHidrologicos desde la respuesta de SAIH.
     */
    private DatosHidrologicos construirDatosHidrologicos(
            EstacionAforo estacion, Map<String, Object> datoSAIH) {
        
        DatosHidrologicos.DatosHidrologicosBuilder builder = DatosHidrologicos.builder()
                .estacion(estacion)
                .fechaHora(parsearFecha(datoSAIH.get("fecha")));
        
        // Datos según tipo de estación
        if (estacion.getTipo().name().equals("RIO")) {
            builder.caudalM3s(parsearDecimal(datoSAIH.get("caudal")))
                   .nivelAguaM(parsearDecimal(datoSAIH.get("nivel")));
        } else {
            // Embalse
            builder.volumenEmbalseHm3(parsearDecimal(datoSAIH.get("volumen")))
                   .porcentajeLlenado(parsearDecimal(datoSAIH.get("porcentaje")));
        }
        
        return builder.build();
    }
    
    /**
     * Calcula la tendencia hidrológica comparando con datos anteriores.
     */
    private TendenciaHidrologica calcularTendencia(EstacionAforo estacion, 
                                                   DatosHidrologicos datosActuales) {
        try {
            // Obtener dato de hace 1 hora
            LocalDateTime hace1h = LocalDateTime.now().minusHours(1);
            LocalDateTime hace30min = LocalDateTime.now().minusMinutes(30);
            
            List<DatosHidrologicos> datosAnteriores = repositorioDatos
                    .findByEstacionAndFechaHoraBetweenOrderByFechaHora(
                            estacion, hace1h, hace30min);
            
            if (datosAnteriores.isEmpty()) {
                return TendenciaHidrologica.ESTABLE;
            }
            
            DatosHidrologicos datoAnterior = datosAnteriores.get(datosAnteriores.size() - 1);
            
            // Comparar caudal o nivel
            BigDecimal valorActual = datosActuales.getCaudalM3s() != null ?
                    datosActuales.getCaudalM3s() : datosActuales.getPorcentajeLlenado();
            
            BigDecimal valorAnterior = datoAnterior.getCaudalM3s() != null ?
                    datoAnterior.getCaudalM3s() : datoAnterior.getPorcentajeLlenado();
            
            if (valorActual == null || valorAnterior == null) {
                return TendenciaHidrologica.ESTABLE;
            }
            
            double diferencia = valorActual.doubleValue() - valorAnterior.doubleValue();
            double porcentajeCambio = Math.abs(diferencia / valorAnterior.doubleValue()) * 100;
            
            // Si el cambio es menor al 5%, consideramos estable
            if (porcentajeCambio < 5.0) {
                return TendenciaHidrologica.ESTABLE;
            }
            
            return diferencia > 0 ? TendenciaHidrologica.SUBIENDO : TendenciaHidrologica.BAJANDO;
            
        } catch (Exception e) {
            log.warn("Error al calcular tendencia: {}", e.getMessage());
            return TendenciaHidrologica.ESTABLE;
        }
    }
    
    /**
     * Calcula estadísticas de múltiples datos hidrológicos.
     */
    private DatosHidrologicosDTO calcularEstadisticasDatos(List<DatosHidrologicos> datos) {
        // Separar ríos y embalses
        List<DatosHidrologicos> datosRios = datos.stream()
                .filter(d -> d.getCaudalM3s() != null)
                .collect(Collectors.toList());
        
        List<DatosHidrologicos> datosEmbalses = datos.stream()
                .filter(d -> d.getVolumenEmbalseHm3() != null)
                .collect(Collectors.toList());
        
        DatosHidrologicosDTO.DatosHidrologicosDTOBuilder builder = 
                DatosHidrologicosDTO.builder()
                        .fechaHora(LocalDateTime.now());
        
        // Caudal máximo de ríos
        if (!datosRios.isEmpty()) {
            double caudalMax = datosRios.stream()
                    .mapToDouble(d -> d.getCaudalM3s().doubleValue())
                    .max()
                    .orElse(0.0);
            
            builder.caudalActual(caudalMax);
        }
        
        // Porcentaje medio de embalses
        if (!datosEmbalses.isEmpty()) {
            double porcentajeMedio = datosEmbalses.stream()
                    .filter(d -> d.getPorcentajeLlenado() != null)
                    .mapToDouble(d -> d.getPorcentajeLlenado().doubleValue())
                    .average()
                    .orElse(0.0);
            
            builder.porcentajeLlenado(porcentajeMedio);
        }
        
        // Tendencia predominante
        long subiendo = datos.stream()
                .filter(d -> d.getTendencia() == TendenciaHidrologica.SUBIENDO)
                .count();
        
        long bajando = datos.stream()
                .filter(d -> d.getTendencia() == TendenciaHidrologica.BAJANDO)
                .count();
        
        TendenciaHidrologica tendencia = subiendo > bajando ? 
                TendenciaHidrologica.SUBIENDO : 
                (bajando > subiendo ? TendenciaHidrologica.BAJANDO : TendenciaHidrologica.ESTABLE);
        
        builder.tendencia(tendencia);
        
        return builder.build();
    }
    
    /**
     * Crea un DTO con datos hidrológicos vacíos/por defecto.
     */
    private DatosHidrologicosDTO crearDatosVacios() {
        return DatosHidrologicosDTO.builder()
                .caudalActual(0.0)
                .porcentajeLlenado(50.0)
                .tendencia(TendenciaHidrologica.ESTABLE)
                .fechaHora(LocalDateTime.now())
                .build();
    }
    
    /**
     * Verifica si una estación está en estado de alerta.
     * 
     * @param estacion Estación de aforo
     * @return true si está en alerta
     */
    public boolean estaEnAlerta(EstacionAforo estacion) {
        DatosHidrologicos ultimoDato = repositorioDatos
                .findFirstByEstacionOrderByFechaHoraDesc(estacion)
                .orElse(null);
        
        if (ultimoDato == null) {
            return false;
        }
        
        // Verificar si el caudal supera el umbral de alerta
        if (ultimoDato.getCaudalM3s() != null && estacion.getCaudalAlerta() != null) {
            return ultimoDato.getCaudalM3s().compareTo(estacion.getCaudalAlerta()) >= 0;
        }
        
        // Verificar si el embalse está muy lleno (>90%)
        if (ultimoDato.getPorcentajeLlenado() != null) {
            return ultimoDato.getPorcentajeLlenado().doubleValue() > 90.0;
        }
        
        return false;
    }
    
    /**
     * Obtiene estaciones que están en estado de alerta.
     * 
     * @return Lista de estaciones en alerta
     */
    @Transactional(readOnly = true)
    public List<EstacionAforo> obtenerEstacionesEnAlerta() {
        LocalDateTime hace2h = LocalDateTime.now().minusHours(2);
        List<DatosHidrologicos> datosAlerta = repositorioDatos.findDatosEnAlerta(hace2h);
        
        return datosAlerta.stream()
                .map(DatosHidrologicos::getEstacion)
                .distinct()
                .collect(Collectors.toList());
    }
    
    /**
     * Parsea una fecha de SAIH.
     */
    private LocalDateTime parsearFecha(Object fecha) {
        if (fecha == null) {
            return LocalDateTime.now();
        }
        
        try {
            return LocalDateTime.parse(fecha.toString().substring(0, 19));
        } catch (Exception e) {
            log.warn("Error al parsear fecha: {}", fecha);
            return LocalDateTime.now();
        }
    }
    
    /**
     * Parsea un valor decimal de SAIH.
     */
    private BigDecimal parsearDecimal(Object valor) {
        if (valor == null) {
            return null;
        }
        
        try {
            if (valor instanceof Number) {
                return BigDecimal.valueOf(((Number) valor).doubleValue());
            }
            return new BigDecimal(valor.toString());
        } catch (Exception e) {
            log.warn("Error al parsear decimal: {}", valor);
            return null;
        }
    }
}
