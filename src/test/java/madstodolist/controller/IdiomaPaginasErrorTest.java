package madstodolist.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

// Páginas de error en inglés (cookie «idioma» = en). Como en PaginasErrorTest, con un servidor
// real, porque MockMvc no pasa por la resolución de las páginas de error.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class IdiomaPaginasErrorTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> pedirHtmlEnIngles(String url) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.TEXT_HTML));
        headers.add(HttpHeaders.COOKIE, "idioma=en");
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    @Test
    public void paginaNoAutorizadoEnIngles() {
        // WHEN
        // se pide sin estar logeado una página que lo requiere
        ResponseEntity<String> respuesta = pedirHtmlEnIngles("/equipos");

        // THEN
        // la página de error sale en inglés
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(respuesta.getBody())
                .contains("<html lang=\"en\">")
                .contains("<title>Access denied</title>")
                .contains("You do not have permission to see this page")
                .contains("Log in")
                .contains("Back to home");
    }

    @Test
    public void paginaNoEncontradoEnIngles() {
        // WHEN
        // se pide una dirección que no existe
        ResponseEntity<String> respuesta = pedirHtmlEnIngles("/no-existe");

        // THEN
        // la página de error sale en inglés
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(respuesta.getBody())
                .contains("<title>Page not found</title>")
                .contains("We could not find what you are looking for");
    }

    @Test
    public void paginaGenericaEnIngles() {
        // WHEN
        // se envía una petición con un identificador mal formado (400)
        ResponseEntity<String> respuesta = pedirHtmlEnIngles("/usuarios/abc/tareas");

        // THEN
        // la página genérica sale en inglés
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody())
                .contains("<title>Bad request</title>")
                .contains("We could not process your request");
    }
}
