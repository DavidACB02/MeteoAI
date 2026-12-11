package es.cordoba.alertas.controlador;

import es.cordoba.alertas.dto.*;
import es.cordoba.alertas.servicio.ServicioUsuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Controlador REST para gestión de usuarios.
 * 
 * Proporciona endpoints para actualizar perfil, configuración y ubicación.
 */
@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Usuarios", description = "Gestión de perfiles y configuración de usuarios")
@SecurityRequirement(name = "bearer-jwt")
public class ControladorUsuario {
    
    private final ServicioUsuario servicioUsuario;
    
    /**
     * Obtiene el perfil de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Perfil del usuario
     */
    @GetMapping("/perfil/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Obtener perfil de usuario",
        description = "Retorna los datos del perfil de un usuario",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Perfil obtenido exitosamente",
                content = @Content(schema = @Schema(implementation = UsuarioDTO.class))
            ),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<UsuarioDTO>> obtenerPerfil(
            @PathVariable Long idUsuario) {
        
        log.info("Obteniendo perfil de usuario ID: {}", idUsuario);
        
        UsuarioDTO usuario = servicioUsuario.obtenerPerfil(idUsuario);
        
        return ResponseEntity.ok(
            RespuestaDTO.<UsuarioDTO>builder()
                .exito(true)
                .mensaje("Perfil obtenido exitosamente")
                .datos(usuario)
                .build()
        );
    }
    
    /**
     * Actualiza el perfil de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param usuarioDTO Datos actualizados
     * @return Usuario actualizado
     */
    @PutMapping("/perfil/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Actualizar perfil",
        description = "Actualiza los datos personales de un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Perfil actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<UsuarioDTO>> actualizarPerfil(
            @PathVariable Long idUsuario,
            @Valid @RequestBody UsuarioDTO usuarioDTO) {
        
        log.info("Actualizando perfil de usuario ID: {}", idUsuario);
        
        UsuarioDTO usuarioActualizado = servicioUsuario.actualizarPerfil(idUsuario, usuarioDTO);
        
        return ResponseEntity.ok(
            RespuestaDTO.<UsuarioDTO>builder()
                .exito(true)
                .mensaje("Perfil actualizado exitosamente")
                .datos(usuarioActualizado)
                .build()
        );
    }
    
    /**
     * Actualiza la ubicación de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param ubicacion Nueva ubicación
     * @return Usuario actualizado
     */
    @PutMapping("/ubicacion/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Actualizar ubicación",
        description = "Actualiza la ubicación GPS de un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Ubicación actualizada"),
            @ApiResponse(responseCode = "400", description = "Ubicación inválida (fuera de Córdoba)"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<UsuarioDTO>> actualizarUbicacion(
            @PathVariable Long idUsuario,
            @Valid @RequestBody ActualizacionUbicacionDTO ubicacion) {
        
        log.info("Actualizando ubicación de usuario ID: {}", idUsuario);
        
        UsuarioDTO usuarioActualizado = servicioUsuario.actualizarUbicacion(idUsuario, ubicacion);
        
        return ResponseEntity.ok(
            RespuestaDTO.<UsuarioDTO>builder()
                .exito(true)
                .mensaje("Ubicación actualizada exitosamente")
                .datos(usuarioActualizado)
                .build()
        );
    }
    
    /**
     * Actualiza el token FCM de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param tokenDTO DTO con el token FCM
     * @return Confirmación
     */
    @PutMapping("/token-fcm/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Actualizar token FCM",
        description = "Actualiza el token de Firebase Cloud Messaging para notificaciones",
        responses = {
            @ApiResponse(responseCode = "200", description = "Token actualizado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> actualizarTokenFCM(
            @PathVariable Long idUsuario,
            @RequestBody Map<String, String> tokenDTO) {
        
        log.info("Actualizando token FCM de usuario ID: {}", idUsuario);
        
        String tokenFcm = tokenDTO.get("tokenFcm");
        servicioUsuario.actualizarTokenFCM(idUsuario, tokenFcm);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Token FCM actualizado exitosamente")
                .build()
        );
    }
    
    /**
     * Obtiene la configuración de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Configuración del usuario
     */
    @GetMapping("/configuracion/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Obtener configuración",
        description = "Retorna las preferencias de configuración de un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Configuración obtenida"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<ConfiguracionUsuarioDTO>> obtenerConfiguracion(
            @PathVariable Long idUsuario) {
        
        log.info("Obteniendo configuración de usuario ID: {}", idUsuario);
        
        ConfiguracionUsuarioDTO configuracion = servicioUsuario.obtenerConfiguracion(idUsuario);
        
        return ResponseEntity.ok(
            RespuestaDTO.<ConfiguracionUsuarioDTO>builder()
                .exito(true)
                .mensaje("Configuración obtenida exitosamente")
                .datos(configuracion)
                .build()
        );
    }
    
    /**
     * Actualiza la configuración de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param configuracion Nueva configuración
     * @return Configuración actualizada
     */
    @PutMapping("/configuracion/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Actualizar configuración",
        description = "Actualiza las preferencias de configuración de un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Configuración actualizada"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<ConfiguracionUsuarioDTO>> actualizarConfiguracion(
            @PathVariable Long idUsuario,
            @Valid @RequestBody ConfiguracionUsuarioDTO configuracion) {
        
        log.info("Actualizando configuración de usuario ID: {}", idUsuario);
        
        ConfiguracionUsuarioDTO configuracionActualizada = 
                servicioUsuario.actualizarConfiguracion(idUsuario, configuracion);
        
        return ResponseEntity.ok(
            RespuestaDTO.<ConfiguracionUsuarioDTO>builder()
                .exito(true)
                .mensaje("Configuración actualizada exitosamente")
                .datos(configuracionActualizada)
                .build()
        );
    }
    
    /**
     * Obtiene usuarios cercanos a una ubicación.
     * 
     * @param latitud Latitud
     * @param longitud Longitud
     * @param radioKm Radio de búsqueda
     * @return Lista de usuarios cercanos (sin datos sensibles)
     */
    @GetMapping("/cercanos")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Obtener usuarios cercanos",
        description = "Busca usuarios cerca de una ubicación (solo admin)",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuarios encontrados"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado")
        }
    )
    public ResponseEntity<RespuestaDTO<List<UsuarioDTO>>> obtenerUsuariosCercanos(
            @RequestParam Double latitud,
            @RequestParam Double longitud,
            @RequestParam(defaultValue = "10") Integer radioKm) {
        
        log.info("Buscando usuarios cercanos a ({}, {}) en {}km", latitud, longitud, radioKm);
        
        List<UsuarioDTO> usuarios = servicioUsuario.obtenerUsuariosCercanos(
                latitud, longitud, radioKm);
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<UsuarioDTO>>builder()
                .exito(true)
                .mensaje(String.format("Se encontraron %d usuarios", usuarios.size()))
                .datos(usuarios)
                .build()
        );
    }
    
    /**
     * Obtiene usuarios de un municipio.
     * 
     * @param municipio Nombre del municipio
     * @return Lista de usuarios del municipio
     */
    @GetMapping("/municipio/{municipio}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Obtener usuarios por municipio",
        description = "Busca usuarios de un municipio específico (solo admin)",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuarios encontrados"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado")
        }
    )
    public ResponseEntity<RespuestaDTO<List<UsuarioDTO>>> obtenerUsuariosPorMunicipio(
            @PathVariable String municipio) {
        
        log.info("Obteniendo usuarios del municipio: {}", municipio);
        
        List<UsuarioDTO> usuarios = servicioUsuario.obtenerUsuariosPorMunicipio(municipio);
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<UsuarioDTO>>builder()
                .exito(true)
                .mensaje(String.format("Se encontraron %d usuarios en %s", 
                        usuarios.size(), municipio))
                .datos(usuarios)
                .build()
        );
    }
    
    /**
     * Obtiene estadísticas de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Estadísticas del usuario
     */
    @GetMapping("/estadisticas/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Obtener estadísticas de usuario",
        description = "Retorna estadísticas de uso del sistema",
        responses = {
            @ApiResponse(responseCode = "200", description = "Estadísticas obtenidas"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<Map<String, Object>>> obtenerEstadisticas(
            @PathVariable Long idUsuario) {
        
        log.info("Obteniendo estadísticas de usuario ID: {}", idUsuario);
        
        Map<String, Object> estadisticas = servicioUsuario.obtenerEstadisticasUsuario(idUsuario);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Map<String, Object>>builder()
                .exito(true)
                .mensaje("Estadísticas obtenidas exitosamente")
                .datos(estadisticas)
                .build()
        );
    }
    
    /**
     * Elimina (desactiva) un usuario.
     * 
     * @param idUsuario ID del usuario
     * @return Confirmación
     */
    @DeleteMapping("/{idUsuario}")
    @PreAuthorize("hasRole('USER')")
    @Operation(
        summary = "Eliminar usuario",
        description = "Desactiva la cuenta de un usuario (baja lógica)",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuario eliminado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> eliminarUsuario(
            @PathVariable Long idUsuario) {
        
        log.info("Eliminando usuario ID: {}", idUsuario);
        
        servicioUsuario.eliminarUsuario(idUsuario);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Cuenta desactivada exitosamente")
                .build()
        );
    }
}
