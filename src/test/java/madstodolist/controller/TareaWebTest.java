package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaWebTest {

    @Autowired
    private MockMvc mockMvc;

    // Declaramos los servicios como Autowired
    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private CategoriaService categoriaService;

    // Moqueamos el managerUserSession para poder moquear el usuario logeado
    @MockBean
    private ManagerUserSession managerUserSession;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea añadida

    Map<String, Long> addUsuarioTareasBD() {
        // Añadimos un usuario a la base de datos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);

        // Y añadimos dos tareas asociadas a ese usuario
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche");
        tareaService.nuevaTareaUsuario(usuario.getId(), "Renovar DNI");

        // Devolvemos los ids del usuario y de la primera tarea añadida
        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuario.getId());
        ids.put("tareaId", tarea1.getId());
        return ids;

    }

    @Test
    public void listaTareas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Moqueamos el método usuarioLogeado para que devuelva el usuario 1L,
        // el mismo que se está usando en la petición. De esta forma evitamos
        // que salte la excepción de que el usuario que está haciendo la
        // petición no está logeado.
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // se realiza la petición GET al listado de tareas del usuario,
        // el HTML devuelto contiene las descripciones de sus tareas.

        String url = "/usuarios/" + usuarioId.toString() + "/tareas";

        this.mockMvc.perform(get(url))
                .andExpect((content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Renovar DNI")
                ))));
    }

    @Test
    public void getNuevaTareaDevuelveForm() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // si ejecutamos una petición GET para crear una nueva tarea de un usuario,
        // el HTML resultante contiene un formulario y la ruta con
        // la acción para crear la nueva tarea.

        String urlPeticion = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
        String urlAction = "action=\"/usuarios/" + usuarioId.toString() + "/tareas/nueva\"";

        this.mockMvc.perform(get(urlPeticion))
                .andExpect((content().string(allOf(
                        containsString("form method=\"post\""),
                        containsString(urlAction)
                ))));
    }

    @Test
    public void postNuevaTareaDevuelveRedirectYAñadeTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos la petición POST para añadir una nueva tarea,
        // el estado HTTP que se devuelve es un REDIRECT al listado
        // de tareas.

        String urlPost = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
        String urlRedirect = "/usuarios/" + usuarioId.toString() + "/tareas";

        this.mockMvc.perform(post(urlPost)
                        .param("titulo", "Estudiar examen MADS"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // y si después consultamos el listado de tareas con una petición
        // GET el HTML contiene la tarea añadida.

        this.mockMvc.perform(get(urlRedirect))
                .andExpect((content().string(containsString("Estudiar examen MADS"))));
    }

    @Test
    public void deleteTareaDevuelveOKyBorraTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaLavarCocheId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos la petición DELETE para borrar una tarea,
        // se devuelve el estado HTTP que se devuelve es OK,

        String urlDelete = "/tareas/" + tareaLavarCocheId.toString();

        this.mockMvc.perform(delete(urlDelete))
                .andExpect(status().isOk());

        // y cuando se pide un listado de tareas del usuario, la tarea borrada ya no aparece.

        String urlListado = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(urlListado))
                .andExpect(content().string(
                        allOf(not(containsString("Lavar coche")),
                                containsString("Renovar DNI"))));
    }

    @Test
    public void editarTareaActualizaLaTarea() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaLavarCocheId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos una petición POST al endpoint para editar una tarea

        String urlEditar = "/tareas/" + tareaLavarCocheId + "/editar";
        String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(post(urlEditar)
                        .param("titulo", "Limpiar cristales coche"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // Y si realizamos un listado de las tareas del usuario
        // ha cambiado el título de la tarea modificada

        String urlListado = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(get(urlListado))
                .andExpect(content().string(containsString("Limpiar cristales coche")));
    }

    @Test
    public void cambiarEstadoTareaActualizaElEstadoYRedirige() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // realizamos la petición POST para cambiar el estado de una tarea,
        // se devuelve un REDIRECT al listado de tareas,
        String urlEstado = "/tareas/" + tareaId + "/estado";
        String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

        this.mockMvc.perform(post(urlEstado)
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlRedirect));

        // y la tarea queda con el nuevo estado.
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void cambiarEstadoDeTareaInexistenteDevuelveNotFound() throws Exception {
        // GIVEN
        // Un usuario logeado en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // la petición para cambiar el estado de una tarea que no existe devuelve NOT FOUND.
        this.mockMvc.perform(post("/tareas/999999/estado")
                        .param("estado", "DONE"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void cambiarEstadoConValorInvalidoDevuelveBadRequest() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN
        // un valor de estado que no existe devuelve BAD REQUEST.
        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/estado")
                        .param("estado", "TERMINADA"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void listaTareasMuestraElSelectorDeEstado() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado de tareas contiene el formulario para cambiar el estado
        // y las tres opciones disponibles.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("action=\"/tareas/" + tareaId + "/estado\""),
                        containsString("Por hacer"),
                        containsString("En progreso"),
                        containsString("Hecha")
                )));
    }

    @Test
    public void destacarTareaLaMarcaYRedirigeAlListado() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // al destacar la tarea se vuelve al listado y la tarea queda destacada,
        this.mockMvc.perform(post("/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();

        // y al quitarla deja de estarlo.
        this.mockMvc.perform(post("/tareas/" + tareaId + "/destacada")
                        .param("destacada", "false"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).isDestacada()).isFalse();
    }

    @Test
    public void destacarTareaConservaLosFiltrosDelListado() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // si el listado estaba filtrado, se vuelve a él con los mismos filtros.
        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/destacada")
                        .param("destacada", "false")
                        .param("categoria", "7")
                        .param("destacadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?categoria=7&destacadas=true"));
    }

    @Test
    public void destacarTareaInexistenteDevuelveNotFound() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/tareas/999999/destacada")
                        .param("destacada", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void destacarTareaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
        // GIVEN
        // Una tarea de un usuario y otro usuario logeado
        Map<String, Long> ids = addUsuarioTareasBD();
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("123");
        Long otroId = usuarioService.registrar(otro).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);

        // WHEN, THEN
        // no puede destacarla.
        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/destacada")
                        .param("destacada", "true"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(ids.get("tareaId")).isDestacada()).isFalse();
    }

    @Test
    public void listaTareasMuestraLaEstrellaSegunEsteDestacada() throws Exception {
        // GIVEN
        // Un usuario con dos tareas, una de ellas destacada
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaDestacada(ids.get("tareaId"), true);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado ofrece quitarla de destacadas y destacar la otra,
        // y tiene la casilla para ver solo las destacadas.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("Quitar de destacadas"),
                        containsString("Destacar tarea"),
                        containsString("Solo destacadas"))));
    }

    @Test
    public void listaTareasFiltraSoloLasDestacadas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas, solo "Lavar coche" destacada
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaDestacada(ids.get("tareaId"), true);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // con el filtro solo aparece la destacada.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("destacadas", "true"))
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI")))));
    }

    @Test
    public void listaTareasPorDefectoOcultaLasCompletadas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas: "Lavar coche" hecha y "Renovar DNI" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DONE);
        Long otraId = tareaService.allTareasUsuario(usuarioId).get(1).getId();
        tareaService.cambiaEstadoTarea(otraId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // sin el filtro solo sale la pendiente, y está la casilla para ver las completadas.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(
                        not(containsString("Lavar coche")),
                        containsString("Renovar DNI"),
                        containsString("Mostrar completadas"))));
    }

    @Test
    public void listaTareasConCompletadasMuestraTodas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas, "Lavar coche" hecha
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DONE);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // marcando la casilla salen las dos.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("completadas", "true"))
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Renovar DNI"))));
    }

    @Test
    public void listaTareasFiltraPorEstado() throws Exception {
        // GIVEN un usuario con "Lavar coche" en progreso y "Renovar DNI" por hacer
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se pide el listado filtrado por En progreso
        // THEN solo sale la tarea en progreso
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI")))));
    }

    @Test
    public void listaTareasMuestraElDesplegableDeEstadoConElEstadoElegido() throws Exception {
        // GIVEN un usuario con una tarea en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se pide el listado filtrado por En progreso
        MvcResult resultado = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andReturn();
        String html = resultado.getResponse().getContentAsString();

        // THEN hay un desplegable de estado (distinto de los selectores de cada fila)
        // con la opción de todos los estados y con En progreso elegido
        assertThat(html).contains("id=\"filtroEstado\"");
        String filtro = html.substring(html.indexOf("id=\"filtroEstado\""));
        filtro = filtro.substring(0, filtro.indexOf("</select>"));
        assertThat(filtro).contains("<option value=\"\">Todos los estados</option>");
        assertThat(filtro).contains("<option value=\"IN_PROGRESS\" selected=\"selected\">En progreso</option>");
    }

    @Test
    public void cambiarEstadoTareaConservaFiltroDeEstado() throws Exception {
        // GIVEN el listado filtrado por En progreso, con "Lavar coche" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se pasa a Hecha desde ese listado; el filtro viaja como filtroEstado
        // para no chocar con el parámetro estado, que es el estado nuevo de la tarea
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE")
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
                // THEN vuelve al listado con el mismo filtro de estado
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void destacarTareaConservaFiltroDeEstado() throws Exception {
        // GIVEN el listado filtrado por En progreso, con "Lavar coche" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se destaca la tarea desde ese listado
        this.mockMvc.perform(post("/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true")
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
                // THEN vuelve al listado con el mismo filtro de estado
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();
    }

    @Test
    public void borrarTareaConservaElFiltroDeEstado() throws Exception {
        // GIVEN el listado filtrado por En progreso, con "Lavar coche" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();

        // WHEN se borra la tarea desde ese listado
        this.mockMvc.perform(post("/tareas/" + tareaId + "/borrar").session(sesion)
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
                // THEN vuelve al listado con el mismo filtro de estado
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId)).isNull();
    }

    @Test
    public void deshacerBorradoConservaFiltroDeEstado() throws Exception {
        // GIVEN una tarea en progreso borrada desde el listado filtrado por En progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post("/tareas/" + tareaId + "/borrar").session(sesion)
                .param("filtroEstado", "IN_PROGRESS"));

        // WHEN se deshace el borrado desde ese listado
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/deshacer-borrado").session(sesion)
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
                // THEN vuelve al listado con el mismo filtro de estado y la tarea recuperada
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?estado=IN_PROGRESS"))
                .andExpect(flash().attribute("mensaje", "Tarea «Lavar coche» recuperada"));
    }

    @Test
    public void listaTareasFiltradaPorEstadoEnviaFiltroEnFormulariosDeCadaTarea() throws Exception {
        // GIVEN un usuario con "Lavar coche" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se pide el listado filtrado por En progreso
        // THEN los formularios de la tarea (estado, estrella, borrar) llevan el filtro como campo oculto
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"filtroEstado\" value=\"IN_PROGRESS\"")));
    }

    @Test
    public void elFormularioDeEstrellaEnviaFiltroDeEstado() throws Exception {
        // GIVEN un usuario con "Lavar coche" en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se pide el listado filtrado por En progreso
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN el formulario de la estrella (no solo los otros de la fila) lleva el filtro
        String estrella = html.substring(html.indexOf("name=\"destacada\""));
        estrella = estrella.substring(0, estrella.indexOf("</form>"));
        assertThat(estrella).contains("name=\"filtroEstado\" value=\"IN_PROGRESS\"");
    }

    @Test
    public void listaTareasSinPendientesLoIndica() throws Exception {
        // GIVEN
        // Un usuario con sus dos tareas hechas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.allTareasUsuario(usuarioId)
                .forEach(t -> tareaService.cambiaEstadoTarea(t.getId(), EstadoTareaEnum.DONE));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(containsString("No hay tareas pendientes.")));
    }

    @Test
    public void cambiarEstadoYDestacarConservanElFiltroDeCompletadas() throws Exception {
        // GIVEN
        // Un usuario con dos tareas en la BD
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // al cambiar el estado o destacar se vuelve al listado con los mismos filtros.
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE")
                        .param("categoria", "7")
                        .param("destacadas", "true")
                        .param("completadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?categoria=7&destacadas=true&completadas=true"));

        this.mockMvc.perform(post("/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true")
                        .param("completadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?completadas=true"));
    }

    @Test
    public void borrarTareaDesdeElListadoMuestraElAvisoYSePuedeDeshacer() throws Exception {
        // GIVEN
        // Un usuario con dos tareas, "Lavar coche" destacada
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.cambiaDestacada(tareaId, true);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();
        String listado = "/usuarios/" + usuarioId + "/tareas";

        // WHEN, THEN
        // al borrarla se vuelve al listado con los mismos filtros y el aviso para deshacer,
        MvcResult borrado = this.mockMvc.perform(post("/tareas/" + tareaId + "/borrar").session(sesion)
                        .param("completadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(listado + "?completadas=true"))
                .andExpect(flash().attribute("tareaBorrada", "Lavar coche"))
                .andReturn();
        assertThat(tareaService.findById(tareaId)).isNull();

        this.mockMvc.perform(get(listado).session(sesion)
                        .flashAttrs(borrado.getFlashMap()))
                .andExpect(content().string(allOf(
                        not(containsString(">Lavar coche</a>")),
                        containsString("Tarea «Lavar coche» borrada"),
                        containsString("Deshacer"),
                        containsString("id=\"formDeshacerBorrado\""),
                        containsString("action=\"" + listado + "/deshacer-borrado\""))));

        // y al deshacer vuelve, destacada.
        this.mockMvc.perform(post(listado + "/deshacer-borrado").session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(listado))
                .andExpect(flash().attribute("mensaje", "Tarea «Lavar coche» recuperada"));
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .filteredOn(t -> t.getTitulo().equals("Lavar coche"))
                .singleElement().extracting(TareaData::isDestacada).isEqualTo(true);

        // Ya no queda nada que deshacer: no está el formulario.
        this.mockMvc.perform(get(listado).session(sesion))
                .andExpect(content().string(not(containsString("formDeshacerBorrado"))));
    }

    @Test
    public void deshacerVariasVecesRecuperaLasTareasEnOrdenInverso() throws Exception {
        // GIVEN
        // Un usuario que borra sus dos tareas, primero "Lavar coche" y después "Renovar DNI"
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();
        Long otraId = tareaService.allTareasUsuario(usuarioId).get(1).getId();
        this.mockMvc.perform(post("/tareas/" + ids.get("tareaId") + "/borrar").session(sesion));
        // El borrado con DELETE también se puede deshacer
        this.mockMvc.perform(delete("/tareas/" + otraId).session(sesion));
        assertThat(tareaService.allTareasUsuario(usuarioId)).isEmpty();

        // WHEN, THEN
        String deshacer = "/usuarios/" + usuarioId + "/tareas/deshacer-borrado";
        this.mockMvc.perform(post(deshacer).session(sesion))
                .andExpect(flash().attribute("mensaje", "Tarea «Renovar DNI» recuperada"));
        this.mockMvc.perform(post(deshacer).session(sesion))
                .andExpect(flash().attribute("mensaje", "Tarea «Lavar coche» recuperada"));
        this.mockMvc.perform(post(deshacer).session(sesion))
                .andExpect(flash().attribute("error", "No hay ninguna tarea borrada que recuperar"));
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(2);
    }

    @Test
    public void deshacerBorradoDeOtroUsuarioDevuelveUnauthorized() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId + 1000);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/deshacer-borrado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void listaTareasFiltradaPorUnEstadoSinTareasMuestraUnMensajeConEseEstado() throws Exception {
        // GIVEN un usuario con sus dos tareas por hacer y ninguna hecha
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se filtra por Hecha
        // THEN el listado vacío dice que no hay tareas en ese estado (no que no haya pendientes)
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "DONE"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No hay tareas en estado «Hecha»."),
                        not(containsString("No hay tareas pendientes.")))));
    }

    //
    // Prioridad de las tareas
    //

    @Test
    public void listaTareasMuestraLaPrioridadConSuColor() throws Exception {
        // GIVEN
        // Un usuario con tres tareas en la BD: una con prioridad ALTA, otra con MEDIA
        // y otra sin prioridad (como empieza una tarea nueva)
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaPrioridad(ids.get("tareaId"), PrioridadTareaEnum.ALTA);
        tareaService.asignaPrioridad(tareaService.nuevaTareaUsuario(usuarioId, "Pedir cita").getId(),
                PrioridadTareaEnum.MEDIA);

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el listado tiene la columna Prioridad y cada tarea muestra la
        // descripción de su prioridad en una etiqueta con su color.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("<th>Prioridad</th>"),
                        containsString("style=\"background-color: " + PrioridadTareaEnum.ALTA.getHex() + "\">Alta</span>"),
                        containsString("style=\"background-color: " + PrioridadTareaEnum.MEDIA.getHex() + "\">Media</span>")
                )));
    }

    @Test
    public void getNuevaTareaMuestraLasPrioridadesSinNingunaSeleccionada() throws Exception {
        // GIVEN
        // Un usuario en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el formulario de nueva tarea tiene un selector con las tres
        // prioridades y sale seleccionada «Sin prioridad».
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(content().string(allOf(
                        containsString("name=\"prioridad\""),
                        containsString("<option value=\"BAJA\">Baja</option>"),
                        containsString("<option value=\"\" selected=\"selected\">Sin prioridad</option>"),
                        containsString("<option value=\"MEDIA\">Media</option>"),
                        containsString("<option value=\"ALTA\">Alta</option>")
                )));
    }

    @Test
    public void postNuevaTareaConPrioridadLaGuarda() throws Exception {
        // GIVEN
        // Un usuario en la BD
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se crea una tarea con prioridad ALTA,
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar examen MADS")
                        .param("prioridad", "ALTA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea nueva queda guardada con esa prioridad.
        TareaData nueva = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Estudiar examen MADS"))
                .findFirst().orElseThrow();
        assertThat(nueva.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void getEditarTareaMuestraLaPrioridadActualSeleccionada() throws Exception {
        // GIVEN
        // Un usuario con una tarea de prioridad BAJA
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.BAJA);

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // el formulario de edición tiene el selector de prioridad con BAJA seleccionada.
        this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andExpect(content().string(allOf(
                        containsString("name=\"prioridad\""),
                        containsString("<option value=\"BAJA\" selected=\"selected\">Baja</option>"),
                        containsString("<option value=\"MEDIA\">Media</option>"),
                        containsString("<option value=\"ALTA\">Alta</option>")
                )));
    }

    @Test
    public void editarTareaCambiaLaPrioridad() throws Exception {
        // GIVEN
        // Un usuario con una tarea con la prioridad por defecto (MEDIA)
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Ver el comentario en el primer test
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se edita la tarea eligiendo la prioridad ALTA,
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("prioridad", "ALTA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN
        // la tarea queda guardada con la nueva prioridad.
        assertThat(tareaService.findById(tareaId).getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void losFormulariosDeTareaOfrecenSinPrioridad() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaPrioridad(tareaId, null);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // Al crear sale seleccionada «Sin prioridad»; al editar una tarea sin prioridad, también
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(content().string(allOf(
                        containsString("<option value=\"\" selected=\"selected\">Sin prioridad</option>"),
                        containsString("<option value=\"MEDIA\">Media</option>"))));
        this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andExpect(content().string(
                        containsString("<option value=\"\" selected=\"selected\">Sin prioridad</option>")));
    }

    @Test
    public void crearYEditarUnaTareaSinPrioridad() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar examen MADS")
                        .param("prioridad", ""))
                .andExpect(status().is3xxRedirection());
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("prioridad", ""))
                .andExpect(status().is3xxRedirection());

        TareaData nueva = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Estudiar examen MADS"))
                .findFirst().orElseThrow();
        assertThat(nueva.getPrioridad()).isNull();
        assertThat(tareaService.findById(tareaId).getPrioridad()).isNull();
    }

    @Test
    public void editarSinMandarLaPrioridadLaConserva() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche"))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.findById(tareaId).getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void listaTareasMuestraUnaTareaSinPrioridadSinEtiqueta() throws Exception {
        // Las dos tareas sin prioridad: no sale ninguna etiqueta de prioridad
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.allTareasUsuario(usuarioId).forEach(t -> tareaService.asignaPrioridad(t.getId(), null));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString(">Media</span>")))));
    }

    //
    // Fechas de inicio y de fin de las tareas
    //

    @Test
    public void nuevaTareaConFechasLasGuarda() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se crea una tarea con fecha de inicio y de fin (formato de <input type="date">)
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar examen MADS")
                        .param("fechaInicio", "2026-12-01")
                        .param("fechaFin", "2026-12-15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN la tarea nueva queda guardada con las dos fechas
        TareaData nueva = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Estudiar examen MADS"))
                .findFirst().orElseThrow();
        assertThat(nueva.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(nueva.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void nuevaTareaConFinAnteriorAlInicioNoSeCreaYMuestraElError() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se intenta crear una tarea con la fecha de fin anterior a la de inicio
        // THEN se vuelve al formulario con el error y con lo que se había escrito
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar examen MADS")
                        .param("fechaInicio", "2026-12-15")
                        .param("fechaFin", "2026-12-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("La fecha de fin no puede ser anterior a la de inicio"),
                        containsString("value=\"Estudiar examen MADS\""))));

        // y la tarea no se ha creado
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .extracting(TareaData::getTitulo).doesNotContain("Estudiar examen MADS");
    }

    @Test
    public void getNuevaTareaMuestraLosCamposDeFechaDeInicioYDeFin() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el formulario de nueva tarea tiene dos campos de fecha, opcionales
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<label for=\"fechaInicio\">Fecha de inicio:</label>");
        assertThat(html).contains("<label for=\"fechaFin\">Fecha de fin:</label>");
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaInicio\"");
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaFin\"");
    }

    @Test
    public void getEditarTareaMuestraLasFechasActuales() throws Exception {
        // GIVEN una tarea con fecha de inicio y de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el formulario de edición muestra las dos fechas en sus campos
        String html = this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaInicio\"[^>]*value=\"2026-12-01\"");
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaFin\"[^>]*value=\"2026-12-15\"");
    }

    @Test
    public void editarTareaCambiaYQuitaLasFechas() throws Exception {
        // GIVEN una tarea con fecha de inicio y de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se edita dejando vacía la fecha de inicio y cambiando la de fin
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("fechaInicio", "")
                        .param("fechaFin", "2026-12-20"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN la tarea queda sin fecha de inicio y con la nueva fecha de fin
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getFechaInicio()).isNull();
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    public void editarTareaConFinAnteriorAlInicioNoCambiaNadaYMuestraElError() throws Exception {
        // GIVEN una tarea con fecha de inicio y de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se edita con otro título y la fecha de fin anterior a la de inicio
        // THEN se vuelve al formulario con el error y con lo que se había escrito
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar la moto")
                        .param("fechaInicio", "2026-12-15")
                        .param("fechaFin", "2026-12-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("La fecha de fin no puede ser anterior a la de inicio"),
                        containsString("value=\"Lavar la moto\""))));

        // y la tarea no ha cambiado: ni el título ni las fechas
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getTitulo()).isEqualTo("Lavar coche");
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void listadoDeTareasMuestraLasFechasDeInicioYDeFin() throws Exception {
        // GIVEN una tarea con fecha de inicio y de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el listado muestra las fechas en formato dd/MM/yyyy
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("01/12/2026"),
                        containsString("15/12/2026"))));
    }

    @Test
    public void listadoDeTareasConUnaSolaFechaMuestraDesdeOHasta() throws Exception {
        // GIVEN una tarea con solo fecha de inicio y otra con solo fecha de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 1), null);
        Long otraId = tareaService.nuevaTareaUsuario(usuarioId, "Hacer la compra").getId();
        tareaService.asignaFechas(otraId, null, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el listado indica desde cuándo o hasta cuándo es cada una
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Desde 01/12/2026"),
                        containsString("Hasta 15/12/2026"))));
    }

    @Test
    public void detalleDeTareaMuestraSusFechas() throws Exception {
        // GIVEN una tarea con fecha de inicio y de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN el detalle de la tarea muestra sus fechas
        this.mockMvc.perform(get("/tareas/" + tareaId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("01/12/2026 → 15/12/2026")));
    }

    //
    // Tareas recurrentes
    //

    @Test
    public void getNuevaTareaMuestraElDesplegableDeRecurrencia() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el formulario de nueva tarea tiene un desplegable de recurrencia que por defecto no se repite
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<label for=\"recurrencia\">Se repite:</label>");
        assertThat(html).containsPattern("<select[^>]*name=\"recurrencia\"");
        assertThat(html).containsPattern("<option value=\"\"[^>]*>No se repite</option>");
        assertThat(html).containsPattern("<option value=\"DIARIA\"[^>]*>Diaria</option>");
        assertThat(html).containsPattern("<option value=\"SEMANAL\"[^>]*>Semanal</option>");
        assertThat(html).containsPattern("<option value=\"MENSUAL\"[^>]*>Mensual</option>");
        assertThat(html).doesNotContainPattern("<option[^>]*selected=\"selected\"[^>]*>(Diaria|Semanal|Mensual)</option>");
    }

    @Test
    public void nuevaTareaRecurrenteConFechaLaGuarda() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se crea una tarea semanal con fecha de fin
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("fechaFin", "2026-12-15")
                        .param("recurrencia", "SEMANAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN la tarea queda guardada como semanal
        TareaData nueva = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Sacar la basura"))
                .findFirst().orElseThrow();
        assertThat(nueva.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(nueva.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void nuevaTareaRecurrenteSinFechasNoSeCreaYMuestraElError() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se intenta crear una tarea diaria sin fechas
        // THEN se vuelve al formulario con el error, el título escrito y la recurrencia elegida
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("recurrencia", "DIARIA"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Una tarea recurrente necesita una fecha de inicio o de fin"),
                        containsString("value=\"Sacar la basura\""),
                        matchesPattern("(?s).*<option value=\"DIARIA\" selected=\"selected\">Diaria</option>.*"))));

        // y la tarea no se ha creado
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .extracting(TareaData::getTitulo).doesNotContain("Sacar la basura");
    }

    @Test
    public void getEditarTareaMuestraLaRecurrenciaActual() throws Exception {
        // GIVEN una tarea mensual
        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.MENSUAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN, THEN el formulario de edición tiene seleccionada la recurrencia mensual
        this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString("<option value=\"MENSUAL\" selected=\"selected\">Mensual</option>")));
    }

    @Test
    public void editarTareaCambiaYQuitaLaRecurrencia() throws Exception {
        // GIVEN una tarea con fecha de inicio
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se edita para que se repita cada día
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("fechaInicio", "2026-12-01")
                        .param("recurrencia", "DIARIA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN la tarea pasa a ser diaria
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.DIARIA);

        // WHEN se edita eligiendo «No se repite» (valor vacío)
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("fechaInicio", "2026-12-01")
                        .param("recurrencia", ""))
                .andExpect(status().is3xxRedirection());

        // THEN deja de repetirse
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
    }

    @Test
    public void editarTareaRecurrenteQuitandoLasFechasNoCambiaNadaYMuestraElError() throws Exception {
        // GIVEN una tarea semanal con fecha de inicio
        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(ids.get("usuarioId"));

        // WHEN se edita con otro título, sin fechas y manteniendo la recurrencia
        // THEN se vuelve al formulario con el error y lo que se había escrito
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar la moto")
                        .param("fechaInicio", "")
                        .param("recurrencia", "SEMANAL"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Una tarea recurrente necesita una fecha de inicio o de fin"),
                        containsString("value=\"Lavar la moto\""))));

        // y la tarea no ha cambiado: ni el título, ni la fecha, ni la recurrencia
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getTitulo()).isEqualTo("Lavar coche");
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
    }

    @Test
    public void listadoYDetalleMuestranElIndicadorDeRecurrencia() throws Exception {
        // GIVEN una tarea semanal y otra que no se repite
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el listado muestra «↻ Semanal» con su explicación, una sola vez (la otra tarea no se repite)
        String listado = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(listado).containsPattern("<span[^>]*title=\"Se repite cada semana\"[^>]*aria-label=\"Se repite cada semana\"[^>]*>↻ Semanal</span>");
        assertThat(listado.split("↻ ", -1)).hasSize(2);

        // y el detalle de la tarea también
        this.mockMvc.perform(get("/tareas/" + tareaId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("↻ Semanal")));
    }

    @Test
    public void indicadorDeRecurrenciaDiariaYMensual() throws Exception {
        // GIVEN una tarea diaria y otra mensual
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long diariaId = ids.get("tareaId");
        tareaService.asignaFechas(diariaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(diariaId, RecurrenciaTareaEnum.DIARIA);
        Long mensualId = tareaService.nuevaTareaUsuario(usuarioId, "Pagar el alquiler").getId();
        tareaService.asignaFechas(mensualId, null, LocalDate.of(2026, 12, 5));
        tareaService.asignaRecurrencia(mensualId, RecurrenciaTareaEnum.MENSUAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN cada indicador explica cada cuánto se repite
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("title=\"Se repite cada día\""),
                        containsString("↻ Diaria"),
                        containsString("title=\"Se repite cada mes\""),
                        containsString("↻ Mensual"))));
    }

    @Test
    public void completarDesdeElListadoUnaTareaRecurrenteCreaLaSiguienteYLoAvisa() throws Exception {
        // GIVEN una tarea semanal con fecha de fin
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 15));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se marca como hecha desde el desplegable de estado
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(flash().attribute("mensaje", "Se ha creado la siguiente repetición de «Lavar coche»"));

        // THEN la original queda hecha y sin recurrencia, y hay una nueva por hacer una semana después
        TareaData original = tareaService.findById(tareaId);
        assertThat(original.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(original.getRecurrencia()).isNull();
        TareaData siguiente = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Lavar coche") && !t.getId().equals(tareaId))
                .findFirst().orElseThrow();
        assertThat(siguiente.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(siguiente.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(siguiente.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
    }

    @Test
    public void completarDesdeElListadoUnaTareaNoRecurrenteMantieneElMensajeDeSiempre() throws Exception {
        // GIVEN una tarea que no se repite
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN se marca como hecha
        // THEN sale el mensaje de siempre y no se crea ninguna otra tarea
        int antes = tareaService.allTareasUsuario(usuarioId).size();
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Estado de la tarea modificado correctamente"));
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(antes);
    }

    //
    // Buscador de tareas
    //

    @Test
    public void listaTareasFiltraPorElTextoBuscadoYLoMuestraEnLaCaja() throws Exception {
        // GIVEN
        // Un usuario con las tareas "Lavar coche" y "Renovar DNI"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se pide el listado buscando "COCHE",
        // THEN
        // solo sale "Lavar coche" y la caja de búsqueda tiene el texto buscado.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("buscar", "COCHE"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("Renovar DNI")),
                        containsString("type=\"search\""),
                        containsString("aria-label=\"Buscar tareas\""),
                        containsString("name=\"buscar\" value=\"COCHE\""))));
    }

    @Test
    public void listaTareasSinBusquedaMuestraLaCajaVacia() throws Exception {
        // GIVEN
        // Un usuario con dos tareas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se pide el listado sin buscar nada,
        // THEN
        // salen las dos tareas y la caja de búsqueda está, vacía.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("Renovar DNI"),
                        containsString("placeholder=\"Buscar tareas…\""),
                        not(containsString("No hay tareas que coincidan")))));
    }

    // Devuelve el formulario del HTML cuyo action es la url indicada (desde <form hasta </form>)
    private String formularioConAction(String html, String url) {
        int i = html.indexOf("action=\"" + url + "\"");
        assertThat(i).as("formulario con action " + url).isGreaterThanOrEqualTo(0);
        int inicio = html.lastIndexOf("<form", i);
        return html.substring(inicio, html.indexOf("</form>", i));
    }

    @Test
    public void listaTareasConBusquedaLaEnviaEnLosFormulariosDeCadaTareaYEnDeshacer() throws Exception {
        // GIVEN
        // Un usuario con "Lavar coche" y "Renovar DNI" que ha borrado otra tarea
        // (así el listado tiene el formulario de Deshacer)
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        Long borrada = tareaService.nuevaTareaUsuario(usuarioId, "Tarea borrada").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post("/tareas/" + borrada + "/borrar").session(sesion));

        // WHEN
        // se pide el listado buscando "coche",
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas").session(sesion)
                        .param("buscar", "coche"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // los formularios de la tarea (estado, estrella y borrar) y el de Deshacer
        // llevan la búsqueda como campo oculto.
        String oculto = "type=\"hidden\" name=\"buscar\" value=\"coche\"";
        assertThat(formularioConAction(html, "/tareas/" + tareaId + "/estado")).contains(oculto);
        assertThat(formularioConAction(html, "/tareas/" + tareaId + "/destacada")).contains(oculto);
        assertThat(formularioConAction(html, "/tareas/" + tareaId + "/borrar")).contains(oculto);
        assertThat(formularioConAction(html, "/usuarios/" + usuarioId + "/tareas/deshacer-borrado")).contains(oculto);
    }

    @Test
    public void listaTareasSinBusquedaNoEnviaElCampoOculto() throws Exception {
        // GIVEN
        // Un usuario con dos tareas
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN
        // sin búsqueda, los formularios de las tareas no llevan el campo oculto buscar.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("type=\"hidden\" name=\"buscar\""))));
    }

    @Test
    public void cambiarEstadoTareaConservaLaBusqueda() throws Exception {
        // GIVEN
        // El listado buscando "coche", con "Lavar coche"
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se pasa la tarea a En progreso desde ese listado,
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado")
                        .param("estado", "IN_PROGRESS")
                        .param("buscar", "coche"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve al listado con la misma búsqueda.
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?buscar=coche"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
    }

    @Test
    public void destacarTareaConservaLaBusquedaYElFiltroDeEstado() throws Exception {
        // GIVEN
        // El listado filtrado por Por hacer y buscando "coche", con "Lavar coche"
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se destaca la tarea desde ese listado,
        this.mockMvc.perform(post("/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true")
                        .param("filtroEstado", "TODO")
                        .param("buscar", "coche"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve al listado con el mismo estado y la misma búsqueda.
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?estado=TODO&buscar=coche"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();
    }

    @Test
    public void borrarYDeshacerConservanLaBusqueda() throws Exception {
        // GIVEN
        // El listado buscando "coche", con "Lavar coche"
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        MockHttpSession sesion = new MockHttpSession();

        // WHEN
        // se borra la tarea desde ese listado,
        this.mockMvc.perform(post("/tareas/" + tareaId + "/borrar").session(sesion)
                        .param("buscar", "coche"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve al listado con la misma búsqueda,
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?buscar=coche"));

        // WHEN
        // y al deshacer el borrado desde ese listado,
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/deshacer-borrado").session(sesion)
                        .param("buscar", "coche"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // también vuelve con la misma búsqueda y la tarea recuperada.
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas?buscar=coche"))
                .andExpect(flash().attribute("mensaje", "Tarea «Lavar coche» recuperada"));
    }

    @Test
    public void listaTareasBuscandoSinResultadosMuestraElMensajeYQuitarBusqueda() throws Exception {
        // GIVEN
        // Un usuario con las tareas "Lavar coche" y "Renovar DNI", destacada la primera
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaDestacada(ids.get("tareaId"), true);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        // se busca un texto que no tiene ninguna tarea, filtrando también por
        // Por hacer y solo destacadas,
        // THEN
        // sale el mensaje de la búsqueda (y no el del estado) con el enlace Quitar
        // búsqueda, que vuelve al listado con el resto de filtros activos.
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                        .param("estado", "TODO")
                        .param("destacadas", "true")
                        .param("buscar", "piscina"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No hay tareas que coincidan con «piscina»."),
                        not(containsString("No hay tareas en estado")),
                        containsString("href=\"/usuarios/" + usuarioId + "/tareas?destacadas=true&amp;estado=TODO\""),
                        containsString(">Quitar búsqueda</a>"))));
    }

    @Test
    public void calendarioDelUsuarioMuestraElMesYSusTareasConFechas() throws Exception {
        // GIVEN una tarea del 3 al 5 de diciembre
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN el calendario de diciembre muestra el mes y la tarea
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Diciembre de 2026"),
                        containsString("Lavar coche"))));
    }

    @Test
    public void calendarioDelUsuarioNoMuestraAvataresDeResponsables() throws Exception {
        // GIVEN una tarea personal con fechas en diciembre
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 3), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN las tareas personales no llevan avatares: los responsables son cosa del equipo
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        not(containsString("avatares-responsables")),
                        not(containsString("avatar-sin-asignar")))));
    }

    @Test
    public void calendarioDelUsuarioColoreaCadaTareaConElColorDeSuCategoria() throws Exception {
        // GIVEN una tarea con fechas en diciembre y la categoría «Casa», roja
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long casaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa", ColorCategoriaEnum.ROJO).getId();
        tareaService.asignaCategorias(ids.get("tareaId"), Set.of(casaId));
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 3), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN la tarea lleva el color de su categoría
        assertThat(html).containsPattern("class=\"calendario-tarea[^\"]*\"[^>]*style=\"--color-categoria: "
                + ColorCategoriaEnum.ROJO.getHex() + "\"");
    }

    @Test
    public void calendarioDelUsuarioDibujaUnaTareaDeVariosDiasComoUnaSolaBarra() throws Exception {
        // GIVEN una tarea del martes 22 al viernes 25 de diciembre
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 25));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN en la cuadrícula hay una sola barra, que empieza el martes y ocupa cuatro columnas,
        // en vez de una etiqueta repetida en cada día (la Agenda del móvil la sigue poniendo en cada día)
        assertThat(html).containsPattern("class=\"calendario-barra[^\"]*\"[^>]*style=\"grid-column: 2 / span 4; grid-row: 2\"");
        assertThat(html.split("draggable=\"true\"", -1)).hasSize(2);
    }

    @Test
    public void calendarioDeOtroUsuarioDevuelveUnauthorized() throws Exception {
        // GIVEN un usuario con tareas y otro usuario logeado
        Map<String, Long> ids = addUsuarioTareasBD();
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("123");
        Long otroId = usuarioService.registrar(otro).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);

        // WHEN, THEN no puede ver su calendario
        this.mockMvc.perform(get("/usuarios/" + ids.get("usuarioId") + "/calendario"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void calendarioSinMesMuestraElMesActual() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El título lleva el año actual y el día de hoy está marcado
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString(" de " + LocalDate.now().getYear()),
                        containsString("aria-current=\"date\""))));
    }

    @Test
    public void elMenuTieneUnEnlaceAlCalendario() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El menú lateral enlaza con el calendario del usuario
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<a[^>]*href=\"/usuarios/" + usuarioId + "/calendario\"[^>]*>Calendario</a>");
    }

    @Test
    public void elListadoDeTareasTieneElBotonParaCambiarAlCalendario() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El selector de vista marca «Lista» y enlaza con el calendario
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<a[^>]*aria-current=\"page\"[^>]*>Lista</a>");
        assertThat(html).containsPattern("<a[^>]*class=\"[^\"]*selector-vista-opcion[^\"]*\"[^>]*href=\"/usuarios/"
                + usuarioId + "/calendario\"[^>]*>Calendario</a>");
    }

    @Test
    public void elCalendarioTieneElBotonParaVolverALaLista() throws Exception {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El selector de vista marca «Calendario» y enlaza con la lista
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<a[^>]*class=\"[^\"]*selector-vista-opcion[^\"]*\"[^>]*aria-current=\"page\"[^>]*>Calendario</a>");
        assertThat(html).containsPattern("<a[^>]*class=\"[^\"]*selector-vista-opcion[^\"]*\"[^>]*href=\"/usuarios/"
                + usuarioId + "/tareas\"[^>]*>Lista</a>");
    }

    // Las tareas sin hacer con la fecha de fin pasada salen marcadas como vencidas; las de hoy, «Vence hoy»
    @Test
    public void laListaMarcaLasTareasVencidasYLasQueVencenHoy() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        java.time.LocalDate hoy = java.time.LocalDate.now();
        Long vencida = ids.get("tareaId");
        tareaService.asignaFechas(vencida, hoy.minusDays(5), hoy.minusDays(1));
        Long hecha = tareaService.nuevaTareaUsuario(usuarioId, "Pagar la luz").getId();
        tareaService.asignaFechas(hecha, hoy.minusDays(5), hoy.minusDays(1));
        tareaService.cambiaEstadoTarea(hecha, madstodolist.model.EstadoTareaEnum.DONE);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas?completadas=true"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsOnlyOnce(">Vencida<").doesNotContain(">Vence hoy<");

        tareaService.asignaFechas(vencida, hoy.minusDays(5), hoy);
        html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains(">Vence hoy<").doesNotContain(">Vencida<");
    }

    // El selector de la fecha de fin no deja elegir días anteriores a la fecha de inicio (min)
    @Test
    public void laFechaDeFinNoDejaElegirDiasAnterioresAlInicio() throws Exception {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        java.util.regex.Pattern campoFin = java.util.regex.Pattern.compile("<input[^>]*id=\"fechaFin\"[^>]*>");

        // Sin fecha de inicio, sin mínimo
        String html = this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andReturn().getResponse().getContentAsString();
        java.util.regex.Matcher m = campoFin.matcher(html);
        assertThat(m.find()).isTrue();
        assertThat(m.group()).doesNotContain("min=");

        // Con fecha de inicio, el mínimo es ese día
        tareaService.asignaFechas(tareaId, java.time.LocalDate.of(2026, 12, 1), null);
        html = this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andReturn().getResponse().getContentAsString();
        m = campoFin.matcher(html);
        assertThat(m.find()).isTrue();
        assertThat(m.group()).contains("min=\"2026-12-01\"");
    }
}
