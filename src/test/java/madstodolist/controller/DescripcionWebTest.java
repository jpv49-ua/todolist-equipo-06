package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class DescripcionWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    // Moqueamos el managerUserSession para poder moquear el usuario logeado
    @MockBean
    private ManagerUserSession managerUserSession;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de su tarea, que tiene una descripción
    Map<String, Long> addUsuarioTareaDescripcionBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);

        TareaData tarea = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche");
        tareaService.guardaDescripcion(tarea.getId(), "Comprar jabón");

        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuario.getId());
        ids.put("tareaId", tarea.getId());
        return ids;
    }

    @Test
    public void detalleTareaMuestraDescripcionYFormulario() throws Exception {
        // GIVEN
        // Una tarea con descripción y su dueño logeado,

        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // la página de detalle, al editar la descripción, muestra el título, la descripción
        // y el formulario para modificarla.

        String url = "/tareas/" + ids.get("tareaId") + "?editar=descripcion";
        String urlAction = "action=\"/tareas/" + ids.get("tareaId") + "/descripcion\"";

        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Comprar jabón"),
                        containsString(urlAction)
                )));
    }

    @Test
    public void listadoTareasMuestraLaDescripcionJuntoALaTarea() throws Exception {
        // GIVEN
        // Una tarea con descripción y su dueño logeado,

        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // el listado de tareas muestra la columna de descripción con la descripción de la tarea.

        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("<th>Descripción</th>"),
                        containsString("Lavar coche"),
                        containsString("Comprar jabón")
                )));
    }

    @Test
    public void detalleTareaDeOtroUsuarioDevuelve401() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId") + 1);

        this.mockMvc.perform(get("/tareas/" + ids.get("tareaId")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void detalleTareaInexistenteDevuelve404() throws Exception {
        this.mockMvc.perform(get("/tareas/1000"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void postDescripcionSustituyeLaDescripcionAnterior() throws Exception {
        // GIVEN
        // Una tarea con descripción y su dueño logeado,

        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // al enviar un nueva descripción se redirige al listado de tareas,

        String urlPost = "/tareas/" + ids.get("tareaId") + "/descripcion";
        String urlRedirect = "/usuarios/" + ids.get("usuarioId") + "/tareas";

        this.mockMvc.perform(post(urlPost)
                        .param("descripcion", "Ir al túnel de lavado"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // y el listado muestra el nueva descripción en lugar del anterior.

        this.mockMvc.perform(get(urlRedirect))
                .andExpect(content().string(allOf(
                        containsString("Ir al túnel de lavado"),
                        not(containsString("Comprar jabón"))
                )));
    }

    @Test
    public void postDescripcionVaciaVuelveAlDetalleSinCambiarLaDescripcion() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/descripcion")
                        .param("descripcion", "   "))
                // se queda en el detalle, con el error
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("La descripción no puede estar vacía")));

        assertThat(tareaService.findById(ids.get("tareaId")).getDescripcion()).isEqualTo("Comprar jabón");
    }

    @Test
    public void listadoMuestraBotonesDeLaDescripcionSoloSiHayDescripcion() throws Exception {
        // GIVEN
        // Un usuario con una tarea con descripción y otra sin descripción,

        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        TareaData sinDescripcion = tareaService.nuevaTareaUsuario(ids.get("usuarioId"), "Renovar DNI");
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // el listado tiene el botón para borrar la descripción de la primera
        // y el botón para añadir descripción en la segunda.

        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/tareas"))
                .andExpect(content().string(allOf(
                        // Thymeleaf escapa las comillas simples del onclick como &#39;
                        containsString("del(&#39;/tareas/" + ids.get("tareaId") + "/descripcion&#39;"),
                        not(containsString("del(&#39;/tareas/" + sinDescripcion.getId() + "/descripcion&#39;")),
                        containsString("añadir descripción")
                )));
    }

    @Test
    public void postDescripcionDeOtroUsuarioDevuelve401() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId") + 1);

        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/descripcion")
                        .param("descripcion", "Descripción ajena"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void deleteDescripcionDevuelveOKyBorraDescripcion() throws Exception {
        // GIVEN
        // Una tarea con descripción y su dueño logeado,

        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // la petición DELETE dla descripción devuelve OK,

        this.mockMvc.perform(delete("/tareas/" + ids.get("tareaId") + "/descripcion"))
                .andExpect(status().isOk());

        // y la tarea sigue existiendo pero sin descripción.

        TareaData tarea = tareaService.findById(ids.get("tareaId"));
        assertThat(tarea).isNotNull();
        assertThat(tarea.getDescripcion()).isNull();
    }

    @Test
    public void deleteDescripcionDeOtroUsuarioDevuelve401() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId") + 1);

        this.mockMvc.perform(delete("/tareas/" + ids.get("tareaId") + "/descripcion"))
                .andExpect(status().isUnauthorized());
    }

    // Antes era un comentario de 255 caracteres como máximo; ahora es el texto largo
    // de la tarea, como el cuerpo de una issue de GitHub
    @Test
    public void laDescripcionPuedeSerLarga() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));
        String larga = "Paso a seguir. ".repeat(100).trim();

        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/descripcion")
                        .param("descripcion", larga))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.findById(ids.get("tareaId")).getDescripcion()).isEqualTo(larga);
    }

    @Test
    public void detalleTareaMuestraLaDescripcionEnMarkdown() throws Exception {
        // GIVEN una tarea cuya descripción tiene Markdown
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        tareaService.guardaDescripcion(ids.get("tareaId"), "Usar **jabón neutro**\n\n- Ruedas\n- Cristales");
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN el detalle la muestra convertida a HTML
        this.mockMvc.perform(get("/tareas/" + ids.get("tareaId")))
                .andExpect(content().string(allOf(
                        containsString("<strong>jabón neutro</strong>"),
                        containsString("<li>Ruedas</li>"),
                        containsString("<li>Cristales</li>")
                )));
    }

    @Test
    public void detalleTareaNoMeteEnLaPaginaElHtmlDeLaDescripcion() throws Exception {
        // GIVEN una descripción con HTML (por ejemplo, copiada de una issue de GitHub)
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        tareaService.guardaDescripcion(ids.get("tareaId"), "Hola <script>alert('x')</script> <b>adiós</b>");
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN el HTML se muestra como texto
        this.mockMvc.perform(get("/tareas/" + ids.get("tareaId")))
                .andExpect(content().string(allOf(
                        not(containsString("<script>alert")),
                        not(containsString("<b>adiós</b>")),
                        containsString("&lt;b&gt;adiós&lt;/b&gt;")
                )));
    }

    @Test
    public void listadoMuestraSoloLaPrimeraLineaDeLaDescripcionEnTextoPlano() throws Exception {
        // GIVEN una descripción de varias líneas con Markdown
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        tareaService.guardaDescripcion(ids.get("tareaId"), "## Usar **jabón**\nSegunda línea oculta");
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN el listado muestra solo la primera línea, sin marcas de Markdown
        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("Usar jabón…"),
                        not(containsString("Segunda línea oculta")),
                        not(containsString("**jabón**"))
                )));
    }

    // La descripción también se escribe al crear y al editar la tarea

    @Test
    public void nuevaTareaPersonalGuardaLaDescripcion() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/tareas/nueva"))
                .andExpect(content().string(containsString("name=\"descripcion\"")));

        this.mockMvc.perform(post("/usuarios/" + ids.get("usuarioId") + "/tareas/nueva")
                        .param("titulo", "Renovar DNI")
                        .param("descripcion", "Pedir cita previa"))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.allTareasUsuario(ids.get("usuarioId"))).anySatisfy(t -> {
            assertThat(t.getTitulo()).isEqualTo("Renovar DNI");
            assertThat(t.getDescripcion()).isEqualTo("Pedir cita previa");
        });
    }

    @Test
    public void editarTareaPersonalMuestraCambiaYQuitaLaDescripcion() throws Exception {
        Map<String, Long> ids = addUsuarioTareaDescripcionBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));
        String url = "/tareas/" + ids.get("tareaId") + "/editar";

        // El formulario muestra la descripción actual (dentro del textarea, Thymeleaf
        // escribe la «ó» como &oacute;)
        this.mockMvc.perform(get(url))
                .andExpect(content().string(containsString("Comprar jab&oacute;n")));

        // Se cambia
        this.mockMvc.perform(post(url).param("titulo", "Lavar coche").param("descripcion", "Con agua fría"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(ids.get("tareaId")).getDescripcion()).isEqualTo("Con agua fría");

        // Y vacía, se quita
        this.mockMvc.perform(post(url).param("titulo", "Lavar coche").param("descripcion", "  "))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(ids.get("tareaId")).getDescripcion()).isNull();
    }

    @Test
    public void tareaDeEquipoGuardaYEditaLaDescripcion() throws Exception {
        Long usuarioId = addUsuarioTareaDescripcionBD().get("usuarioId");
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(content().string(containsString("name=\"descripcion\"")));

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Crear la API")
                        .param("descripcion", "Con **Spring**"))
                .andExpect(status().is3xxRedirection());
        Long tareaId = tareaService.allTareasEquipo(equipoId).get(0).getId();
        assertThat(tareaService.findById(tareaId).getDescripcion()).isEqualTo("Con **Spring**");

        String url = "/equipos/" + equipoId + "/tareas/" + tareaId + "/editar";
        this.mockMvc.perform(get(url))
                .andExpect(content().string(containsString("Con **Spring**")));
        this.mockMvc.perform(post(url).param("titulo", "Crear la API").param("descripcion", "Con Spring Boot"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getDescripcion()).isEqualTo("Con Spring Boot");
    }
}
