package es.cordoba.alertas;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Clase principal de la aplicación Spring Boot.
 * 
 * Sistema de Alertas Tempranas de Inundaciones para la provincia de Córdoba.
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 */
@SpringBootApplication
@EnableScheduling
@EnableAsync
@Slf4j
public class AplicacionAlertasCordoba {
    
    /**
     * Método principal que inicia la aplicación.
     * 
     * @param args Argumentos de línea de comandos
     */
    public static void main(String[] args) {
        // Iniciar aplicación Spring Boot
        ConfigurableApplicationContext context = SpringApplication.run(
                AplicacionAlertasCordoba.class, args);
        
        // Mostrar información de inicio
        mostrarInformacionInicio(context);
    }
    
    /**
     * Muestra información detallada sobre el inicio de la aplicación.
     * 
     * @param context Contexto de la aplicación
     */
    private static void mostrarInformacionInicio(ConfigurableApplicationContext context) {
        Environment env = context.getEnvironment();
        String protocolo = "http";
        if (env.getProperty("server.ssl.key-store") != null) {
            protocolo = "https";
        }
        
        String puerto = env.getProperty("server.port");
        String contextPath = env.getProperty("server.servlet.context-path");
        if (contextPath == null) {
            contextPath = "";
        }
        
        String hostAddress = "localhost";
        try {
            hostAddress = InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException e) {
            log.warn("No se pudo determinar la dirección IP del host");
        }
        
        log.info("\n----------------------------------------------------------\n\t" +
                "Aplicación '{}' ejecutándose!\n\t" +
                "Perfil(es): \t{}\n\t" +
                "Acceso Local: \t{}://localhost:{}{}\n\t" +
                "Acceso Externo: \t{}://{}:{}{}\n\t" +
                "Swagger UI: \t{}://localhost:{}{}/swagger-ui.html\n\t" +
                "API Docs: \t{}://localhost:{}{}/v3/api-docs\n" +
                "----------------------------------------------------------",
                env.getProperty("spring.application.name"),
                env.getActiveProfiles().length == 0 ? 
                        env.getDefaultProfiles() : env.getActiveProfiles(),
                protocolo,
                puerto,
                contextPath,
                protocolo,
                hostAddress,
                puerto,
                contextPath,
                protocolo,
                puerto,
                contextPath,
                protocolo,
                puerto,
                contextPath
        );
        
        log.info("Sistema de Alertas de Inundaciones - Córdoba iniciado correctamente");
        log.info("Versión: 1.0.0");
        log.info("Ámbito geográfico: Provincia de Córdoba, España");
        log.info("Modelo IA: Random Forest activo");
        log.info("Integraciones: AEMET, SAIH Guadalquivir");
    }
}


// ============================================================================

package es.cordoba.alertas.configuracion;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuración de Swagger/OpenAPI para documentación de la API REST.
 */
@Configuration
public class ConfiguracionSwagger {
    
    @Value("${spring.application.name}")
    private String nombreAplicacion;
    
    @Value("${spring.application.version}")
    private String versionAplicacion;
    
    @Value("${server.servlet.context-path:}")
    private String contextPath;
    
    /**
     * Configura la documentación OpenAPI.
     * 
     * @return Configuración de OpenAPI
     */
    @Bean
    public OpenAPI configuracionOpenAPI() {
        final String nombreEsquemaSeguridad = "bearer-jwt";
        
        return new OpenAPI()
                .info(informacionAPI())
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080" + contextPath)
                                .description("Servidor de desarrollo"),
                        new Server()
                                .url("https://api.alertas-cordoba.es" + contextPath)
                                .description("Servidor de producción")
                ))
                .addSecurityItem(new SecurityRequirement()
                        .addList(nombreEsquemaSeguridad))
                .components(new Components()
                        .addSecuritySchemes(nombreEsquemaSeguridad,
                                new SecurityScheme()
                                        .name(nombreEsquemaSeguridad)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Autenticación mediante token JWT. " +
                                                "Obtén tu token desde el endpoint /autenticacion/login")
                        )
                );
    }
    
    /**
     * Información general de la API.
     * 
     * @return Información de la API
     */
    private Info informacionAPI() {
        return new Info()
                .title("Sistema de Alertas de Inundaciones - Córdoba")
                .description("""
                        API REST para el Sistema de Alertas Tempranas de Inundaciones 
                        en la provincia de Córdoba, España.
                        
                        ## Funcionalidades principales:
                        
                        * **Alertas**: Gestión de alertas de inundación en tiempo real
                        * **Predicciones**: Predicciones de riesgo mediante IA (Random Forest)
                        * **Usuarios**: Gestión de perfiles y configuración
                        * **Zonas**: Información de zonas de riesgo
                        * **Integraciones**: AEMET (meteorología) y SAIH (hidrología)
                        
                        ## Autenticación:
                        
                        La API utiliza tokens JWT para autenticación. Para obtener un token:
                        
                        1. Regístrate en `/autenticacion/registro`
                        2. Inicia sesión en `/autenticacion/login`
                        3. Usa el token en el header: `Authorization: Bearer {token}`
                        
                        ## Ámbito geográfico:
                        
                        El sistema opera únicamente en la provincia de Córdoba:
                        - Latitud: 37.0° - 38.7°
                        - Longitud: -5.6° - -4.0°
                        
                        ## Niveles de riesgo:
                        
                        * **Verde**: Sin riesgo
                        * **Amarillo**: Riesgo bajo
                        * **Naranja**: Riesgo importante
                        * **Rojo**: Riesgo extremo
                        """)
                .version(versionAplicacion)
                .contact(new Contact()
                        .name("Sistema de Alertas Córdoba")
                        .email("contacto@alertas-cordoba.es")
                        .url("https://alertas-cordoba.es"))
                .license(new License()
                        .name("MIT License")
                        .url("https://opensource.org/licenses/MIT"));
    }
}


// ============================================================================

package es.cordoba.alertas.configuracion;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;

/**
 * Configuración de Firebase para notificaciones push.
 */
@Configuration
@Slf4j
public class ConfiguracionFirebase {
    
    @Value("${firebase.config.ruta}")
    private String rutaConfiguracion;
    
    @Value("${firebase.proyecto.url}")
    private String urlProyecto;
    
    /**
     * Inicializa Firebase Admin SDK.
     * 
     * @return Instancia de FirebaseApp
     * @throws IOException Si hay error al leer el archivo de configuración
     */
    @Bean
    public FirebaseApp inicializarFirebase() throws IOException {
        try {
            // Verificar si ya está inicializado
            if (!FirebaseApp.getApps().isEmpty()) {
                log.info("Firebase ya está inicializado");
                return FirebaseApp.getInstance();
            }
            
            // Cargar credenciales desde archivo
            FileInputStream serviceAccount = new FileInputStream(rutaConfiguracion);
            
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .setDatabaseUrl(urlProyecto)
                    .build();
            
            FirebaseApp app = FirebaseApp.initializeApp(options);
            
            log.info("Firebase Admin SDK inicializado correctamente");
            log.info("Proyecto: {}", urlProyecto);
            
            return app;
            
        } catch (IOException e) {
            log.error("Error al inicializar Firebase: {}", e.getMessage());
            throw e;
        }
    }
}


// ============================================================================

package es.cordoba.alertas.configuracion;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;
import java.util.List;

/**
 * Configuración de CORS (Cross-Origin Resource Sharing).
 * 
 * Permite que la aplicación móvil Android acceda a la API REST.
 */
@Configuration
public class ConfiguracionCORS {
    
    /**
     * Configura el filtro CORS.
     * 
     * @return Filtro CORS configurado
     */
    @Bean
    public CorsFilter filtroCors() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration config = new CorsConfiguration();
        
        // Permitir credenciales
        config.setAllowCredentials(true);
        
        // Orígenes permitidos (en producción, especificar dominios concretos)
        config.setAllowedOriginPatterns(List.of("*"));
        
        // Headers permitidos
        config.setAllowedHeaders(Arrays.asList(
                "Origin",
                "Content-Type",
                "Accept",
                "Authorization",
                "Access-Control-Allow-Origin",
                "Access-Control-Request-Method",
                "Access-Control-Request-Headers"
        ));
        
        // Headers expuestos
        config.setExposedHeaders(Arrays.asList(
                "Access-Control-Allow-Origin",
                "Access-Control-Allow-Credentials",
                "Authorization"
        ));
        
        // Métodos HTTP permitidos
        config.setAllowedMethods(Arrays.asList(
                "GET",
                "POST",
                "PUT",
                "DELETE",
                "OPTIONS",
                "PATCH"
        ));
        
        // Duración máxima del caché de preflight
        config.setMaxAge(3600L);
        
        source.registerCorsConfiguration("/**", config);
        
        return new CorsFilter(source);
    }
}


// ============================================================================

package es.cordoba.alertas.configuracion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configuración de WebClient para llamadas a APIs externas.
 */
@Configuration
public class ConfiguracionWebClient {
    
    @Value("${apis.aemet.url-base}")
    private String urlBaseAEMET;
    
    @Value("${apis.saih.url-base}")
    private String urlBaseSAIH;
    
    /**
     * WebClient para AEMET.
     */
    @Bean(name = "webClientAEMET")
    public WebClient.Builder webClientAEMET() {
        return WebClient.builder()
                .baseUrl(urlBaseAEMET)
                .defaultHeader("Accept", "application/json");
    }
    
    /**
     * WebClient para SAIH.
     */
    @Bean(name = "webClientSAIH")
    public WebClient.Builder webClientSAIH() {
        return WebClient.builder()
                .baseUrl(urlBaseSAIH)
                .defaultHeader("Accept", "application/json");
    }
    
    /**
     * WebClient genérico.
     */
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
