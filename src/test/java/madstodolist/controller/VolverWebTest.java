package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Volver a la pantalla de origen: los enlaces a un formulario llevan volver=<página actual>,
// el formulario lo guarda (campo oculto y Cancelar/Volver) y al guardar se vuelve ahí.
// Con un volver de fuera de la aplicación se va al destino de siempre.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VolverWebTest {

    private static final String DE_FUERA = "https://malo.com/equipos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private madstodolist.service.RolEquipoService rolEquipoService;

    @Autowired
    private madstodolist.service.SolicitudEquipoService solicitudEquipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    // Ana (logeada) en el equipo Proyecto, con una tarea de equipo y otra personal
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long tareaEquipo, tareaPersonal;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            tareaEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
            tareaPersonal = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
            // Con fechas de hoy, para que salgan en los calendarios
            java.time.LocalDate hoy = java.time.LocalDate.now();
            tareaService.asignaFechas(tareaEquipo, hoy, hoy);
            tareaService.asignaFechas(tareaPersonal, hoy, hoy);
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }

        String html(String url) throws Exception {
            return mockMvc.perform(get(url)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
        }

        // Un formulario abierto con volver
        String html(String url, String volver) throws Exception {
            return mockMvc.perform(get(url).param("volver", volver)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
        }
    }

    // El HTML de un formulario abierto con volver lo guarda en un campo oculto y en su Volver/Cancelar
    private static void assertGuardaVolver(String html, String volver) {
        String escapado = volver.replace("&", "&amp;");
        assertThat(html).contains("name=\"volver\" value=\"" + escapado + "\"")
                .contains("href=\"" + escapado + "\"");
    }

    // ---------- A. Formularios de tareas ----------

    @Test
    public void lasVistasDelEquipoAbrenLosFormulariosDeTareaConVolver() throws Exception {
        Escenario e = new Escenario();
        String estados = "/equipos/" + e.equipo + "/estados";

        String html = e.html(estados + "?responsable=" + e.ana + "&destacadas=false");
        assertThat(html)
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=" + estados)
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=" + estados);
        assertThat(e.html("/equipos/" + e.equipo + "/reparto"))
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=/equipos/" + e.equipo + "/reparto");
        assertThat(e.html("/equipos/" + e.equipo + "/cronograma"))
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=/equipos/" + e.equipo + "/cronograma");
        assertThat(e.html("/equipos/" + e.equipo))
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=/equipos/" + e.equipo);
        assertThat(e.html("/equipos/" + e.equipo + "/calendario"))
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=/equipos/" + e.equipo + "/calendario");
    }

    @Test
    public void editarUnaTareaDeEquipoVuelveDondeSeAbrio() throws Exception {
        Escenario e = new Escenario();
        String volver = "/equipos/" + e.equipo + "/estados?hito=7&destacadas=true";
        String url = "/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar";

        assertGuardaVolver(e.html(url, volver), volver);

        mockMvc.perform(post(url).param("titulo", "Crear la API REST").param("volver", volver))
                .andExpect(redirectedUrl(volver));
        // Sin volver, o con uno de fuera, al equipo como siempre
        mockMvc.perform(post(url).param("titulo", "Crear la API REST").param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
        mockMvc.perform(post(url).param("titulo", "Crear la API REST"))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
    }

    @Test
    public void crearUnaTareaDeEquipoVuelveDondeSeAbrio() throws Exception {
        Escenario e = new Escenario();
        String volver = "/equipos/" + e.equipo + "/cronograma?desde=2026-12-07&agrupar=hito";
        String url = "/equipos/" + e.equipo + "/tareas/nueva";

        assertGuardaVolver(e.html(url, volver), volver);

        mockMvc.perform(post(url).param("titulo", "Escribir los tests").param("volver", volver))
                .andExpect(redirectedUrl(volver));
        mockMvc.perform(post(url).param("titulo", "Escribir más tests").param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
    }

    @Test
    public void lasTareasPersonalesVuelvenAlCalendarioOALaListaConSusFiltros() throws Exception {
        Escenario e = new Escenario();
        String calendario = "/usuarios/" + e.ana + "/calendario?mes=" + java.time.YearMonth.now();
        String lista = "/usuarios/" + e.ana + "/tareas?estado=TODO&buscar=pan";

        assertThat(e.html(calendario)).contains("/tareas/" + e.tareaPersonal + "/editar?volver=/usuarios/" + e.ana + "/calendario");
        assertThat(e.html(lista))
                .contains("/tareas/" + e.tareaPersonal + "/editar?volver=/usuarios/" + e.ana + "/tareas")
                .contains("/usuarios/" + e.ana + "/tareas/nueva?volver=/usuarios/" + e.ana + "/tareas");

        // Editar
        assertGuardaVolver(e.html("/tareas/" + e.tareaPersonal + "/editar", calendario), calendario);
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/editar").param("titulo", "Comprar pan integral")
                        .param("volver", calendario))
                .andExpect(redirectedUrl(calendario));
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/editar").param("titulo", "Comprar pan")
                        .param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/usuarios/" + e.ana + "/tareas"));

        // Nueva
        assertGuardaVolver(e.html("/usuarios/" + e.ana + "/tareas/nueva", lista), lista);
        mockMvc.perform(post("/usuarios/" + e.ana + "/tareas/nueva").param("titulo", "Pagar la luz")
                        .param("volver", lista))
                .andExpect(redirectedUrl(lista));

        // Descripción
        assertGuardaVolver(e.html("/tareas/" + e.tareaPersonal, lista), lista);
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/descripcion").param("descripcion", "De centeno")
                        .param("volver", lista))
                .andExpect(redirectedUrl(lista));
    }

    // ---------- B. Equipos y categorías ----------

    @Test
    public void editarElEquipoDesdeSuPaginaVuelveASuPagina() throws Exception {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        String pagina = "/equipos/" + equipo;

        assertThat(mockMvc.perform(get(pagina)).andReturn().getResponse().getContentAsString())
                .contains(pagina + "/editar?volver=" + pagina);
        String html = mockMvc.perform(get(pagina + "/editar").param("volver", pagina))
                .andReturn().getResponse().getContentAsString();
        assertGuardaVolver(html, pagina);

        mockMvc.perform(post(pagina + "/editar").param("nombre", "Proyecto Web").param("volver", pagina))
                .andExpect(redirectedUrl(pagina));
        // Sin volver, a la lista como siempre
        mockMvc.perform(post(pagina + "/editar").param("nombre", "Proyecto Web"))
                .andExpect(redirectedUrl("/equipos"));
    }

    @Test
    public void unirseYSalirDesdeLaListaVuelvenALaLista() throws Exception {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long publico = equipoService.crearEquipo("Público", luis).getId();
        Long privado = equipoService.crearEquipo("Privado", luis, "secreta").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String lista = mockMvc.perform(get("/equipos")).andReturn().getResponse().getContentAsString();
        assertThat(lista).contains("name=\"volver\" value=\"/equipos\"")
                .contains("/equipos/" + privado + "/unirse?volver=/equipos");

        // Al unirse se entra en el equipo; al salir desde la lista, se queda en la lista
        mockMvc.perform(post("/equipos/" + publico + "/unirse").param("volver", "/equipos"))
                .andExpect(redirectedUrl("/equipos/" + publico));
        mockMvc.perform(post("/equipos/" + publico + "/salir").param("volver", "/equipos"))
                .andExpect(redirectedUrl("/equipos"));
        // Desde la página del equipo, salir sigue volviendo a ella
        mockMvc.perform(post("/equipos/" + publico + "/unirse"));
        mockMvc.perform(post("/equipos/" + publico + "/salir"))
                .andExpect(redirectedUrl("/equipos/" + publico));

        // Formulario de un equipo privado abierto desde su página: Cancelar y Solicitar vuelven a ella
        String pagina = "/equipos/" + privado;
        String html = mockMvc.perform(get(pagina + "/unirse").param("volver", pagina))
                .andReturn().getResponse().getContentAsString();
        assertGuardaVolver(html, pagina);
        mockMvc.perform(post(pagina + "/solicitar").param("volver", pagina))
                .andExpect(redirectedUrl(pagina));
    }

    @Test
    public void cancelarElBorradoDeUnEquipoVuelveDondeSePidio() throws Exception {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        // Con tareas pide confirmación, que lleva el volver
        mockMvc.perform(post("/equipos/" + equipo + "/eliminar").param("volver", "/equipos"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/eliminar?volver=%2Fequipos"));
        String html = mockMvc.perform(get("/equipos/" + equipo + "/eliminar").param("volver", "/equipos"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("href=\"/equipos\">Cancelar</a>");
    }

    @Test
    public void misCategoriasVuelvenALaPaginaDesdeLaQueSeAbrieron() throws Exception {
        Long ana = addUsuario("ana@ua", "Ana García");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        String categorias = "/usuarios/" + ana + "/categorias";
        String calendario = "/usuarios/" + ana + "/calendario";

        // El menú la abre con volver a la página actual
        assertThat(mockMvc.perform(get(calendario)).andReturn().getResponse().getContentAsString())
                .contains(categorias + "?volver=" + calendario);

        String html = mockMvc.perform(get(categorias).param("volver", calendario))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("href=\"" + calendario + "\"").contains("name=\"volver\" value=\"" + calendario + "\"");
        // Al crear una categoría se sigue sabiendo adónde volver
        mockMvc.perform(post(categorias).param("nombre", "Casa").param("color", "AZUL").param("volver", calendario))
                .andExpect(redirectedUrl(categorias + "?volver=" + java.net.URLEncoder.encode(calendario, "UTF-8")));
        // Sin volver, a la lista de tareas como siempre
        assertThat(mockMvc.perform(get(categorias)).andReturn().getResponse().getContentAsString())
                .contains("href=\"/usuarios/" + ana + "/tareas\"");
    }

    // ---------- C. Acciones de la pestaña Miembros, sin perder los filtros ----------

    @Test
    public void lasAccionesDeMiembrosVuelvenConLosFiltros() throws Exception {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long eva = addUsuario("eva@ua", "Eva Ruiz");
        Long equipo = equipoService.crearEquipo("Proyecto", ana, "secreta").getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        Long tarea = tareaService.nuevaTareaEquipo(equipo, null, "Crear la API").getId();
        Long rol = rolEquipoService.crearRol(equipo, "Backend").getId();
        solicitudEquipoService.solicitarAcceso(equipo, eva);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        String miembros = "/equipos/" + equipo + "?buscar=api&completadas=true";

        // Los filtros van en la URL, como en el navegador
        String html = mockMvc.perform(get(miembros))
                .andReturn().getResponse().getContentAsString();
        // Los formularios de las acciones (expulsar, líder, solicitudes, roles, Cogerla…) llevan la URL con los filtros
        assertThat(html.split(java.util.regex.Pattern.quote("name=\"volver\" value=\"" + miembros.replace("&", "&amp;") + "\""), -1).length - 1)
                .isGreaterThanOrEqualTo(6);
        assertThat(html).contains("/equipos/" + equipo + "/roles/nuevo?volver=/equipos/" + equipo + "?buscar")
                .contains("/equipos/" + equipo + "/roles/" + rol + "/editar?volver=/equipos/" + equipo + "?buscar");

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/asignarme").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        mockMvc.perform(post("/equipos/" + equipo + "/roles/" + rol + "/asignar").param("usuarioId", luis.toString())
                        .param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        mockMvc.perform(post("/equipos/" + equipo + "/roles/" + rol + "/quitar").param("usuarioId", luis.toString())
                        .param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        mockMvc.perform(post("/equipos/" + equipo + "/miembros/" + luis + "/expulsar").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        Long solicitud = solicitudEquipoService.solicitudesPendientes(equipo).get(0).getId();
        mockMvc.perform(post("/equipos/" + equipo + "/solicitudes/" + solicitud + "/rechazar").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));

        // Formularios de rol: Volver y guardar vuelven con los filtros
        assertGuardaVolver(mockMvc.perform(get("/equipos/" + equipo + "/roles/nuevo").param("volver", miembros))
                .andReturn().getResponse().getContentAsString(), miembros);
        mockMvc.perform(post("/equipos/" + equipo + "/roles/nuevo").param("nombre", "Frontend").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        assertGuardaVolver(mockMvc.perform(get("/equipos/" + equipo + "/roles/" + rol + "/editar").param("volver", miembros))
                .andReturn().getResponse().getContentAsString(), miembros);
        mockMvc.perform(post("/equipos/" + equipo + "/roles/" + rol + "/editar").param("nombre", "API").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        mockMvc.perform(post("/equipos/" + equipo + "/roles/" + rol + "/borrar").param("volver", miembros))
                .andExpect(redirectedUrl(miembros));
        // Sin volver, al equipo como siempre
        mockMvc.perform(post("/equipos/" + equipo + "/miembros/" + ana + "/lider"))
                .andExpect(redirectedUrl("/equipos/" + equipo));
    }

    // ---------- E. Si falla la validación, no se pierde lo escrito ----------

    @Test
    public void siFallaLaValidacionSeVuelveAlFormularioConLoEscritoYSuVolver() throws Exception {
        Escenario e = new Escenario();
        String volver = "/equipos/" + e.equipo + "/estados?destacadas=true";

        for (String url : new String[]{"/equipos/" + e.equipo + "/tareas/nueva",
                "/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar"}) {
            String html = mockMvc.perform(post(url).param("titulo", "Desplegar la web")
                            .param("descripcion", "Con Docker").param("fechaInicio", "2026-12-20")
                            .param("fechaFin", "2026-12-10").param("volver", volver))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).as(url).contains("La fecha de fin no puede ser anterior a la de inicio")
                    .contains("value=\"Desplegar la web\"").contains("Con Docker")
                    .contains("value=\"2026-12-20\"");
            assertGuardaVolver(html, volver);
        }
        // La tarea no ha cambiado
        assertThat(tareaService.findById(e.tareaEquipo).getTitulo()).isEqualTo("Crear la API");

        // Descripción personal vacía: se queda en la página con el error y su volver
        String lista = "/usuarios/" + e.ana + "/tareas?estado=TODO";
        String html = mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/descripcion")
                        .param("descripcion", "   ").param("volver", lista))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("La descripción no puede estar vacía");
        assertGuardaVolver(html, lista);
    }

    // En el Reparto, el título de cada tarjeta abre su edición y al guardar se vuelve al Reparto
    @Test
    public void enElRepartoElTituloDeLaTareaAbreSuEdicion() throws Exception {
        Escenario e = new Escenario();
        String reparto = "/equipos/" + e.equipo + "/reparto";
        String editar = "/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=" + reparto;

        assertThat(e.html(reparto)).containsPattern(
                "<a class=\"tarjeta-reparto-titulo\"[^>]*href=\"" + java.util.regex.Pattern.quote(editar) + "\"[^>]*>Crear la API</a>");
    }
}
