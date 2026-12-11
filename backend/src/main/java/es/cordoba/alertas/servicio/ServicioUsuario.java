package es.cordoba.alertas.servicio;

import es.cordoba.alertas.dto.ActualizacionUbicacionDTO;
import es.cordoba.alertas.dto.ConfiguracionUsuarioDTO;
import es.cordoba.alertas.dto.UsuarioDTO;
import es.cordoba.alertas.excepcion.RecursoNoEncontradoExcepcion;
import es.cordoba.alertas.excepcion.ValidacionExcepcion;
import es.cordoba.alertas.mapper.MapperUsuario;
import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.repositorio.RepositorioUsuario;
import es.cordoba.alertas.util.UtilidadesGeograficas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servicio para la gestión de usuarios y sus perfiles.
 * 
 * Proporciona operaciones para actualizar datos personales, configuración
 * de notificaciones, ubicación y preferencias del usuario.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ServicioUsuario {
    
    private final RepositorioUsuario repositorioUsuario;
    private final MapperUsuario mapperUsuario;
    
    /**
     * Obtiene el perfil completo de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Datos del usuario
     */
    @Transactional(readOnly = true)
    public UsuarioDTO obtenerPerfil(Long idUsuario) {
        log.info("Obteniendo perfil de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        return mapperUsuario.toDTO(usuario);
    }
    
    /**
     * Actualiza los datos personales de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param usuarioDTO Nuevos datos del usuario
     * @return Usuario actualizado
     */
    public UsuarioDTO actualizarPerfil(Long idUsuario, UsuarioDTO usuarioDTO) {
        log.info("Actualizando perfil de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        // Actualizar campos permitidos
        if (usuarioDTO.getNombre() != null && !usuarioDTO.getNombre().isBlank()) {
            usuario.setNombre(usuarioDTO.getNombre());
        }
        
        if (usuarioDTO.getApellidos() != null && !usuarioDTO.getApellidos().isBlank()) {
            usuario.setApellidos(usuarioDTO.getApellidos());
        }
        
        if (usuarioDTO.getTelefono() != null) {
            validarTelefono(usuarioDTO.getTelefono());
            usuario.setTelefono(usuarioDTO.getTelefono());
        }
        
        if (usuarioDTO.getMunicipio() != null) {
            usuario.setMunicipio(usuarioDTO.getMunicipio());
        }
        
        usuario = repositorioUsuario.save(usuario);
        
        log.info("Perfil actualizado exitosamente: Usuario ID {}", idUsuario);
        
        return mapperUsuario.toDTO(usuario);
    }
    
    /**
     * Actualiza la ubicación de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param ubicacion Nueva ubicación
     * @return Usuario actualizado
     */
    public UsuarioDTO actualizarUbicacion(Long idUsuario, ActualizacionUbicacionDTO ubicacion) {
        log.info("Actualizando ubicación de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        // Validar que la ubicación esté en Córdoba
        UtilidadesGeograficas.validarUbicacionCordoba(
                ubicacion.getLatitud(), ubicacion.getLongitud());
        
        usuario.setLatitud(BigDecimal.valueOf(ubicacion.getLatitud()));
        usuario.setLongitud(BigDecimal.valueOf(ubicacion.getLongitud()));
        
        if (ubicacion.getMunicipio() != null) {
            usuario.setMunicipio(ubicacion.getMunicipio());
        }
        
        if (ubicacion.getCompartirUbicacion() != null) {
            usuario.setUbicacionCompartida(ubicacion.getCompartirUbicacion());
        }
        
        usuario = repositorioUsuario.save(usuario);
        
        log.info("Ubicación actualizada: Usuario ID {}, Lat: {}, Lon: {}", 
                idUsuario, ubicacion.getLatitud(), ubicacion.getLongitud());
        
        return mapperUsuario.toDTO(usuario);
    }
    
    /**
     * Actualiza el token FCM de un usuario para notificaciones push.
     * 
     * @param idUsuario ID del usuario
     * @param tokenFcm Nuevo token FCM
     */
    public void actualizarTokenFCM(Long idUsuario, String tokenFcm) {
        log.info("Actualizando token FCM de usuario ID: {}", idUsuario);
        
        if (tokenFcm == null || tokenFcm.isBlank()) {
            throw new ValidacionExcepcion("El token FCM no puede estar vacío");
        }
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        usuario.setTokenFcm(tokenFcm);
        repositorioUsuario.save(usuario);
        
        log.info("Token FCM actualizado exitosamente: Usuario ID {}", idUsuario);
    }
    
    /**
     * Obtiene la configuración de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Configuración del usuario
     */
    @Transactional(readOnly = true)
    public ConfiguracionUsuarioDTO obtenerConfiguracion(Long idUsuario) {
        log.info("Obteniendo configuración de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        return ConfiguracionUsuarioDTO.builder()
                .notificacionesActivas(usuario.getNotificacionesActivas())
                .ubicacionCompartida(usuario.getUbicacionCompartida())
                .build();
    }
    
    /**
     * Actualiza la configuración de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param configuracion Nueva configuración
     * @return Configuración actualizada
     */
    public ConfiguracionUsuarioDTO actualizarConfiguracion(Long idUsuario, 
                                                           ConfiguracionUsuarioDTO configuracion) {
        log.info("Actualizando configuración de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        if (configuracion.getNotificacionesActivas() != null) {
            usuario.setNotificacionesActivas(configuracion.getNotificacionesActivas());
            log.info("Notificaciones {} para usuario ID: {}", 
                    configuracion.getNotificacionesActivas() ? "activadas" : "desactivadas",
                    idUsuario);
        }
        
        if (configuracion.getUbicacionCompartida() != null) {
            usuario.setUbicacionCompartida(configuracion.getUbicacionCompartida());
            log.info("Compartir ubicación {} para usuario ID: {}", 
                    configuracion.getUbicacionCompartida() ? "activado" : "desactivado",
                    idUsuario);
        }
        
        usuario = repositorioUsuario.save(usuario);
        
        return ConfiguracionUsuarioDTO.builder()
                .notificacionesActivas(usuario.getNotificacionesActivas())
                .ubicacionCompartida(usuario.getUbicacionCompartida())
                .build();
    }
    
    /**
     * Obtiene usuarios cercanos a una ubicación.
     * 
     * @param latitud Latitud
     * @param longitud Longitud
     * @param radioKm Radio de búsqueda en km
     * @return Lista de usuarios cercanos
     */
    @Transactional(readOnly = true)
    public List<UsuarioDTO> obtenerUsuariosCercanos(Double latitud, Double longitud, Integer radioKm) {
        log.info("Buscando usuarios cercanos a ({}, {}) en radio de {}km", 
                latitud, longitud, radioKm);
        
        UtilidadesGeograficas.validarUbicacionCordoba(latitud, longitud);
        
        List<Usuario> usuarios = repositorioUsuario.findUsuariosCercanosAZona(
                latitud, longitud, radioKm);
        
        log.debug("Se encontraron {} usuarios cercanos", usuarios.size());
        
        // Retornar sin datos sensibles
        return usuarios.stream()
                .map(mapperUsuario::toDTOSinDatosSensibles)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene usuarios de un municipio específico.
     * 
     * @param municipio Nombre del municipio
     * @return Lista de usuarios del municipio
     */
    @Transactional(readOnly = true)
    public List<UsuarioDTO> obtenerUsuariosPorMunicipio(String municipio) {
        log.info("Obteniendo usuarios del municipio: {}", municipio);
        
        List<Usuario> usuarios = repositorioUsuario.findByMunicipioAndActivoTrue(municipio);
        
        log.debug("Se encontraron {} usuarios en {}", usuarios.size(), municipio);
        
        return usuarios.stream()
                .map(mapperUsuario::toDTOSinDatosSensibles)
                .collect(Collectors.toList());
    }
    
    /**
     * Obtiene estadísticas de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Mapa con estadísticas
     */
    @Transactional(readOnly = true)
    public java.util.Map<String, Object> obtenerEstadisticasUsuario(Long idUsuario) {
        log.info("Obteniendo estadísticas de usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        // TODO: Calcular estadísticas reales desde otras tablas
        
        java.util.Map<String, Object> estadisticas = new java.util.HashMap<>();
        estadisticas.put("dias_registrado", 
                java.time.Duration.between(usuario.getFechaRegistro(), 
                        java.time.LocalDateTime.now()).toDays());
        estadisticas.put("notificaciones_activas", usuario.getNotificacionesActivas());
        estadisticas.put("ubicacion_configurada", usuario.tieneUbicacionValida());
        estadisticas.put("municipio", usuario.getMunicipio());
        
        return estadisticas;
    }
    
    /**
     * Elimina un usuario del sistema (baja lógica).
     * 
     * @param idUsuario ID del usuario
     */
    public void eliminarUsuario(Long idUsuario) {
        log.info("Eliminando usuario ID: {}", idUsuario);
        
        Usuario usuario = repositorioUsuario.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "Usuario no encontrado: " + idUsuario));
        
        // Baja lógica (desactivar en lugar de eliminar)
        usuario.setActivo(false);
        usuario.setNotificacionesActivas(false);
        usuario.setTokenFcm(null);
        repositorioUsuario.save(usuario);
        
        log.info("Usuario eliminado (baja lógica): ID {}", idUsuario);
    }
    
    /**
     * Valida el formato de un número de teléfono español.
     */
    private void validarTelefono(String telefono) {
        if (!telefono.matches("^(\\+34)?[6789]\\d{8}$")) {
            throw new ValidacionExcepcion("El teléfono debe ser un número español válido");
        }
    }
}
