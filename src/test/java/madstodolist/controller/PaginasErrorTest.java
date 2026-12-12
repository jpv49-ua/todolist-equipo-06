package madstodolist.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

// Usamos un servidor real porque MockMvc no pasa por la resolución
// de las páginas de error (templates/error)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class PaginasErrorTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> pedirHtml(HttpMethod metodo, String url) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.TEXT_HTML));
        return restTemplate.exchange(url, metodo, new HttpEntity<>(headers), String.class);
    }

    @Test
    public void paginaNoAutorizadoExplicaQueFaltanPermisosSinMostrarElCodigo() {
        // GIVEN
        // Ningún usuario logeado

        // WHEN
        // se pide una página que requiere estar logeado
        ResponseEntity<String> respuesta = pedirHtml(HttpMethod.GET, "/equipos");

        // THEN
        // se devuelve 401 con una página que explica el problema sin mostrar el código
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(textoVisible(respuesta.getBody()))
                .contains("No tienes permiso para ver esta página")
                .contains("Iniciar sesión")
                .doesNotContain("401");
    }

    @Test
    public void paginaNoEncontradoExplicaQueNoExisteSinMostrarElCodigo() {
        // WHEN
        // se pide una dirección que no existe
        ResponseEntity<String> respuesta = pedirHtml(HttpMethod.GET, "/no-existe");

        // THEN
        // se devuelve 404 con una página que explica el problema sin mostrar el código
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(textoVisible(respuesta.getBody()))
                .contains("No hemos encontrado lo que buscas")
                .doesNotContain("404");
    }

    @Test
    public void paginaGenericaParaOtrosErroresDelCliente() {
        // WHEN
        // se envía una petición con un método no permitido (405)
        // y otra con un identificador mal formado (400)
        ResponseEntity<String> metodoNoPermitido = pedirHtml(HttpMethod.GET, "/equipos/1/salir");
        ResponseEntity<String> peticionIncorrecta = pedirHtml(HttpMethod.GET, "/usuarios/abc/tareas");

        // THEN
        // ambas muestran la página genérica sin mostrar el código
        assertThat(metodoNoPermitido.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(peticionIncorrecta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        for (ResponseEntity<String> respuesta : new ResponseEntity[]{metodoNoPermitido, peticionIncorrecta}) {
            assertThat(textoVisible(respuesta.getBody()))
                    .contains("No hemos podido procesar tu petición")
                    .doesNotContain("405")
                    .doesNotContain("400");
        }
    }

    // Una dirección que falla, solo para este test. No lleva @Controller para que el escaneo de
    // componentes no la añada a los demás tests: basta @RequestMapping en la clase y declararla como bean
    @TestConfiguration
    static class ConFallo {
        @Bean
        Fallo fallo() {
            return new Fallo();
        }
    }

    @RequestMapping("/prueba-error")
    static class Fallo {
        @GetMapping("/500")
        public String falla() {
            throw new IllegalStateException("Detalle interno que no se debe ver");
        }
    }

    @Test
    public void paginaDeErrorDelServidorSinDetallesInternos() {
        // WHEN
        // una página falla en el servidor (500)
        ResponseEntity<String> respuesta = pedirHtml(HttpMethod.GET, "/prueba-error/500");

        // THEN
        // sale una página de la app, no la «Whitelabel Error Page», sin el código ni el detalle del fallo
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(textoVisible(respuesta.getBody()))
                .contains("Algo ha ido mal")
                .contains("Volver al inicio")
                .doesNotContain("Whitelabel")
                .doesNotContain("Detalle interno")
                .doesNotContain("500");
    }

    // El texto de la página sin las etiquetas: los códigos no pueden salir en lo que se lee, pero sí
    // pueden aparecer por casualidad en atributos (el hash de un CSS o el jsessionid de un enlace)
    private static String textoVisible(String html) {
        return html == null ? "" : html.replaceAll("(?s)<[^>]*>", " ");
    }
}
