package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.HitoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Pestaña «Hitos» del equipo, el hito en los formularios de tarea y el filtro por hito
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class HitoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private HitoService hitoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Ana (logeada), un hito con una tarea hecha de dos y otra tarea sin hito
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long hito;
        Long conHito;
        Long sinHito;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            hito = hitoService.nuevoHito(equipo, "Versión 1.0", "Lo mínimo", LocalDate.now().plusDays(7)).getId();
            conHito = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
            Long hecha = tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar el modelo").getId();
            sinHito = tareaService.nuevaTareaEquipo(equipo, ana, "Revisar la accesibilidad").getId();
            tareaService.asignaHito(conHito, hito);
            tareaService.asignaHito(hecha, hito);
            tareaService.cambiaEstadoTarea(hecha, madstodolist.model.EstadoTareaEnum.DONE);
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }
    }

    @Test
    public void laPestanaHitosMuestraCadaHitoConSuProgreso() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/hitos"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/equipos/" + e.equipo + "/hitos\""),
                        containsString("Versión 1.0"),
                        containsString("1 de 2 hechas"),
                        containsString("aria-valuenow=\"50\""))));
    }

    @Test
    public void soloLosMiembrosVenYGestionanLosHitos() throws Exception {
        Escenario e = new Escenario();
        Long pedro = addUsuario("pedro@ua", "Pedro");
        when(managerUserSession.usuarioLogeado()).thenReturn(pedro);

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/hitos")).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/hitos/nuevo").param("nombre", "Otro"))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/hitos/" + e.hito + "/borrar"))
                .andExpect(status().isUnauthorized());
        assertThat(hitoService.hitosEquipo(e.equipo)).hasSize(1);
    }

    @Test
    public void crearEditarCerrarYBorrarUnHito() throws Exception {
        Escenario e = new Escenario();
        String base = "/equipos/" + e.equipo + "/hitos";

        this.mockMvc.perform(post(base + "/nuevo")
                        .param("nombre", "Versión 2.0")
                        .param("fechaLimite", LocalDate.now().plusDays(30).toString()))
                .andExpect(redirectedUrl(base));
        HitoData v2 = hitoService.hitosEquipo(e.equipo).stream()
                .filter(h -> h.getNombre().equals("Versión 2.0")).findFirst().get();

        this.mockMvc.perform(get(base + "/" + v2.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Versión 2.0\"")));
        this.mockMvc.perform(post(base + "/" + v2.getId() + "/editar")
                        .param("nombre", "Versión 2")
                        .param("descripcion", "Con GitHub"))
                .andExpect(redirectedUrl(base));
        assertThat(hitoService.findById(v2.getId()).getNombre()).isEqualTo("Versión 2");

        this.mockMvc.perform(post(base + "/" + v2.getId() + "/cerrado").param("cerrado", "true"))
                .andExpect(redirectedUrl(base));
        assertThat(hitoService.findById(v2.getId()).isCerrado()).isTrue();

        this.mockMvc.perform(post(base + "/" + e.hito + "/borrar")).andExpect(redirectedUrl(base));
        assertThat(tareaService.findById(e.conHito).getHitoId()).isNull();
    }

    @Test
    public void unHitoDeOtroEquipoDa404() throws Exception {
        Escenario e = new Escenario();
        Long otro = equipoService.crearEquipo("Otro").getId();
        Long hitoOtro = hitoService.nuevoHito(otro, "Ajeno", null, null).getId();

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/hitos/" + hitoOtro + "/borrar"))
                .andExpect(status().isNotFound());
        this.mockMvc.perform(get("/equipos/" + e.equipo + "/hitos/" + hitoOtro + "/editar"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void losFormulariosDeTareaDeEquipoTienenElDesplegableDeHitosAbiertos() throws Exception {
        Escenario e = new Escenario();
        Long cerrado = hitoService.nuevoHito(e.equipo, "Prototipo", null, null).getId();
        hitoService.cambiaCerrado(cerrado, true);

        String html = this.mockMvc.perform(get("/equipos/" + e.equipo + "/tareas/nueva"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("name=\"hitoId\"").contains(">Versión 1.0<").doesNotContain(">Prototipo<");

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/nueva")
                        .param("titulo", "Escribir los tests")
                        .param("hitoId", e.hito.toString()))
                .andExpect(status().is3xxRedirection());
        Long nueva = tareaService.allTareasEquipo(e.equipo).stream()
                .filter(t -> t.getTitulo().equals("Escribir los tests")).findFirst().get().getId();
        assertThat(tareaService.findById(nueva).getHitoId()).isEqualTo(e.hito);

        // Editar: se puede quitar el hito
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + nueva + "/editar")
                        .param("titulo", "Escribir los tests")
                        .param("hitoId", ""))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(nueva).getHitoId()).isNull();
    }

    @Test
    public void elDetalleYElRepartoMuestranElHitoYFiltranPorEl() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("class=\"etiqueta-hito\""),
                        containsString("Revisar la accesibilidad"))));
        this.mockMvc.perform(get("/equipos/" + e.equipo + "/estados").param("hito", e.hito.toString()))
                .andExpect(content().string(allOf(
                        containsString("Crear la API"),
                        not(containsString("Revisar la accesibilidad")))));
        this.mockMvc.perform(get("/equipos/" + e.equipo + "/reparto").param("hito", e.hito.toString()))
                .andExpect(content().string(allOf(
                        containsString("Crear la API"),
                        not(containsString("Revisar la accesibilidad")),
                        containsString("name=\"hito\""))));
    }
}
