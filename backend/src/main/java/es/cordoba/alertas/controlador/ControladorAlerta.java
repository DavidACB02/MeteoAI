package es.cordoba.alertas.controlador;

import es.cordoba.alertas.dto.AlertaDTO;
import es.cordoba.alertas.dto.RespuestaDTO;
import es.cordoba.alertas.modelo.entidad.Alerta;
import es.cordoba.alertas.servicio.ServicioAlerta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de alertas de inundación.
 * 
 * Proporciona endpoints para consultar alertas activas, historial de alertas,
 * y confirmar lecturas por parte de los usuarios.
 */
@RestController
@RequestMapping("/alertas")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Alertas", description = "Gestión de alertas de inundación")
public class ControladorAlerta {
    
    private final ServicioAlerta servicioAlerta;
    
    /**
     * Obtiene todas las alertas activas en la provincia de Córdoba.
     * 
     * @return Lista de alertas activas
     */
    @GetMapping("/activas")
    @Operation(
        summary = "Obtener alertas activas",
        description = "Retorna todas las alertas vigentes en la provincia de Córdoba",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Alertas obtenidas exitosamente",
                content = @Content(schema = @Schema(implementation = AlertaDTO.class))
            )
        }
    )
    public ResponseEntity<RespuestaDTO<List<AlertaDTO>>> obtenerAlertasActivas() {
        log.info("Solicitud de alertas activas recibida");
        
        List<AlertaDTO> alertas = servicioAlerta.obtenerAlertasActivas();
        
        log.info("Retornando {} alertas activas", alertas.size());
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<AlertaDTO>>builder()
                .exito(true)
                .mensaje("Alertas activas obtenidas exitosamente")
                .datos(alertas)
                .build()
        );
    }
    
    /**
     * Obtiene las alertas activas para una zona específica.
     * 
     * @param idZona ID de la zona geográfica
     * @return Lista de alertas de la zona
     */
    @GetMapping("/zona/{idZona}")
    @Operation(
        summary = "Obtener alertas por zona",
        description = "Retorna las alertas vigentes para una zona específica",
        responses = {
            @ApiResponse(responseCode = "200", description = "Alertas obtenidas exitosamente"),
            @ApiResponse(responseCode = "404", description = "Zona no encontrada")
        }
    )
    public ResponseEntity<RespuestaDTO<List<AlertaDTO>>> obtenerAlertasPorZona(
            @Parameter(description = "ID de la zona", required = true)
            @PathVariable Integer idZona) {
        
        log.info("Solicitud de alertas para zona ID: {}", idZona);
        
        List<AlertaDTO> alertas = servicioAlerta.obtenerAlertasPorZona(idZona);
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<AlertaDTO>>builder()
                .exito(true)
                .mensaje("Alertas de la zona obtenidas exitosamente")
                .datos(alertas)
                .build()
        );
    }
    
    /**
     * Obtiene las alertas activas cerca de una ubicación geográfica.
     * 
     * @param latitud Latitud del usuario
     * @param longitud Longitud del usuario
     * @param radioKm Radio de búsqueda en kilómetros (opcional, por defecto 10)
     * @return Lista de alertas cercanas
     */
    @GetMapping("/cercanas")
    @Operation(
        summary = "Obtener alertas cercanas",
        description = "Retorna las alertas vigentes cerca de una ubicación específica",
        responses = {
            @ApiResponse(responseCode = "200", description = "Alertas cercanas obtenidas exitosamente"),
            @ApiResponse(responseCode = "400", description = "Parámetros de ubicación inválidos")
        }
    )
    public ResponseEntity<RespuestaDTO<List<AlertaDTO>>> obtenerAlertasCercanas(
            @Parameter(description = "Latitud (37.0 a 38.7)", required = true)
            @RequestParam Double latitud,
            
            @Parameter(description = "Longitud (-5.6 a -4.0)", required = true)
            @RequestParam Double longitud,
            
            @Parameter(description = "Radio de búsqueda en km")
            @RequestParam(defaultValue = "10") Integer radioKm) {
        
        log.info("Solicitud de alertas cercanas: lat={}, lon={}, radio={}km", 
                latitud, longitud, radioKm);
        
        List<AlertaDTO> alertas = servicioAlerta.obtenerAlertasCercanas(
            latitud, longitud, radioKm
        );
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<AlertaDTO>>builder()
                .exito(true)
                .mensaje(String.format("Se encontraron %d alertas en un radio de %d km", 
                        alertas.size(), radioKm))
                .datos(alertas)
                .build()
        );
    }
    
    /**
     * Obtiene el detalle de una alerta específica.
     * 
     * @param idAlerta ID de la alerta
     * @return Detalle de la alerta
     */
    @GetMapping("/{idAlerta}")
    @Operation(
        summary = "Obtener detalle de alerta",
        description = "Retorna la información completa de una alerta específica",
        responses = {
            @ApiResponse(responseCode = "200", description = "Alerta obtenida exitosamente"),
            @ApiResponse(responseCode = "404", description = "Alerta no encontrada")
        }
    )
    public ResponseEntity<RespuestaDTO<AlertaDTO>> obtenerAlertaPorId(
            @Parameter(description = "ID de la alerta", required = true)
            @PathVariable Long idAlerta) {
        
        log.info("Solicitud de detalle de alerta ID: {}", idAlerta);
        
        AlertaDTO alerta = servicioAlerta.obtenerAlertaPorId(idAlerta);
        
        return ResponseEntity.ok(
            RespuestaDTO.<AlertaDTO>builder()
                .exito(true)
                .mensaje("Alerta obtenida exitosamente")
                .datos(alerta)
                .build()
        );
    }
    
    /**
     * Obtiene el historial de alertas de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param limite Número máximo de alertas a retornar
     * @return Historial de alertas
     */
    @GetMapping("/historial/{idUsuario}")
    @SecurityRequirement(name = "bearer-jwt")
    @PreAuthorize("hasRole('USUARIO') and #idUsuario == authentication.principal.id")
    @Operation(
        summary = "Obtener historial de alertas de usuario",
        description = "Retorna el historial de alertas recibidas por un usuario",
        security = @SecurityRequirement(name = "bearer-jwt"),
        responses = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado")
        }
    )
    public ResponseEntity<RespuestaDTO<List<AlertaDTO>>> obtenerHistorialUsuario(
            @Parameter(description = "ID del usuario", required = true)
            @PathVariable Long idUsuario,
            
            @Parameter(description = "Número máximo de alertas")
            @RequestParam(defaultValue = "50") Integer limite) {
        
        log.info("Solicitud de historial para usuario ID: {}, límite: {}", idUsuario, limite);
        
        List<AlertaDTO> historial = servicioAlerta.obtenerHistorialUsuario(idUsuario, limite);
        
        return ResponseEntity.ok(
            RespuestaDTO.<List<AlertaDTO>>builder()
                .exito(true)
                .mensaje("Historial de alertas obtenido exitosamente")
                .datos(historial)
                .build()
        );
    }
    
    /**
     * Confirma la lectura de una alerta por parte de un usuario.
     * 
     * @param idAlerta ID de la alerta
     * @param idUsuario ID del usuario
     * @return Confirmación de lectura
     */
    @PostMapping("/{idAlerta}/confirmar-lectura")
    @SecurityRequirement(name = "bearer-jwt")
    @PreAuthorize("hasRole('USUARIO')")
    @Operation(
        summary = "Confirmar lectura de alerta",
        description = "Registra que un usuario ha leído una alerta",
        security = @SecurityRequirement(name = "bearer-jwt"),
        responses = {
            @ApiResponse(responseCode = "200", description = "Lectura confirmada exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "404", description = "Alerta no encontrada")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> confirmarLecturaAlerta(
            @Parameter(description = "ID de la alerta", required = true)
            @PathVariable Long idAlerta,
            
            @Parameter(description = "ID del usuario", required = true)
            @RequestParam Long idUsuario) {
        
        log.info("Confirmando lectura de alerta {} por usuario {}", idAlerta, idUsuario);
        
        servicioAlerta.confirmarLecturaAlerta(idAlerta, idUsuario);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Lectura de alerta confirmada exitosamente")
                .build()
        );
    }
    
    /**
     * Crear una nueva alerta (solo para administradores).
     * 
     * @param alertaDTO Datos de la alerta a crear
     * @return Alerta creada
     */
    @PostMapping
    @SecurityRequirement(name = "bearer-jwt")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Crear nueva alerta",
        description = "Crea y emite una nueva alerta de inundación (solo administradores)",
        security = @SecurityRequirement(name = "bearer-jwt"),
        responses = {
            @ApiResponse(responseCode = "201", description = "Alerta creada exitosamente"),
            @ApiResponse(responseCode = "400", description = "Datos de alerta inválidos"),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado")
        }
    )
    public ResponseEntity<RespuestaDTO<AlertaDTO>> crearAlerta(
            @Valid @RequestBody AlertaDTO alertaDTO) {
        
        log.info("Solicitud de creación de alerta: {}", alertaDTO);
        
        AlertaDTO alertaCreada = servicioAlerta.crearAlerta(alertaDTO);
        
        log.info("Alerta creada exitosamente con ID: {}", alertaCreada.getIdAlerta());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(
            RespuestaDTO.<AlertaDTO>builder()
                .exito(true)
                .mensaje("Alerta creada y emitida exitosamente")
                .datos(alertaCreada)
                .build()
        );
    }
    
    /**
     * Desactiva una alerta existente (solo para administradores).
     * 
     * @param idAlerta ID de la alerta a desactivar
     * @return Confirmación de desactivación
     */
    @PutMapping("/{idAlerta}/desactivar")
    @SecurityRequirement(name = "bearer-jwt")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Desactivar alerta",
        description = "Desactiva una alerta existente (solo administradores)",
        security = @SecurityRequirement(name = "bearer-jwt"),
        responses = {
            @ApiResponse(responseCode = "200", description = "Alerta desactivada exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado"),
            @ApiResponse(responseCode = "404", description = "Alerta no encontrada")
        }
    )
    public ResponseEntity<RespuestaDTO<Void>> desactivarAlerta(
            @Parameter(description = "ID de la alerta", required = true)
            @PathVariable Long idAlerta) {
        
        log.info("Solicitud de desactivación de alerta ID: {}", idAlerta);
        
        servicioAlerta.desactivarAlerta(idAlerta);
        
        log.info("Alerta {} desactivada exitosamente", idAlerta);
        
        return ResponseEntity.ok(
            RespuestaDTO.<Void>builder()
                .exito(true)
                .mensaje("Alerta desactivada exitosamente")
                .build()
        );
    }
    
    /**
     * Obtiene estadísticas de una alerta.
     * 
     * @param idAlerta ID de la alerta
     * @return Estadísticas de la alerta
     */
    @GetMapping("/{idAlerta}/estadisticas")
    @SecurityRequirement(name = "bearer-jwt")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Obtener estadísticas de alerta",
        description = "Retorna estadísticas de notificaciones y lecturas de una alerta",
        security = @SecurityRequirement(name = "bearer-jwt"),
        responses = {
            @ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado"),
            @ApiResponse(responseCode = "404", description = "Alerta no encontrada")
        }
    )
    public ResponseEntity<RespuestaDTO<Object>> obtenerEstadisticasAlerta(
            @Parameter(description = "ID de la alerta", required = true)
            @PathVariable Long idAlerta) {
        
        log.info("Solicitud de estadísticas para alerta ID: {}", idAlerta);
        
        var estadisticas = servicioAlerta.obtenerEstadisticasAlerta(idAlerta);
        
        return ResponseEntity.ok(
            RespuestaDTO.builder()
                .exito(true)
                .mensaje("Estadísticas obtenidas exitosamente")
                .datos(estadisticas)
                .build()
        );
    }
}
