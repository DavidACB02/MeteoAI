package es.cordoba.alertas;

import es.cordoba.alertas.modelo.entidad.Usuario;
import es.cordoba.alertas.modelo.enumeracion.RolUsuario;
import es.cordoba.alertas.seguridad.ServicioJWT;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests del servicio JWT.
 *
 * @author David Alberto Cruz Barranco
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Tests del servicio JWT")
class ServicioJWTTest {

    @Autowired
    private ServicioJWT servicioJWT;

    private Usuario usuarioTest;

    @BeforeEach
    void preparar() {
        usuarioTest = Usuario.builder()
                .idUsuario(1L)
                .email("test@cordoba.local")
                .nombre("Test")
                .apellidos("User")
                .rol(RolUsuario.USUARIO)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Generación y parseo correcto de token")
    void generarYParsearToken() {
        String token = servicioJWT.generarToken(usuarioTest);

        assertThat(token).isNotBlank();
        assertThat(token.split("\\.")).hasSize(3); // header.payload.signature
        assertThat(servicioJWT.esValido(token)).isTrue();
        assertThat(servicioJWT.extraerIdUsuario(token)).isEqualTo(1L);
        assertThat(servicioJWT.extraerEmail(token)).isEqualTo("test@cordoba.local");
    }

    @Test
    @DisplayName("Token con firma inválida es rechazado")
    void tokenInvalidoEsRechazado() {
        String tokenInvalido = "eyJhbGciOiJIUzI1NiJ9.MANIPULADO.MANIPULADO";
        assertThat(servicioJWT.esValido(tokenInvalido)).isFalse();
    }

    @Test
    @DisplayName("Token vacío o nulo se rechaza sin lanzar excepción")
    void tokenVacioRechazado() {
        assertThat(servicioJWT.esValido(null)).isFalse();
        assertThat(servicioJWT.esValido("")).isFalse();
        assertThat(servicioJWT.esValido("   ")).isFalse();
    }

    @Test
    @DisplayName("El rol se incluye en el token y se puede extraer")
    void rolEnToken() {
        usuarioTest.setRol(RolUsuario.ADMIN);
        String token = servicioJWT.generarToken(usuarioTest);

        assertThat(servicioJWT.extraerRol(token)).isEqualTo("ADMIN");
    }
}
