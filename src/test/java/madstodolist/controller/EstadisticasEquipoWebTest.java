package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Pestaña Estadísticas de un equipo: la barra de todo el equipo, una por miembro y «Sin asignar»
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasEquipoWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long carlosId;
    private Long anaId;
    private Long beaId;
    private Long equipoId;
    private String url;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long tarea(Set<Long> responsables, String titulo, EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaEquipo(equipoId, responsables, titulo, carlosId).getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    // Equipo de Carlos (logeado) con Bea y Ana
    @BeforeEach
    public void equipoDeCarlosBeaYAna() {
        carlosId = registra("carlos@ua", "Carlos Ruiz");
        beaId = registra("bea@ua", "Bea Martín");
        anaId = registra("ana@ua", "Ana García");
        equipoId = equipoService.crearEquipo("Proyecto", carlosId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, beaId);
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        url = "/equipos/" + equipoId + "/estadisticas";
        when(managerUserSession.usuarioLogeado()).thenReturn(carlosId);
    }

    @Test
    public void laPestanaEstadisticasEstaEnLasPestanasDelEquipoYActivaEnSuPagina() throws Exception {
        // GIVEN Carlos, miembro del equipo
        // WHEN entra en otra pestaña (Hitos)
        // THEN está la pestaña Estadísticas, sin marcar
        this.mockMvc.perform(get("/equipos/" + equipoId + "/hitos"))
                .andExpect(content().string(stringContainsInOrder("class=\"pestanas\"",
                        "aria-selected=\"false\" href=\"/equipos/" + equipoId + "/estadisticas\">Estadísticas</a>")));

        // WHEN entra en las estadísticas
        String html = this.mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN la pestaña Estadísticas es la única marcada
        assertThat(html).contains("<title>Estadísticas</title>");
        assertThat(html).contains("aria-selected=\"true\" href=\"/equipos/" + equipoId + "/estadisticas\">Estadísticas</a>");
        String pestanas = html.substring(html.indexOf("class=\"pestanas\""));
        pestanas = pestanas.substring(0, pestanas.indexOf("</nav>"));
        assertThat(pestanas.split("aria-selected=\"true\"", -1)).hasSize(2);
    }

    @Test
    public void muestraLaBarraDelEquipoUnaPorMiembroYSinAsignar() throws Exception {
        // GIVEN una tarea hecha de Ana, una pendiente compartida por Ana y Bea, una descartada
        // de Bea y una pendiente sin asignar
        tarea(Set.of(anaId), "Crear la API", EstadoTareaEnum.DONE);
        tarea(Set.of(anaId, beaId), "Diseñar la BD", EstadoTareaEnum.IN_PROGRESS);
        tarea(Set.of(beaId), "Documentar", EstadoTareaEnum.DESCARTADA);
        tarea(Set.of(), "Desplegar", EstadoTareaEnum.TODO);

        // WHEN Carlos entra en las estadísticas del equipo
        // THEN ve primero todo el equipo (cada tarea una vez), después a él mismo con su avatar,
        // a los demás por nombre (Ana, Bea) y al final «Sin asignar»
        this.mockMvc.perform(get(url))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"leyenda-estadisticas",
                        "Todo el equipo", "1 de 3 hechas (33 %)", "Pendientes: 2", "Descartadas: 1",
                        "avatar-color-", ">CR<", "Carlos Ruiz (tú)", "No hay tareas",
                        "avatar-color-", ">AG<", "Ana García", "1 de 2 hechas (50 %)", "Pendientes: 1",
                        "avatar-color-", ">BM<", "Bea Martín", "0 de 1 hechas (0 %)", "Pendientes: 1", "Descartadas: 1",
                        "avatar-sin-asignar", "Sin asignar", "0 de 1 hechas (0 %)", "Pendientes: 1")));
    }

    @Test
    public void lasBarrasDelEquipoTienenSusAtributosAria() throws Exception {
        // GIVEN una tarea hecha de Ana y una pendiente sin asignar
        tarea(Set.of(anaId), "Crear la API", EstadoTareaEnum.DONE);
        tarea(Set.of(), "Desplegar", EstadoTareaEnum.TODO);

        // WHEN Carlos entra en las estadísticas del equipo
        // THEN la barra del equipo y la de Ana son progressbar con sus valores
        this.mockMvc.perform(get(url))
                .andExpect(content().string(stringContainsInOrder(
                        "Todo el equipo",
                        "role=\"progressbar\"", "aria-valuenow=\"1\"", "aria-valuemax=\"2\"", "aria-label=\"1 hecha de 2\"",
                        "role=\"progressbar\"", "aria-valuenow=\"1\"", "aria-valuemax=\"2\"", "aria-label=\"1 pendiente de 2\"",
                        "Ana García",
                        "role=\"progressbar\"", "aria-valuenow=\"1\"", "aria-valuemax=\"1\"", "aria-label=\"1 hecha de 1\"")));
    }

    @Test
    public void unaNotaAvisaDeQueLaSumaPorMiembroPuedeSerMayorQueElTotal() throws Exception {
        // GIVEN el equipo
        // WHEN Carlos entra en las estadísticas
        // THEN debajo de las barras por miembro hay una nota sobre las tareas compartidas
        this.mockMvc.perform(get(url))
                .andExpect(content().string(stringContainsInOrder(
                        "Ana García", "Bea Martín", "Sin asignar",
                        "Una tarea con varios responsables cuenta en cada uno de ellos, así que la suma por miembro "
                                + "puede ser mayor que el total del equipo.")));
    }

    @Test
    public void lasTareasSoloDeResponsablesDeGitHubCuentanEnElEquipoPeroNoEnSinAsignar() throws Exception {
        // GIVEN una tarea pendiente cuyo único responsable es un usuario de GitHub que no es del equipo
        Long idTarea = tarea(Set.of(), "Crear la API", EstadoTareaEnum.TODO);
        tareaService.ponResponsablesGitHub(idTarea, List.of("pepe-gh"));

        // WHEN Carlos entra en las estadísticas
        String html = this.mockMvc.perform(get(url))
                .andReturn().getResponse().getContentAsString();

        // THEN cuenta en el equipo, no tiene fila propia y «Sin asignar» no tiene tareas
        assertThat(html).contains("0 de 1 hechas (0 %)");
        assertThat(html).doesNotContain("pepe-gh");
        String sinAsignar = html.substring(html.indexOf("avatar-sin-asignar"));
        assertThat(sinAsignar).contains("No hay tareas");
        // Y la nota lo explica
        assertThat(html).contains("Las tareas asignadas solo a personas de GitHub que no son del equipo "
                + "cuentan en el total, pero no en ningún miembro.");
    }

    @Test
    public void quienNoEsMiembroRecibe401YUnEquipoQueNoExisteDa404() throws Exception {
        // GIVEN Pedro, que no es del equipo
        Long pedroId = registra("pedro@ua", "Pedro López");
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);

        // WHEN / THEN las estadísticas del equipo dan 401 y las de un equipo que no existe, 404
        this.mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(get("/equipos/9999/estadisticas"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void sinUsuarioLogeadoDa401() throws Exception {
        // GIVEN nadie logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN / THEN entrar en las estadísticas del equipo da 401
        this.mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void laPaginaEnIngles() throws Exception {
        // GIVEN una tarea hecha de Ana y una pendiente sin asignar
        tarea(Set.of(anaId), "Crear la API", EstadoTareaEnum.DONE);
        tarea(Set.of(), "Desplegar", EstadoTareaEnum.TODO);

        // WHEN Carlos entra en las estadísticas con la cookie idioma=en
        // THEN la pestaña, las filas, los números y la nota salen en inglés
        this.mockMvc.perform(get(url).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Statistics</title>"),
                        containsString("aria-selected=\"true\" href=\"/equipos/" + equipoId + "/estadisticas\">Statistics</a>"),
                        stringContainsInOrder("Whole team", "1 of 2 done (50%)", "Pending: 1",
                                "Carlos Ruiz (you)", "No tasks",
                                "Ana García", "1 of 1 done (100%)",
                                "Unassigned", "0 of 1 done (0%)",
                                "A task with several assignees counts for each of them"),
                        containsString("aria-label=\"1 done out of 2\""),
                        not(containsString("Todo el equipo")),
                        not(containsString("Sin asignar")))));
    }
}
