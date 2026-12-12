package madstodolist.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// static/js/interfaz.js: ayudas de la interfaz en todas las páginas (ver la contraseña, la fecha de
// fin no antes de la de inicio y los avisos de éxito que se cierran solos). MockMvc no ejecuta
// JavaScript: aquí se comprueba que las páginas lo cargan y que el fichero tiene cada ayuda;
// su comportamiento se prueba a mano en el navegador
@SpringBootTest
@AutoConfigureMockMvc
public class InterfazJsWebTest {

    @Autowired
    private MockMvc mockMvc;

    private String get200(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    public void lasPaginasCarganInterfazJs() throws Exception {
        // La URL lleva el hash del contenido para que el navegador no use una versión vieja
        String script = "(?s).*src=\"/js/interfaz(-[0-9a-f]+)?\\.js\".*";
        assertThat(get200("/login")).matches(script);
        assertThat(get200("/registro")).matches(script);
    }

    @Test
    public void interfazJsPermiteVerLaContrasena() throws Exception {
        assertThat(get200("/js/interfaz.js"))
                .contains("input[type=\"password\"]")
                .contains("js.password.mostrar").contains("js.password.ocultar")
                .contains("aria-pressed");
        // los textos del botón llegan a la página en su idioma (window.TEXTOS)
        assertThat(get200("/login"))
                .contains("'js.password.mostrar': \"Mostrar contrase")
                .contains("'js.password.ocultar': \"Ocultar contrase");
    }

    @Test
    public void interfazJsNoDejaLaFechaDeFinAntesDeLaDeInicio() throws Exception {
        assertThat(get200("/js/interfaz.js"))
                .contains("fechaInicio").contains("fechaFin")
                .contains("setCustomValidity");
    }

    // Los avisos de éxito se cierran solos; los de error, el de Deshacer y los que llevan un enlace o un botón, no
    @Test
    public void interfazJsCierraSoloLosAvisosDeExito() throws Exception {
        assertThat(get200("/js/interfaz.js"))
                .contains(".aviso-flotante")
                .contains("bootstrap.Alert.getOrCreateInstance");
    }

    // La X del aviso flotante lo cierra (el aviso no es un .alert, así que no basta data-bs-dismiss),
    // y si el aviso aparece justo debajo del ratón (p. ej., donde estaba la barra de acciones en lote)
    // no cuenta como «ratón encima»: solo espera si el ratón entra después de salir
    @Test
    public void interfazJsCierraElAvisoConLaXYNoEsperaSiApareceBajoElRaton() throws Exception {
        assertThat(get200("/js/interfaz.js"))
                .contains("[data-cerrar-aviso]")
                .contains("ratonMovido");
    }

    // Al salir de un formulario con cambios sin guardar, el navegador pregunta antes
    @Test
    public void interfazJsAvisaDeLosCambiosSinGuardar() throws Exception {
        assertThat(get200("/js/interfaz.js"))
                .contains("beforeunload")
                .contains("data-sin-aviso");
    }
}
