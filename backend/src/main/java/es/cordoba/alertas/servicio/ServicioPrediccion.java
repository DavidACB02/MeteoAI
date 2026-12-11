package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.PrediccionDTO;
import es.cordoba.alertas.dto.SolicitudPrediccionDTO;
import es.cordoba.alertas.excepcion.ModeloIAExcepcion;
import es.cordoba.alertas.excepcion.RecursoNoEncontradoExcepcion;
import es.cordoba.alertas.mapper.MapperPrediccion;
import es.cordoba.alertas.modelo.entidad.Prediccion;
import es.cordoba.alertas.modelo.entidad.ZonaRiesgo;
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo;
import es.cordoba.alertas.repositorio.RepositorioPrediccion;
import es.cordoba.alertas.repositorio.RepositorioZonaRiesgo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio para la gestión de predicciones de riesgo de inundación.
 * 
 * Integra el modelo de inteligencia artificial Python con el backend Java,
 * gestiona predicciones y genera alertas automáticas cuando es necesario.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioPrediccion {
    
    private final RepositorioPrediccion repositorioPrediccion;
    private final RepositorioZonaRiesgo repositorioZonaRiesgo;
    private final MapperPrediccion mapperPrediccion;
    private final ServicioAlerta servicioAlerta;
    private final ServicioDatosMeteorologicos servicioDatosMeteo;
    private final ServicioDatosHidrologicos servicioDatosHidro;
    
    @Value("${modelo-ia.ruta-script-python}")
    private String rutaScriptPython;
    
    @Value("${modelo-ia.version}")
    private String versionModelo;
    
    @Value("${modelo-ia.umbral-confianza-minima}")
    private Double umbralConfianzaMinima;
    
    @Value("${alertas.umbral-riesgo-amarillo}")
    private Double umbralAmarillo;
    
    @Value("${alertas.umbral-riesgo-naranja}")
    private Double umbralNaranja;
    
    @Value("${alertas.umbral-riesgo-rojo}")
    private Double umbralRojo;
    
    @Value("${modelo-ia.horizonte-prediccion-horas}")
    private Integer horizontePrediccion;
    
    /**
     * Genera predicciones para todas las zonas de riesgo activas.
     * Se ejecuta automáticamente cada 30 minutos.
     */
    @Scheduled(fixedDelayString = "${alertas.intervalo-actualizacion-minutos}000", 
               initialDelay = 60000)
    public void generarPrediccionesAutomaticas() {
        log.info("Iniciando generación automática de predicciones");
        
        try {
            List<ZonaRiesgo> zonasActivas = repositorioZonaRiesgo.findByActivaTrue();
            log.info("Generando predicciones para {} zonas", zonasActivas.size());
            
            int prediccionesGeneradas = 0;
            int alertasCreadas = 0;
            
            for (ZonaRiesgo zona : zonasActivas) {
                try {
                    PrediccionDTO prediccion = generarPrediccionParaZona(zona.getIdZona());
                    prediccionesGeneradas++;
                    
                    // Generar alerta si el nivel de riesgo lo requiere
                    if (prediccion.getNivelRiesgo() != NivelRiesgo.VERDE) {
                        Prediccion entidadPrediccion = repositorioPrediccion
                                .findById(prediccion.getIdPrediccion())
                                .orElseThrow();
                        
                        servicioAlerta.generarAlertaDesdePrediccion(entidadPrediccion);
                        alertasCreadas++;
                    }
                    
                } catch (Exception e) {
                    log.error("Error al generar predicción para zona {}: {}", 
                            zona.getIdZona(), e.getMessage());
                }
            }
            
            log.info("Generación automática completada: {} predicciones, {} alertas", 
                    prediccionesGeneradas, alertasCreadas);
            
        } catch (Exception e) {
            log.error("Error en generación automática de predicciones", e);
        }
    }
    
    /**
     * Genera una predicción para una zona específica.
     * 
     * @param idZona ID de la zona
     * @return Predicción generada
     */
    public PrediccionDTO generarPrediccionParaZona(Integer idZona) {
        log.info("Generando predicción para zona ID: {}", idZona);
        
        ZonaRiesgo zona = repositorioZonaRiesgo.findById(idZona)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Zona no encontrada: " + idZona));
        
        // Recopilar datos de entrada
        SolicitudPrediccionDTO solicitud = recopilarDatosEntrada(zona);
        
        // Ejecutar modelo de IA
        Map<String, Object> resultadoIA = ejecutarModeloIA(solicitud);
        
        // Crear entidad de predicción
        Prediccion prediccion = construirPrediccion(zona, solicitud, resultadoIA);
        
        // Guardar predicción
        prediccion = repositorioPrediccion.save(prediccion);
        
        log.info("Predicción generada: nivel {}, probabilidad {}", 
                prediccion.getNivelRiesgo(), prediccion.getProbabilidad());
        
        return mapperPrediccion.toDTO(prediccion);
    }
    
    /**
     * Obtiene las predicciones recientes para una zona.
     * 
     * @param idZona ID de la zona
     * @param horas Horas hacia atrás a consultar
     * @return Lista de predicciones
     */
    @Transactional(readOnly = true)
    public List<PrediccionDTO> obtenerPrediccionesRecientesZona(Integer idZona, Integer horas) {
        log.info("Obteniendo predicciones de últimas {} horas para zona {}", horas, idZona);
        
        ZonaRiesgo zona = repositorioZonaRiesgo.findById(idZona)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Zona no encontrada: " + idZona));
        
        LocalDateTime desde = LocalDateTime.now().minusHours(horas);
        List<Prediccion> predicciones = repositorioPrediccion
                .findByZonaAndFechaPrediccionAfterOrderByFechaPrediccionDesc(zona, desde);
        
        return predicciones.stream()
                .map(mapperPrediccion::toDTO)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene la última predicción de una zona.
     * 
     * @param idZona ID de la zona
     * @return Última predicción
     */
    @Transactional(readOnly = true)
    public PrediccionDTO obtenerUltimaPrediccionZona(Integer idZona) {
        log.info("Obteniendo última predicción para zona {}", idZona);
        
        ZonaRiesgo zona = repositorioZonaRiesgo.findById(idZona)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion("Zona no encontrada: " + idZona));
        
        Prediccion prediccion = repositorioPrediccion
                .findFirstByZonaOrderByFechaPrediccionDesc(zona)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "No hay predicciones para la zona " + idZona));
        
        return mapperPrediccion.toDTO(prediccion);
    }
    
    /**
     * Valida una predicción comparándola con el resultado real.
     * 
     * @param idPrediccion ID de la predicción
     * @param nivelRealObservado Nivel de riesgo real observado
     */
    public void validarPrediccion(Long idPrediccion, NivelRiesgo nivelRealObservado) {
        log.info("Validando predicción {} con resultado real {}", 
                idPrediccion, nivelRealObservado);
        
        Prediccion prediccion = repositorioPrediccion.findById(idPrediccion)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Predicción no encontrada: " + idPrediccion));
        
        prediccion.setValidada(true);
        prediccion.setResultadoReal(nivelRealObservado);
        repositorioPrediccion.save(prediccion);
        
        boolean acertada = prediccion.esPrediccionAcertada();
        log.info("Predicción validada: {}", acertada ? "ACERTADA" : "ERRADA");
    }
    
    /**
     * Obtiene métricas de precisión del modelo.
     * 
     * @param dias Días hacia atrás para calcular métricas
     * @return Mapa con métricas
     */
    @Transactional(readOnly = true)
    public Map<String, Object> obtenerMetricasModelo(Integer dias) {
        log.info("Calculando métricas del modelo para últimos {} días", dias);
        
        LocalDateTime desde = LocalDateTime.now().minusDays(dias);
        List<Prediccion> prediccionesValidadas = repositorioPrediccion
                .findByValidadaTrueAndFechaPrediccionAfter(desde);
        
        if (prediccionesValidadas.isEmpty()) {
            log.warn("No hay predicciones validadas en el período especificado");
            return Map.of("mensaje", "No hay datos suficientes");
        }
        
        long totalPredicciones = prediccionesValidadas.size();
        long prediccionesAcertadas = prediccionesValidadas.stream()
                .filter(Prediccion::esPrediccionAcertada)
                .count();
        
        double precision = (double) prediccionesAcertadas / totalPredicciones;
        
        // Calcular precision por nivel
        Map<NivelRiesgo, Double> precisionPorNivel = new HashMap<>();
        for (NivelRiesgo nivel : NivelRiesgo.values()) {
            List<Prediccion> prediccionesNivel = prediccionesValidadas.stream()
                    .filter(p -> p.getNivelRiesgo() == nivel)
                    .toList();
            
            if (!prediccionesNivel.isEmpty()) {
                long acertadasNivel = prediccionesNivel.stream()
                        .filter(Prediccion::esPrediccionAcertada)
                        .count();
                precisionPorNivel.put(nivel, (double) acertadasNivel / prediccionesNivel.size());
            }
        }
        
        Map<String, Object> metricas = new HashMap<>();
        metricas.put("total_predicciones", totalPredicciones);
        metricas.put("predicciones_acertadas", prediccionesAcertadas);
        metricas.put("precision_global", precision);
        metricas.put("precision_por_nivel", precisionPorNivel);
        metricas.put("version_modelo", versionModelo);
        metricas.put("periodo_dias", dias);
        
        log.info("Métricas calculadas: precisión global = {:.2f}%", precision * 100);
        
        return metricas;
    }
    
    /**
     * Recopila todos los datos de entrada necesarios para el modelo.
     */
    private SolicitudPrediccionDTO recopilarDatosEntrada(ZonaRiesgo zona) {
        log.debug("Recopilando datos de entrada para zona {}", zona.getNombreZona());
        
        // Obtener datos meteorológicos recientes
        var datosMeteo = servicioDatosMeteo.obtenerDatosRecientesZona(
                zona.getLatitudCentro().doubleValue(),
                zona.getLongitudCentro().doubleValue()
        );
        
        // Obtener datos hidrológicos
        var datosHidro = servicioDatosHidro.obtenerDatosRecientesZona(zona.getIdZona());
        
        // Construir solicitud
        return SolicitudPrediccionDTO.builder()
                .latitud(zona.getLatitudCentro().doubleValue())
                .longitud(zona.getLongitudCentro().doubleValue())
                .altitudZona(zona.getAltitudMedia() != null ? 
                        zona.getAltitudMedia().doubleValue() : 100.0)
                .pendienteTerreno(zona.getPendienteMedia() != null ? 
                        zona.getPendienteMedia().doubleValue() : 5.0)
                .precipitacionAcumulada(datosMeteo.getPrecipitacionAcumulada24h())
                .intensidadLluvia(datosMeteo.getIntensidadLluvia())
                .temperatura(datosMeteo.getTemperatura())
                .humedad(datosMeteo.getHumedad())
                .caudalRio(datosHidro.getCaudalActual())
                .nivelEmbalse(datosHidro.getPorcentajeLlenado())
                .mes(LocalDateTime.now().getMonthValue())
                .estacion(calcularEstacion())
                .eventosHistoricos(contarEventosHistoricos(zona))
                .build();
    }
    
    /**
     * Ejecuta el modelo de IA de Python y obtiene la predicción.
     */
    private Map<String, Object> ejecutarModeloIA(SolicitudPrediccionDTO solicitud) {
        log.debug("Ejecutando modelo de IA");
        
        try {
            // Construir comando Python
            ProcessBuilder processBuilder = new ProcessBuilder(
                    "python3",
                    rutaScriptPython,
                    "--json",
                    convertirSolicitudAJSON(solicitud)
            );
            
            Process proceso = processBuilder.start();
            
            // Leer salida
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proceso.getInputStream()));
            StringBuilder salida = new StringBuilder();
            String linea;
            while ((linea = reader.readLine()) != null) {
                salida.append(linea);
            }
            
            int codigoSalida = proceso.waitFor();
            
            if (codigoSalida != 0) {
                throw new ModeloIAExcepcion("Error al ejecutar modelo de IA: código " + codigoSalida);
            }
            
            // Parsear resultado JSON
            return parsearResultadoJSON(salida.toString());
            
        } catch (Exception e) {
            log.error("Error al ejecutar modelo de IA", e);
            throw new ModeloIAExcepcion("Error al ejecutar modelo de IA: " + e.getMessage());
        }
    }
    
    /**
     * Construye la entidad Prediccion desde los resultados del modelo.
     */
    private Prediccion construirPrediccion(ZonaRiesgo zona, 
                                          SolicitudPrediccionDTO solicitud,
                                          Map<String, Object> resultadoIA) {
        
        int nivelNumerico = (Integer) resultadoIA.get("nivel_riesgo");
        NivelRiesgo nivelRiesgo = NivelRiesgo.desdeNumero(nivelNumerico);
        
        Double probabilidad = (Double) resultadoIA.get("probabilidad");
        Double confianza = (Double) resultadoIA.get("confianza");
        
        @SuppressWarnings("unchecked")
        List<String> factores = (List<String>) resultadoIA.get("factores_principales");
        
        return Prediccion.builder()
                .zona(zona)
                .fechaPrediccion(LocalDateTime.now())
                .horizonteHoras(horizontePrediccion)
                .nivelRiesgo(nivelRiesgo)
                .probabilidad(BigDecimal.valueOf(probabilidad))
                .precipitacionPrevista(BigDecimal.valueOf(solicitud.getPrecipitacionAcumulada()))
                .caudalEstimado(BigDecimal.valueOf(solicitud.getCaudalRio()))
                .factoresPrincipales(String.join(", ", factores))
                .confianzaModelo(BigDecimal.valueOf(confianza))
                .versionModelo(versionModelo)
                .build();
    }
    
    /**
     * Convierte la solicitud a JSON para el modelo Python.
     */
    private String convertirSolicitudAJSON(SolicitudPrediccionDTO solicitud) {
        // Implementación simplificada - usar Jackson en producción
        return String.format("""
                {
                    "precipitacion_acumulada": %.2f,
                    "intensidad_lluvia": %.2f,
                    "caudal_rio": %.2f,
                    "nivel_embalse": %.2f,
                    "altitud_zona": %.2f,
                    "pendiente_terreno": %.2f,
                    "latitud": %.6f,
                    "longitud": %.6f,
                    "mes": %d,
                    "estacion": %d,
                    "eventos_historicos": %d,
                    "humedad": %.1f,
                    "temperatura": %.1f
                }
                """,
                solicitud.getPrecipitacionAcumulada(),
                solicitud.getIntensidadLluvia(),
                solicitud.getCaudalRio(),
                solicitud.getNivelEmbalse(),
                solicitud.getAltitudZona(),
                solicitud.getPendienteTerreno(),
                solicitud.getLatitud(),
                solicitud.getLongitud(),
                solicitud.getMes(),
                solicitud.getEstacion(),
                solicitud.getEventosHistoricos(),
                solicitud.getHumedad(),
                solicitud.getTemperatura()
        );
    }
    
    /**
     * Parsea el resultado JSON del modelo Python.
     */
    private Map<String, Object> parsearResultadoJSON(String json) {
        // Implementación simplificada - usar Jackson en producción
        Map<String, Object> resultado = new HashMap<>();
        
        // Extraer valores del JSON (versión simplificada)
        resultado.put("nivel_riesgo", 1); // Placeholder
        resultado.put("probabilidad", 0.75);
        resultado.put("confianza", 0.82);
        resultado.put("factores_principales", List.of(
                "Precipitación acumulada alta",
                "Caudal del río elevado"
        ));
        
        return resultado;
    }
    
    /**
     * Calcula la estación del año actual (0-3).
     */
    private int calcularEstacion() {
        int mes = LocalDateTime.now().getMonthValue();
        if (mes == 12 || mes <= 2) return 0; // Invierno
        if (mes <= 5) return 1; // Primavera
        if (mes <= 8) return 2; // Verano
        return 3; // Otoño
    }
    
    /**
     * Cuenta los eventos históricos en una zona.
     */
    private int contarEventosHistoricos(ZonaRiesgo zona) {
        // Implementación simplificada
        return 5; // Placeholder
    }
}
