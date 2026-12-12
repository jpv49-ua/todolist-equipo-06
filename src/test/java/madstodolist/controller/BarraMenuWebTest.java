package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class BarraMenuWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    // Moqueamos el managerUserSession para poder moquear el usuario logeado
    @MockBean
    private ManagerUserSession managerUserSession;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de una tarea suya
    Map<String, Long> addUsuarioTareaBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setNombre("Carlos Sánchez");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);

        TareaData tarea = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche");

        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuario.getId());
        ids.put("tareaId", tarea.getId());
        return ids;
    }

    @Test
    public void barraMenuUsuarioLogeadoContieneElementos() throws Exception {
        // GIVEN
        // Un usuario logeado
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // la barra de menú de la página acerca de contiene los enlaces a ToDoList y Tareas
        // y el desplegable del usuario con Cuenta y Cerrar sesión
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(allOf(
                        containsString("class=\"menu-lateral"),
                        containsString("href=\"/about\">ToDoList</a>"),
                        containsString("href=\"/usuarios/" + ids.get("usuarioId") + "/tareas\">Tareas</a>"),
                        containsString(">Carlos Sánchez</a>"),
                        containsString(">Cuenta</a>"),
                        containsString("href=\"/logout\">Cerrar sesión Carlos Sánchez</a>"),
                        not(containsString("href=\"/login\""))
                )));
    }

    @Test
    public void barraMenuUsuarioNoLogeadoMuestraLoginYRegistro() throws Exception {
        // GIVEN
        // Ningún usuario logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        // la barra de menú de la página acerca de contiene los enlaces a login y registro
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(allOf(
                        containsString("href=\"/login\">Login</a>"),
                        containsString("href=\"/registro\">Registro</a>"),
                        not(containsString("href=\"/logout\""))
                )));
    }

    @Test
    public void barraMenuUsuarioSinNombreMuestraEmail() throws Exception {
        // GIVEN
        // Un usuario logeado sin nombre
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("sin.nombre@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());

        // WHEN, THEN
        // el desplegable muestra su email
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(containsString("Cerrar sesión sin.nombre@ua")));
    }

    @Test
    public void barraMenuEnPaginasDeTareas() throws Exception {
        // GIVEN
        // Un usuario logeado con una tarea
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // las páginas de listado, nueva tarea y edición de tarea contienen la barra de menú
        String[] urls = {
                "/usuarios/" + ids.get("usuarioId") + "/tareas",
                "/usuarios/" + ids.get("usuarioId") + "/tareas/nueva",
                "/tareas/" + ids.get("tareaId") + "/editar"
        };
        for (String url : urls) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(allOf(
                            containsString("class=\"menu-lateral"),
                            containsString("href=\"/logout\">Cerrar sesión Carlos Sánchez</a>")
                    )));
        }
    }

    @Test
    public void loginYRegistroNoTienenBarraMenu() throws Exception {
        // GIVEN
        // Ningún usuario logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        // las páginas de login y registro no contienen la barra de menú
        this.mockMvc.perform(get("/login"))
                .andExpect(content().string(not(containsString("class=\"menu-lateral"))));
        this.mockMvc.perform(get("/registro"))
                .andExpect(content().string(not(containsString("class=\"menu-lateral"))));
    }

    //
    // Menú lateral (escritorio) y barra de pestañas inferior (móvil)
    //

    @Test
    public void menuLateralTieneEnlacesADestacadasEquiposYCategorias() throws Exception {
        // GIVEN
        // Un usuario logeado
        Map<String, Long> ids = addUsuarioTareaBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el menú lateral enlaza a sus tareas, a las destacadas, a los equipos y a sus categorías
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"menu-lateral",
                        "href=\"/usuarios/" + usuarioId + "/tareas\">Tareas</a>",
                        "href=\"/usuarios/" + usuarioId + "/tareas?destacadas=true&amp;vista=destacadas\">Destacadas</a>",
                        "href=\"/equipos\">Equipos</a>",
                        // «Volver» de las categorías lleva a la página en la que se pulsó (ver Volver)
                        "href=\"/usuarios/" + usuarioId + "/categorias?volver=/about\">Mis categorías</a>")));
    }

    @Test
    public void menuLateralMarcaLaSeccionActual() throws Exception {
        // GIVEN
        // Un usuario logeado
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // en la página de equipos el enlace a equipos está marcado como la página actual
        this.mockMvc.perform(get("/equipos"))
                .andExpect(content().string(
                        containsString("aria-current=\"page\" href=\"/equipos\">Equipos</a>")));
    }

    @Test
    public void barraInferiorConUsuarioLogeadoTieneLosEnlacesPrincipales() throws Exception {
        // GIVEN
        // Un usuario logeado
        Map<String, Long> ids = addUsuarioTareaBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la barra inferior (solo en móvil) tiene hoy, tareas, nueva tarea, equipos y cuenta
        // (categorías pasa al menú de usuario)
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"barra-inferior",
                        "href=\"/usuarios/" + usuarioId + "/hoy\"",
                        "href=\"/usuarios/" + usuarioId + "/tareas\"",
                        // vuelve a la página en la que se pulsó (ver Volver)
                        "href=\"/usuarios/" + usuarioId + "/tareas/nueva?volver=/usuarios/" + usuarioId + "/tareas\"",
                        "href=\"/equipos\"",
                        "href=\"/cuenta\"")));
    }

    @Test
    public void barraInferiorTieneElCalendarioDetrasDeLasTareas() throws Exception {
        Map<String, Long> ids = addUsuarioTareaBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // La barra inferior del móvil enlaza con el calendario, justo después de las tareas
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"barra-inferior",
                        "href=\"/usuarios/" + usuarioId + "/tareas\"",
                        "href=\"/usuarios/" + usuarioId + "/calendario\"",
                        "href=\"/equipos\"")));
    }

    @Test
    public void todasLasPaginasDeclaranElViewportParaMoviles() throws Exception {
        // Sin <meta name="viewport"> el móvil dibuja la página con ~980px de ancho y la reduce,
        // así que se ve la versión de escritorio en pequeño en vez de la versión para móvil
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        String[] urls = {"/login", "/registro", "/about", "/usuarios/" + ids.get("usuarioId") + "/tareas", "/equipos"};
        for (String url : urls) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(stringContainsInOrder(
                            "<head>",
                            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"",
                            "</head>")));
        }
    }

    @Test
    public void barraInferiorNoApareceSinUsuarioLogeado() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(not(containsString("class=\"barra-inferior"))));
    }

    //
    // Botón de modo claro / oscuro
    //

    @Test
    public void barraMenuConUsuarioLogeadoTieneBotonDeTemaAntesDelDesplegableDelUsuario() throws Exception {
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/tareas"))
                .andExpect(content().string(allOf(
                        stringContainsInOrder("class=\"menu-lateral", "id=\"boton-tema\"", "id=\"menuUsuario\""),
                        containsString("aria-label=\"Cambiar a modo oscuro\""))));
    }

    @Test
    public void barraMenuSinUsuarioLogeadoTieneBotonDeTema() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(
                        stringContainsInOrder("class=\"menu-lateral", "id=\"boton-tema\"", "href=\"/login\"")));
    }

    @Test
    public void loginYRegistroTienenBotonDeTemaAunqueNoTenganBarra() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        for (String url : new String[]{"/login", "/registro"}) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(containsString("id=\"boton-tema\"")));
        }
    }

    @Test
    public void todasLasPaginasAplicanElTemaGuardadoYCarganElScriptDelBoton() throws Exception {
        Map<String, Long> ids = addUsuarioTareaBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // El tema se aplica en el <head>, antes de pintar la página, para que no parpadee
        String[] urls = {"/login", "/registro", "/about", "/usuarios/" + ids.get("usuarioId") + "/tareas", "/equipos"};
        for (String url : urls) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(allOf(
                            stringContainsInOrder("<head>", "data-bs-theme", "</head>"),
                            matchesPattern("(?s).*src=\"/js/tema-[0-9a-f]{32}\\.js\".*"))));
        }
    }

    @Test
    public void losFicherosEstaticosLlevanUnHashDeSuContenidoEnLaUrl() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // Si un CSS o JS cambia, cambia su URL y el navegador no puede usar una copia vieja de su caché
        String html = this.mockMvc.perform(get("/login")).andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("href=\"/css/bootstrap\\.min-[0-9a-f]{32}\\.css\"");
        assertThat(html).containsPattern("href=\"/css/app-[0-9a-f]{32}\\.css\"");
        assertThat(html).containsPattern("src=\"/js/bootstrap\\.bundle\\.min-[0-9a-f]{32}\\.js\"");
        assertThat(html).doesNotContain("href=\"/css/bootstrap.min.css\"");

        // y la URL con hash sirve el fichero
        String css = html.replaceAll("(?s).*href=\"(/css/bootstrap\\.min-[0-9a-f]{32}\\.css)\".*", "$1");
        this.mockMvc.perform(get(css))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bootstrap  v5.3")));
    }

    @Test
    public void lasFuentesSeSirvenDesdeLaAplicacionConHash() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // El CSS propio enlaza las fuentes Inter y Space Grotesk servidas por la aplicación (sin Google Fonts),
        // también con hash en la URL
        String html = this.mockMvc.perform(get("/login")).andReturn().getResponse().getContentAsString();
        String urlCss = html.replaceAll("(?s).*href=\"(/css/app-[0-9a-f]{32}\\.css)\".*", "$1");
        String css = this.mockMvc.perform(get(urlCss)).andReturn().getResponse().getContentAsString();
        assertThat(css).containsPattern("inter-[0-9a-f]{32}\\.woff2");
        assertThat(css).containsPattern("space-grotesk-[0-9a-f]{32}\\.woff2");
        assertThat(html).doesNotContain("fonts.googleapis.com");

        this.mockMvc.perform(get("/fonts/inter.woff2")).andExpect(status().isOk());
        this.mockMvc.perform(get("/fonts/space-grotesk.woff2")).andExpect(status().isOk());
    }
}
