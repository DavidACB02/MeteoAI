package es.cordoba.alertas.mapper;

import es.cordoba.alertas.dto.*;
import es.cordoba.alertas.modelo.entidad.*;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ============================================================================
 * MAPPER: Alerta
 * ============================================================================
 */
@Component
public class MapperAlerta {
    
    public AlertaDTO toDTO(Alerta alerta) {
        if (alerta == null) {
            return null;
        }
        
        return AlertaDTO.builder()
                .idAlerta(alerta.getIdAlerta())
                .idZona(alerta.getZona() != null ? alerta.getZona().getIdZona() : null)
                .nombreZona(alerta.getZona() != null ? alerta.getZona().getNombreZona() : null)
                .municipio(alerta.getZona() != null ? alerta.getZona().getMunicipio() : null)
                .idPrediccion(alerta.getPrediccion() != null ? 
                        alerta.getPrediccion().getIdPrediccion() : null)
                .tipoAlerta(alerta.getTipoAlerta())
                .nivelRiesgo(alerta.getNivelRiesgo())
                .titulo(alerta.getTitulo())
                .mensaje(alerta.getMensaje())
                .recomendaciones(alerta.getRecomendaciones())
                .fechaEmision(alerta.getFechaEmision())
                .fechaInicioValidez(alerta.getFechaInicioValidez())
                .fechaFinValidez(alerta.getFechaFinValidez())
                .activa(alerta.getActiva())
                .usuariosNotificados(alerta.getUsuariosNotificados())
                .confirmacionesLectura(alerta.getConfirmacionesLectura())
                .tasaConfirmacion(alerta.calcularTasaConfirmacion())
                .codigoColor(alerta.obtenerCodigoColor())
                .horasRestantes(alerta.calcularHorasRestantes())
                .build();
    }
    
    public Alerta toEntity(AlertaDTO dto) {
        if (dto == null) {
            return null;
        }
        
        return Alerta.builder()
                .idAlerta(dto.getIdAlerta())
                .tipoAlerta(dto.getTipoAlerta())
                .nivelRiesgo(dto.getNivelRiesgo())
                .titulo(dto.getTitulo())
                .mensaje(dto.getMensaje())
                .recomendaciones(dto.getRecomendaciones())
                .fechaInicioValidez(dto.getFechaInicioValidez())
                .fechaFinValidez(dto.getFechaFinValidez())
                .activa(dto.getActiva())
                .build();
    }
    
    public List<AlertaDTO> toDTOList(List<Alerta> alertas) {
        if (alertas == null) {
            return List.of();
        }
        
        return alertas.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }
}


/**
 * ============================================================================
 * MAPPER: Usuario
 * ============================================================================
 */
@Component
public class MapperUsuario {
    
    public UsuarioDTO toDTO(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        
        return UsuarioDTO.builder()
                .idUsuario(usuario.getIdUsuario())
                .nombre(usuario.getNombre())
                .apellidos(usuario.getApellidos())
                .email(usuario.getEmail())
                .telefono(usuario.getTelefono())
                .latitud(usuario.getLatitud() != null ? usuario.getLatitud().doubleValue() : null)
                .longitud(usuario.getLongitud() != null ? usuario.getLongitud().doubleValue() : null)
                .municipio(usuario.getMunicipio())
                .tokenFcm(usuario.getTokenFcm())
                .notificacionesActivas(usuario.getNotificacionesActivas())
                .ubicacionCompartida(usuario.getUbicacionCompartida())
                .fechaRegistro(usuario.getFechaRegistro())
                .ultimoAcceso(usuario.getUltimoAcceso())
                .activo(usuario.getActivo())
                .nombreCompleto(usuario.getNombreCompleto())
                .build();
    }
    
    public Usuario toEntity(UsuarioDTO dto) {
        if (dto == null) {
            return null;
        }
        
        return Usuario.builder()
                .idUsuario(dto.getIdUsuario())
                .nombre(dto.getNombre())
                .apellidos(dto.getApellidos())
                .email(dto.getEmail())
                .telefono(dto.getTelefono())
                .latitud(dto.getLatitud() != null ? 
                        java.math.BigDecimal.valueOf(dto.getLatitud()) : null)
                .longitud(dto.getLongitud() != null ? 
                        java.math.BigDecimal.valueOf(dto.getLongitud()) : null)
                .municipio(dto.getMunicipio())
                .tokenFcm(dto.getTokenFcm())
                .notificacionesActivas(dto.getNotificacionesActivas())
                .ubicacionCompartida(dto.getUbicacionCompartida())
                .activo(dto.getActivo())
                .build();
    }
    
    public UsuarioDTO toDTOSinDatosSensibles(Usuario usuario) {
        UsuarioDTO dto = toDTO(usuario);
        if (dto != null) {
            dto.setTokenFcm(null);
            dto.setLatitud(null);
            dto.setLongitud(null);
        }
        return dto;
    }
}


/**
 * ============================================================================
 * MAPPER: Zona de Riesgo
 * ============================================================================
 */
@Component
public class MapperZonaRiesgo {
    
    public ZonaRiesgoDTO toDTO(ZonaRiesgo zona) {
        if (zona == null) {
            return null;
        }
        
        return ZonaRiesgoDTO.builder()
                .idZona(zona.getIdZona())
                .nombreZona(zona.getNombreZona())
                .municipio(zona.getMunicipio())
                .tipoZona(zona.getTipoZona())
                .geometriaGeojson(zona.getGeometriaGeojson())
                .latitudCentro(zona.getLatitudCentro() != null ? 
                        zona.getLatitudCentro().doubleValue() : null)
                .longitudCentro(zona.getLongitudCentro() != null ? 
                        zona.getLongitudCentro().doubleValue() : null)
                .altitudMedia(zona.getAltitudMedia() != null ? 
                        zona.getAltitudMedia().doubleValue() : null)
                .pendienteMedia(zona.getPendienteMedia() != null ? 
                        zona.getPendienteMedia().doubleValue() : null)
                .superficieKm2(zona.getSuperficieKm2() != null ? 
                        zona.getSuperficieKm2().doubleValue() : null)
                .poblacionEstimada(zona.getPoblacionEstimada())
                .nivelRiesgoBase(zona.getNivelRiesgoBase())
                .cuencaHidrografica(zona.getCuencaHidrografica())
                .activa(zona.getActiva())
                .densidadPoblacion(zona.calcularDensidadPoblacion())
                .factorVulnerabilidad(zona.calcularFactorVulnerabilidad())
                .build();
    }
    
    public ZonaRiesgo toEntity(ZonaRiesgoDTO dto) {
        if (dto == null) {
            return null;
        }
        
        return ZonaRiesgo.builder()
                .idZona(dto.getIdZona())
                .nombreZona(dto.getNombreZona())
                .municipio(dto.getMunicipio())
                .tipoZona(dto.getTipoZona())
                .geometriaGeojson(dto.getGeometriaGeojson())
                .latitudCentro(dto.getLatitudCentro() != null ? 
                        java.math.BigDecimal.valueOf(dto.getLatitudCentro()) : null)
                .longitudCentro(dto.getLongitudCentro() != null ? 
                        java.math.BigDecimal.valueOf(dto.getLongitudCentro()) : null)
                .altitudMedia(dto.getAltitudMedia() != null ? 
                        java.math.BigDecimal.valueOf(dto.getAltitudMedia()) : null)
                .pendienteMedia(dto.getPendienteMedia() != null ? 
                        java.math.BigDecimal.valueOf(dto.getPendienteMedia()) : null)
                .superficieKm2(dto.getSuperficieKm2() != null ? 
                        java.math.BigDecimal.valueOf(dto.getSuperficieKm2()) : null)
                .poblacionEstimada(dto.getPoblacionEstimada())
                .nivelRiesgoBase(dto.getNivelRiesgoBase())
                .cuencaHidrografica(dto.getCuencaHidrografica())
                .activa(dto.getActiva())
                .build();
    }
    
    public List<ZonaRiesgoDTO> toDTOList(List<ZonaRiesgo> zonas) {
        if (zonas == null) {
            return List.of();
        }
        
        return zonas.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }
}


/**
 * ============================================================================
 * MAPPER: Predicción
 * ============================================================================
 */
@Component
public class MapperPrediccion {
    
    public PrediccionDTO toDTO(Prediccion prediccion) {
        if (prediccion == null) {
            return null;
        }
        
        List<String> factores = prediccion.getFactoresPrincipales() != null ?
                Arrays.asList(prediccion.getFactoresPrincipales().split(",\\s*")) : List.of();
        
        return PrediccionDTO.builder()
                .idPrediccion(prediccion.getIdPrediccion())
                .idZona(prediccion.getZona() != null ? prediccion.getZona().getIdZona() : null)
                .nombreZona(prediccion.getZona() != null ? prediccion.getZona().getNombreZona() : null)
                .fechaPrediccion(prediccion.getFechaPrediccion())
                .fechaObjetivo(prediccion.calcularFechaObjetivo())
                .horizonteHoras(prediccion.getHorizonteHoras())
                .nivelRiesgo(prediccion.getNivelRiesgo())
                .probabilidad(prediccion.getProbabilidad() != null ? 
                        prediccion.getProbabilidad().doubleValue() : null)
                .precipitacionPrevista(prediccion.getPrecipitacionPrevista() != null ? 
                        prediccion.getPrecipitacionPrevista().doubleValue() : null)
                .caudalEstimado(prediccion.getCaudalEstimado() != null ? 
                        prediccion.getCaudalEstimado().doubleValue() : null)
                .factoresPrincipales(prediccion.getFactoresPrincipales())
                .factoresPrincipalesList(factores)
                .confianzaModelo(prediccion.getConfianzaModelo() != null ? 
                        prediccion.getConfianzaModelo().doubleValue() : null)
                .versionModelo(prediccion.getVersionModelo())
                .fechaCalculo(prediccion.getFechaCalculo())
                .validada(prediccion.getValidada())
                .resultadoReal(prediccion.getResultadoReal())
                .esAcertada(prediccion.getValidada() ? prediccion.esPrediccionAcertada() : null)
                .nivelUrgencia(prediccion.calcularNivelUrgencia())
                .build();
    }
    
    public Prediccion toEntity(PrediccionDTO dto) {
        if (dto == null) {
            return null;
        }
        
        return Prediccion.builder()
                .idPrediccion(dto.getIdPrediccion())
                .fechaPrediccion(dto.getFechaPrediccion())
                .horizonteHoras(dto.getHorizonteHoras())
                .nivelRiesgo(dto.getNivelRiesgo())
                .probabilidad(dto.getProbabilidad() != null ? 
                        java.math.BigDecimal.valueOf(dto.getProbabilidad()) : null)
                .precipitacionPrevista(dto.getPrecipitacionPrevista() != null ? 
                        java.math.BigDecimal.valueOf(dto.getPrecipitacionPrevista()) : null)
                .caudalEstimado(dto.getCaudalEstimado() != null ? 
                        java.math.BigDecimal.valueOf(dto.getCaudalEstimado()) : null)
                .factoresPrincipales(dto.getFactoresPrincipales())
                .confianzaModelo(dto.getConfianzaModelo() != null ? 
                        java.math.BigDecimal.valueOf(dto.getConfianzaModelo()) : null)
                .versionModelo(dto.getVersionModelo())
                .validada(dto.getValidada())
                .resultadoReal(dto.getResultadoReal())
                .build();
    }
    
    public List<PrediccionDTO> toDTOList(List<Prediccion> predicciones) {
        if (predicciones == null) {
            return List.of();
        }
        
        return predicciones.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }
}


/**
 * ============================================================================
 * MAPPER: Datos Meteorológicos
 * ============================================================================
 */
@Component
public class MapperDatosMeteorologicos {
    
    public DatosMeteorologicosDTO toDTO(DatosMeteorologicos datos) {
        if (datos == null) {
            return null;
        }
        
        return DatosMeteorologicosDTO.builder()
                .idDato(datos.getIdDato())
                .idEstacion(datos.getEstacion() != null ? 
                        datos.getEstacion().getIdEstacion() : null)
                .nombreEstacion(datos.getEstacion() != null ? 
                        datos.getEstacion().getNombre() : null)
                .fechaHora(datos.getFechaHora())
                .temperatura(datos.getTemperatura() != null ? 
                        datos.getTemperatura().doubleValue() : null)
                .humedad(datos.getHumedad() != null ? 
                        datos.getHumedad().doubleValue() : null)
                .precipitacionMm(datos.getPrecipitacionMm() != null ? 
                        datos.getPrecipitacionMm().doubleValue() : null)
                .precipitacionAcumulada24h(datos.getPrecipitacionAcumulada24h() != null ? 
                        datos.getPrecipitacionAcumulada24h().doubleValue() : null)
                .intensidadLluvia(datos.getIntensidadLluvia() != null ? 
                        datos.getIntensidadLluvia().doubleValue() : null)
                .presionAtmosferica(datos.getPresionAtmosferica() != null ? 
                        datos.getPresionAtmosferica().doubleValue() : null)
                .velocidadViento(datos.getVelocidadViento() != null ? 
                        datos.getVelocidadViento().doubleValue() : null)
                .direccionViento(datos.getDireccionViento())
                .visibilidadKm(datos.getVisibilidadKm() != null ? 
                        datos.getVisibilidadKm().doubleValue() : null)
                .build();
    }
}


/**
 * ============================================================================
 * MAPPER: Datos Hidrológicos
 * ============================================================================
 */
@Component
public class MapperDatosHidrologicos {
    
    public DatosHidrologicosDTO toDTO(DatosHidrologicos datos) {
        if (datos == null) {
            return null;
        }
        
        String estadoActual = calcularEstadoActual(datos);
        
        return DatosHidrologicosDTO.builder()
                .idHidro(datos.getIdHidro())
                .idAforo(datos.getEstacion() != null ? 
                        datos.getEstacion().getIdAforo() : null)
                .nombreEstacion(datos.getEstacion() != null ? 
                        datos.getEstacion().getNombre() : null)
                .tipo(datos.getEstacion() != null ? 
                        datos.getEstacion().getTipo().name() : null)
                .fechaHora(datos.getFechaHora())
                .caudalM3s(datos.getCaudalM3s() != null ? 
                        datos.getCaudalM3s().doubleValue() : null)
                .nivelAguaM(datos.getNivelAguaM() != null ? 
                        datos.getNivelAguaM().doubleValue() : null)
                .volumenEmbalseHm3(datos.getVolumenEmbalseHm3() != null ? 
                        datos.getVolumenEmbalseHm3().doubleValue() : null)
                .porcentajeLlenado(datos.getPorcentajeLlenado() != null ? 
                        datos.getPorcentajeLlenado().doubleValue() : null)
                .tendencia(datos.getTendencia())
                .caudalAlerta(datos.getEstacion() != null && 
                        datos.getEstacion().getCaudalAlerta() != null ?
                        datos.getEstacion().getCaudalAlerta().doubleValue() : null)
                .caudalDesbordamiento(datos.getEstacion() != null && 
                        datos.getEstacion().getCaudalDesbordamiento() != null ?
                        datos.getEstacion().getCaudalDesbordamiento().doubleValue() : null)
                .estadoActual(estadoActual)
                .build();
    }
    
    private String calcularEstadoActual(DatosHidrologicos datos) {
        if (datos.getCaudalM3s() == null || datos.getEstacion() == null) {
            return "DESCONOCIDO";
        }
        
        Double caudal = datos.getCaudalM3s().doubleValue();
        Double caudalAlerta = datos.getEstacion().getCaudalAlerta() != null ?
                datos.getEstacion().getCaudalAlerta().doubleValue() : null;
        Double caudalDesborde = datos.getEstacion().getCaudalDesbordamiento() != null ?
                datos.getEstacion().getCaudalDesbordamiento().doubleValue() : null;
        
        if (caudalDesborde != null && caudal >= caudalDesborde) {
            return "CRÍTICO";
        } else if (caudalAlerta != null && caudal >= caudalAlerta) {
            return "ALERTA";
        } else if (caudalAlerta != null && caudal >= caudalAlerta * 0.7) {
            return "VIGILANCIA";
        }
        
        return "NORMAL";
    }
}


/**
 * ============================================================================
 * MAPPER: Notificación
 * ============================================================================
 */
@Component
public class MapperNotificacion {
    
    public NotificacionDTO toDTO(NotificacionEnviada notificacion) {
        if (notificacion == null) {
            return null;
        }
        
        Alerta alerta = notificacion.getAlerta();
        
        return NotificacionDTO.builder()
                .idNotificacion(notificacion.getIdNotificacion())
                .idAlerta(alerta != null ? alerta.getIdAlerta() : null)
                .titulo(alerta != null ? alerta.getTitulo() : null)
                .mensaje(alerta != null ? alerta.getMensaje() : null)
                .nivelRiesgo(alerta != null ? alerta.getNivelRiesgo() : null)
                .fechaEnvio(notificacion.getFechaEnvio())
                .leida(notificacion.getLeida())
                .fechaLectura(notificacion.getFechaLectura())
                .codigoColor(alerta != null ? alerta.obtenerCodigoColor() : null)
                .build();
    }
    
    public List<NotificacionDTO> toDTOList(List<NotificacionEnviada> notificaciones) {
        if (notificaciones == null) {
            return List.of();
        }
        
        return notificaciones.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }
}
