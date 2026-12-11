package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.DatosMeteorologicosDTO;
import es.cordoba.alertas.excepcion.IntegracionAPIExcepcion;
import es.cordoba.alertas.mapper.MapperDatosMeteorologicos;
import es.cordoba.alertas.modelo.entidad.DatosMeteorologicos;
import es.cordoba.alertas.modelo.entidad.EstacionMeteorologica;
import es.cordoba.alertas.repositorio.RepositorioDatosMeteorologicos;
import es.cordoba.alertas.repositorio.RepositorioEstacionMeteorologica;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio de integración con la API de AEMET (Agencia Estatal de Meteorología).
 * 
 * Obtiene datos meteorológicos de las estaciones en la provincia de Córdoba
 * y los almacena en la base de datos para su posterior análisis.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioIntegracionAEMET {
    
    private final RepositorioEstacionMeteorologica repositorioEstaciones;
    private final RepositorioDatosMeteorologicos repositorioDatos;
    private final MapperDatosMeteorologicos mapperDatos;
    private final WebClient.Builder webClientBuilder;
    
    @Value("${apis.aemet.url-base}")
    private String urlBase;
    
    @Value("${apis.aemet.clave-api}")
    private String claveAPI;
    
    @Value("${apis.aemet.provincias-codigos}")
    private String codigoProvincia;
    
    @Value("${apis.aemet.timeout-segundos}")
    private Integer timeoutSegundos;
    
    /**
     * Obtiene datos meteorológicos actualizados de AEMET automáticamente.
     * Se ejecuta cada hora según configuración.
     */
    @Scheduled(fixedDelayString = "${apis.aemet.frecuencia-consulta-minutos}000", 
               initialDelay = 60000)
    public void obtenerDatosAutomaticamente() {
        log.info("Iniciando obtención automática de datos AEMET");
        
        try {
            List<EstacionMeteorologica> estaciones = repositorioEstaciones.findByActivaTrue();
            
            log.info("Consultando {} estaciones meteorológicas", estaciones.size());
            
            int datosObtenidos = 0;
            
            for (EstacionMeteorologica estacion : estaciones) {
                try {
                    DatosMeteorologicos datos = obtenerDatosEstacion(estacion);
                    if (datos != null) {
                        repositorioDatos.save(datos);
                        datosObtenidos++;
                    }
                } catch (Exception e) {
                    log.error("Error al obtener datos de estación {}: {}", 
                            estacion.getIdEstacion(), e.getMessage());
                }
            }
            
            log.info("Datos AEMET actualizados: {} estaciones procesadas, {} datos obtenidos",
                    estaciones.size(), datosObtenidos);
            
        } catch (Exception e) {
            log.error("Error en obtención automática de datos AEMET", e);
        }
    }
    
    /**
     * Obtiene los datos meteorológicos actuales de una estación específica.
     * 
     * @param estacion Estación meteorológica
     * @return Datos meteorológicos o null si no se pudieron obtener
     */
    public DatosMeteorologicos obtenerDatosEstacion(EstacionMeteorologica estacion) {
        log.debug("Obteniendo datos de estación: {}", estacion.getIdEstacion());
        
        try {
            // Construir URL de la API AEMET
            String url = String.format("%s/observacion/convencional/datos/estacion/%s",
                    urlBase, estacion.getIdEstacion());
            
            // Realizar petición a AEMET
            WebClient webClient = webClientBuilder
                    .baseUrl(urlBase)
                    .defaultHeader("api_key", claveAPI)
                    .build();
            
            // Primera petición: obtener URL de datos
            String urlDatos = webClient.get()
                    .uri("/observacion/convencional/datos/estacion/{id}", estacion.getIdEstacion())
                    .retrieve()
                    .bodyToMono(Map.class)
                    .map(response -> (String) response.get("datos"))
                    .block();
            
            if (urlDatos == null) {
                log.warn("No se obtuvo URL de datos para estación {}", estacion.getIdEstacion());
                return null;
            }
            
            // Segunda petición: obtener datos reales
            List<Map<String, Object>> datosAEMET = webClient.get()
                    .uri(urlDatos)
                    .retrieve()
                    .bodyToMono(List.class)
                    .block();
            
            if (datosAEMET == null || datosAEMET.isEmpty()) {
                log.warn("No hay datos disponibles para estación {}", estacion.getIdEstacion());
                return null;
            }
            
            // Procesar último dato (más reciente)
            Map<String, Object> datoReciente = datosAEMET.get(0);
            
            return construirDatosMeteorologicos(estacion, datoReciente);
            
        } catch (Exception e) {
            log.error("Error al consultar API AEMET para estación {}: {}", 
                    estacion.getIdEstacion(), e.getMessage());
            throw new IntegracionAPIExcepcion("AEMET", 
                    "No se pudieron obtener datos meteorológicos", e);
        }
    }
    
    /**
     * Obtiene datos meteorológicos recientes de una zona geográfica.
     * 
     * @param latitud Latitud de la zona
     * @param longitud Longitud de la zona
     * @return Datos meteorológicos promedio de la zona
     */
    @Transactional(readOnly = true)
    public DatosMeteorologicosDTO obtenerDatosRecientesZona(Double latitud, Double longitud) {
        log.debug("Obteniendo datos meteorológicos para ubicación ({}, {})", latitud, longitud);
        
        // Buscar estaciones cercanas (radio 50 km)
        List<EstacionMeteorologica> estacionesCercanas = 
                repositorioEstaciones.findEstacionesCercanas(latitud, longitud, 50);
        
        if (estacionesCercanas.isEmpty()) {
            log.warn("No se encontraron estaciones cercanas a ({}, {})", latitud, longitud);
            return crearDatosVacios();
        }
        
        // Obtener último dato de cada estación
        LocalDateTime hace24h = LocalDateTime.now().minusHours(24);
        List<DatosMeteorologicos> datosRecientes = estacionesCercanas.stream()
                .map(repositorioDatos::findFirstByEstacionOrderByFechaHoraDesc)
                .filter(opt -> opt.isPresent() && opt.get().getFechaHora().isAfter(hace24h))
                .map(opt -> opt.get())
                .collect(Collectors.toList());
        
        if (datosRecientes.isEmpty()) {
            log.warn("No hay datos recientes para la zona");
            return crearDatosVacios();
        }
        
        // Calcular promedios
        return calcularPromediosDatos(datosRecientes);
    }
    
    /**
     * Construye una entidad DatosMeteorologicos desde la respuesta de AEMET.
     */
    private DatosMeteorologicos construirDatosMeteorologicos(
            EstacionMeteorologica estacion, Map<String, Object> datoAEMET) {
        
        return DatosMeteorologicos.builder()
                .estacion(estacion)
                .fechaHora(parsearFecha(datoAEMET.get("fint")))
                .temperatura(parsearDecimal(datoAEMET.get("ta")))
                .humedad(parsearDecimal(datoAEMET.get("hr")))
                .precipitacionMm(parsearDecimal(datoAEMET.get("prec")))
                .precipitacionAcumulada24h(calcularPrecipitacionAcumulada24h(estacion))
                .intensidadLluvia(calcularIntensidadLluvia(datoAEMET))
                .presionAtmosferica(parsearDecimal(datoAEMET.get("pres")))
                .velocidadViento(parsearDecimal(datoAEMET.get("vv")))
                .direccionViento(parsearEntero(datoAEMET.get("dv")))
                .visibilidadKm(parsearDecimal(datoAEMET.get("vis")))
                .build();
    }
    
    /**
     * Calcula la precipitación acumulada en las últimas 24 horas.
     */
    private BigDecimal calcularPrecipitacionAcumulada24h(EstacionMeteorologica estacion) {
        LocalDateTime hace24h = LocalDateTime.now().minusHours(24);
        
        Double acumulada = repositorioDatos.calcularPrecipitacionAcumulada(
                estacion, hace24h, LocalDateTime.now());
        
        return acumulada != null ? BigDecimal.valueOf(acumulada) : BigDecimal.ZERO;
    }
    
    /**
     * Calcula la intensidad de lluvia actual (mm/h).
     */
    private BigDecimal calcularIntensidadLluvia(Map<String, Object> datoAEMET) {
        BigDecimal precipitacion = parsearDecimal(datoAEMET.get("prec"));
        
        if (precipitacion == null || precipitacion.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        
        // AEMET da precipitación por hora normalmente
        return precipitacion;
    }
    
    /**
     * Calcula el promedio de múltiples datos meteorológicos.
     */
    private DatosMeteorologicosDTO calcularPromediosDatos(List<DatosMeteorologicos> datos) {
        int n = datos.size();
        
        double tempMedia = datos.stream()
                .filter(d -> d.getTemperatura() != null)
                .mapToDouble(d -> d.getTemperatura().doubleValue())
                .average()
                .orElse(0.0);
        
        double humedadMedia = datos.stream()
                .filter(d -> d.getHumedad() != null)
                .mapToDouble(d -> d.getHumedad().doubleValue())
                .average()
                .orElse(0.0);
        
        double precipAcumulada = datos.stream()
                .filter(d -> d.getPrecipitacionAcumulada24h() != null)
                .mapToDouble(d -> d.getPrecipitacionAcumulada24h().doubleValue())
                .max()
                .orElse(0.0);
        
        double intensidad = datos.stream()
                .filter(d -> d.getIntensidadLluvia() != null)
                .mapToDouble(d -> d.getIntensidadLluvia().doubleValue())
                .max()
                .orElse(0.0);
        
        return DatosMeteorologicosDTO.builder()
                .temperatura(tempMedia)
                .humedad(humedadMedia)
                .precipitacionAcumulada24h(precipAcumulada)
                .intensidadLluvia(intensidad)
                .fechaHora(LocalDateTime.now())
                .build();
    }
    
    /**
     * Crea un DTO con datos meteorológicos vacíos/por defecto.
     */
    private DatosMeteorologicosDTO crearDatosVacios() {
        return DatosMeteorologicosDTO.builder()
                .temperatura(15.0)
                .humedad(60.0)
                .precipitacionAcumulada24h(0.0)
                .intensidadLluvia(0.0)
                .fechaHora(LocalDateTime.now())
                .build();
    }
    
    /**
     * Parsea una fecha de AEMET al formato LocalDateTime.
     */
    private LocalDateTime parsearFecha(Object fecha) {
        if (fecha == null) {
            return LocalDateTime.now();
        }
        
        try {
            // AEMET usa formato ISO 8601
            return LocalDateTime.parse(fecha.toString().substring(0, 19));
        } catch (Exception e) {
            log.warn("Error al parsear fecha: {}", fecha);
            return LocalDateTime.now();
        }
    }
    
    /**
     * Parsea un valor numérico decimal de AEMET.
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
    
    /**
     * Parsea un valor numérico entero de AEMET.
     */
    private Integer parsearEntero(Object valor) {
        if (valor == null) {
            return null;
        }
        
        try {
            if (valor instanceof Number) {
                return ((Number) valor).intValue();
            }
            return Integer.parseInt(valor.toString());
        } catch (Exception e) {
            log.warn("Error al parsear entero: {}", valor);
            return null;
        }
    }
}
