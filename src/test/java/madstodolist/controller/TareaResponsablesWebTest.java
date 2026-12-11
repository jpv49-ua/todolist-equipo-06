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

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Varios responsables por tarea en los formularios, el detalle del equipo y el reparto,
// que funciona como el tablero de GitHub agrupado por assignee
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaResponsablesWebTest {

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

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Ana (logeada), Luis y Marta, y una tarea de Ana y Luis
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long marta = addUsuario("marta@ua", "Marta López");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long tarea;
        String base;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
            equipoService.añadirUsuarioAEquipo(equipo, marta);
            tarea = tareaService.nuevaTareaEquipo(equipo, Set.of(ana, luis), "Crear la API", ana).getId();
            base = "/equipos/" + equipo + "/tareas/" + tarea;
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }

        List<Long> responsables() {
            return tareaService.findById(tarea).getResponsableIds();
        }
    }

    private static int veces(String texto, String trozo) {
        return texto.split(java.util.regex.Pattern.quote(trozo), -1).length - 1;
    }

    @Test
    public void losFormulariosTienenUnaCasillaPorMiembroYGuardanVariosResponsables() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get("/equipos/" + e.equipo + "/tareas/nueva"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("type=\"checkbox\" value=\"" + e.marta + "\"[^>]*name=\"responsableIds\"");

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/nueva")
                        .param("titulo", "Escribir los tests")
                        .param("responsableIds", e.luis.toString(), e.marta.toString()))
                .andExpect(status().is3xxRedirection());
        Long nueva = tareaService.allTareasEquipo(e.equipo).stream()
                .filter(t -> t.getTitulo().equals("Escribir los tests")).findFirst().get().getId();
        assertThat(tareaService.findById(nueva).getResponsableIds()).containsExactlyInAnyOrder(e.luis, e.marta);

        // Editar marca los actuales y permite cambiarlos
        html = this.mockMvc.perform(get(e.base + "/editar")).andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("value=\"" + e.ana + "\"[^>]*checked=\"checked\"");
        assertThat(html).containsPattern("value=\"" + e.luis + "\"[^>]*checked=\"checked\"");
        this.mockMvc.perform(post(e.base + "/editar").param("titulo", "Crear la API")
                        .param("responsableIds", e.marta.toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(e.responsables()).containsExactly(e.marta);
    }

    @Test
    public void elDetalleDelEquipoMuestraLaTareaEnCadaResponsable() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get("/equipos/" + e.equipo))
                .andReturn().getResponse().getContentAsString();
        // Una vez en Ana y otra en Luis, diciendo con quién la comparte
        assertThat(veces(html, ">Crear la API<")).isEqualTo(2);
        assertThat(html).contains("con Luis Pérez").contains("con Ana García");
    }

    @Test
    public void asignarmeUnaTareaMeAnadeSinQuitarALosDemas() throws Exception {
        Escenario e = new Escenario();
        when(managerUserSession.usuarioLogeado()).thenReturn(e.marta);

        this.mockMvc.perform(post(e.base + "/asignarme")).andExpect(status().is3xxRedirection());

        assertThat(e.responsables()).containsExactlyInAnyOrder(e.ana, e.luis, e.marta);
    }

    @Test
    public void elRepartoMuestraLaTareaEnLaColumnaDeCadaResponsableConSusIniciales() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get("/equipos/" + e.equipo + "/reparto"))
                .andReturn().getResponse().getContentAsString();
        // Una tarjeta por responsable; su título enlaza a la edición de la tarea
        assertThat(veces(html, "/tareas/" + e.tarea + "/editar?volver=/equipos/" + e.equipo + "/reparto\">Crear la API<"))
                .isEqualTo(2);
        assertThat(html).contains("class=\"tarjeta-reparto-responsables\"");
        // El menú permite añadir y quitar responsables, además de mover
        assertThat(html).contains("Añadir a…").contains("Quitar a…")
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tarea + "/responsables/anadir");
    }

    @Test
    public void moverDesdeLaColumnaDeUnoCambiaSoloAEseResponsable() throws Exception {
        Escenario e = new Escenario();

        // De la columna de Ana a la de Marta: Luis sigue
        this.mockMvc.perform(post(e.base + "/responsable")
                        .param("desde", e.ana.toString())
                        .param("usuarioId", e.marta.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("deshacerResponsableIds", containsInAnyOrder(e.ana, e.luis)));
        assertThat(e.responsables()).containsExactlyInAnyOrder(e.luis, e.marta);

        // A una columna de alguien que ya la tiene: no cambia nada
        this.mockMvc.perform(post(e.base + "/responsable")
                        .param("desde", e.luis.toString())
                        .param("usuarioId", e.marta.toString()))
                .andExpect(flash().attribute("error", containsString("ya es responsable")));
        assertThat(e.responsables()).containsExactlyInAnyOrder(e.luis, e.marta);

        // A «Sin asignar» desde la columna de Luis: solo se quita Luis
        this.mockMvc.perform(post(e.base + "/responsable")
                        .param("desde", e.luis.toString())
                        .param("usuarioId", ""))
                .andExpect(status().is3xxRedirection());
        assertThat(e.responsables()).containsExactly(e.marta);
    }

    @Test
    public void anadirYQuitarResponsablesDesdeElMenuYDeshacer() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post(e.base + "/responsables/anadir").param("usuarioId", e.marta.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", containsString("Marta López")));
        assertThat(e.responsables()).containsExactlyInAnyOrder(e.ana, e.luis, e.marta);

        this.mockMvc.perform(post(e.base + "/responsables/quitar").param("usuarioId", e.ana.toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(e.responsables()).containsExactlyInAnyOrder(e.luis, e.marta);

        // Deshacer vuelve a poner exactamente los responsables de antes
        this.mockMvc.perform(post(e.base + "/responsables")
                        .param("usuarioIds", e.ana.toString(), e.luis.toString(), e.marta.toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(e.responsables()).containsExactlyInAnyOrder(e.ana, e.luis, e.marta);
    }

    @Test
    public void elAvisoDelRepartoDeshaceConLosResponsablesAnteriores() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/reparto")
                        .flashAttr("mensaje", "«Crear la API» asignada a Marta López")
                        .flashAttr("deshacerTareaId", e.tarea)
                        .flashAttr("deshacerResponsableIds", List.of(e.ana, e.luis)))
                .andExpect(content().string(allOf(
                        containsString("action=\"" + e.base + "/responsables\""),
                        containsString("name=\"usuarioIds\" value=\"" + e.ana + "\""),
                        containsString("name=\"usuarioIds\" value=\"" + e.luis + "\""))));
    }
}
