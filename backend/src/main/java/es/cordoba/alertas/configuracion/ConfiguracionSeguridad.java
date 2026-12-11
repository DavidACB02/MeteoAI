package es.cordoba.alertas.configuracion;

import es.cordoba.alertas.seguridad.FiltroJWT;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuración de seguridad con Spring Security y JWT.
 * 
 * Define las reglas de autenticación, autorización y filtros
 * para proteger los endpoints de la API.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class ConfiguracionSeguridad {
    
    private final FiltroJWT filtroJWT;
    private final UserDetailsService userDetailsService;
    
    /**
     * Configura la cadena de filtros de seguridad.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        // Endpoints públicos (sin autenticación)
                        .requestMatchers(
                                "/autenticacion/**",
                                "/alertas/activas",
                                "/alertas/zona/**",
                                "/alertas/cercanas",
                                "/zonas/**",
                                "/documentacion/**",
                                "/gestion/health",
                                "/error"
                        ).permitAll()
                        
                        // Endpoints que requieren autenticación
                        .requestMatchers("/alertas/*/confirmar-lectura").authenticated()
                        .requestMatchers("/alertas/historial/**").authenticated()
                        .requestMatchers("/usuarios/perfil/**").authenticated()
                        .requestMatchers("/usuarios/configuracion/**").authenticated()
                        
                        // Endpoints solo para administradores
                        .requestMatchers("/alertas").hasRole("ADMIN")
                        .requestMatchers("/alertas/*/desactivar").hasRole("ADMIN")
                        .requestMatchers("/predicciones/generar/**").hasRole("ADMIN")
                        .requestMatchers("/predicciones/validar/**").hasRole("ADMIN")
                        .requestMatchers("/gestion/**").hasRole("ADMIN")
                        
                        // Todos los demás requieren autenticación
                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(filtroJWT, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
    
    /**
     * Configura el proveedor de autenticación.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }
    
    /**
     * Configura el gestor de autenticación.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) 
            throws Exception {
        return config.getAuthenticationManager();
    }
    
    /**
     * Configuración del codificador de contraseñas (BCrypt).
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
    
    /**
     * Configuración de CORS para permitir peticiones desde el cliente móvil.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("*")); // Permitir todos los orígenes
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}


// ============================================================================

package es.cordoba.alertas.seguridad;

import es.cordoba.alertas.repositorio.RepositorioUsuario;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * Servicio para cargar los detalles de usuario para Spring Security.
 */
@Service
@RequiredArgsConstructor
public class ServicioDetallesUsuario implements UserDetailsService {
    
    private final RepositorioUsuario repositorioUsuario;
    
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var usuario = repositorioUsuario.findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Usuario no encontrado: " + email));
        
        // Por simplicidad, todos los usuarios tienen rol USER
        // En producción, añadir lógica de roles desde BD
        var authorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_USER")
        );
        
        return User.builder()
                .username(usuario.getEmail())
                .password(usuario.getContrasenaHash())
                .authorities(authorities)
                .accountExpired(false)
                .accountLocked(!usuario.getActivo())
                .credentialsExpired(false)
                .disabled(!usuario.getActivo())
                .build();
    }
}


// ============================================================================

package es.cordoba.alertas.seguridad;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Proveedor de tokens JWT.
 * 
 * Gestiona la creación, validación y extracción de información
 * de los tokens JSON Web Token.
 */
@Component
@Slf4j
public class ProveedorTokenJWT {
    
    @Value("${seguridad.jwt.clave-secreta}")
    private String claveSecreta;
    
    @Value("${seguridad.jwt.tiempo-expiracion-ms}")
    private Long tiempoExpiracion;
    
    /**
     * Genera un token JWT para un usuario.
     */
    public String generarToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        return crearToken(claims, userDetails.getUsername());
    }
    
    /**
     * Genera un token JWT con claims adicionales.
     */
    public String generarToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        return crearToken(extraClaims, userDetails.getUsername());
    }
    
    /**
     * Extrae el nombre de usuario del token.
     */
    public String extraerNombreUsuario(String token) {
        return extraerClaim(token, Claims::getSubject);
    }
    
    /**
     * Extrae la fecha de expiración del token.
     */
    public Date extraerFechaExpiracion(String token) {
        return extraerClaim(token, Claims::getExpiration);
    }
    
    /**
     * Extrae un claim específico del token.
     */
    public <T> T extraerClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extraerTodosClaims(token);
        return claimsResolver.apply(claims);
    }
    
    /**
     * Valida si un token es válido para un usuario.
     */
    public Boolean validarToken(String token, UserDetails userDetails) {
        final String nombreUsuario = extraerNombreUsuario(token);
        return (nombreUsuario.equals(userDetails.getUsername()) && !esTokenExpirado(token));
    }
    
    /**
     * Verifica si un token ha expirado.
     */
    private Boolean esTokenExpirado(String token) {
        return extraerFechaExpiracion(token).before(new Date());
    }
    
    /**
     * Extrae todos los claims del token.
     */
    private Claims extraerTodosClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(obtenerClaveSecreta())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
    
    /**
     * Crea un nuevo token JWT.
     */
    private String crearToken(Map<String, Object> claims, String subject) {
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + tiempoExpiracion);
        
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(ahora)
                .setExpiration(expiracion)
                .signWith(obtenerClaveSecreta(), SignatureAlgorithm.HS256)
                .compact();
    }
    
    /**
     * Obtiene la clave secreta para firmar tokens.
     */
    private SecretKey obtenerClaveSecreta() {
        byte[] keyBytes = claveSecreta.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
    
    /**
     * Calcula la fecha de expiración de un token.
     */
    public Date calcularFechaExpiracion() {
        return new Date(System.currentTimeMillis() + tiempoExpiracion);
    }
}


// ============================================================================

package es.cordoba.alertas.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtro JWT para interceptar peticiones y validar tokens.
 * 
 * Extrae el token del header Authorization, lo valida y establece
 * la autenticación en el contexto de seguridad de Spring.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FiltroJWT extends OncePerRequestFilter {
    
    private final ProveedorTokenJWT proveedorTokenJWT;
    private final UserDetailsService userDetailsService;
    
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        
        final String authHeader = request.getHeader("Authorization");
        
        // Si no hay header o no empieza con "Bearer ", continuar
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        
        try {
            // Extraer token (quitar "Bearer ")
            final String jwt = authHeader.substring(7);
            final String userEmail = proveedorTokenJWT.extraerNombreUsuario(jwt);
            
            // Si el email existe y no hay autenticación previa
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = this.userDetailsService.loadUserByUsername(userEmail);
                
                // Validar token
                if (proveedorTokenJWT.validarToken(jwt, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken = 
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );
                    
                    authToken.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );
                    
                    // Establecer autenticación en el contexto
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    
                    log.debug("Usuario autenticado: {}", userEmail);
                }
            }
        } catch (Exception e) {
            log.error("Error al procesar token JWT: {}", e.getMessage());
        }
        
        filterChain.doFilter(request, response);
    }
}
