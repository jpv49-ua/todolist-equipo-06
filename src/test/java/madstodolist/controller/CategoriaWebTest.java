package madstodolist.controller;

import java.util.Set;
import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.model.ColorCategoriaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Tests web de las categorías de tareas: gestión de categorías,
// columna "Categoría" del listado y filtro por categoría
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CategoriaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private CategoriaService categoriaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    Long addUsuarioBD(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    //
    // Página "Mis categorías"
    //

    @Test
    public void listaCategoriasMuestraLasCategoriasDelUsuario() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Mis categorías"),
                        containsString("Trámites"))));
    }

    @Test
    public void listaCategoriasSinLoginDevuelve401() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/categorias").param("nombre", "Casa"))
                .andExpect(status().isUnauthorized());
        assertThat(categoriaService.allCategoriasUsuario(usuarioId)).isEmpty();
    }

    @Test
    public void crearCategoriaRedirigeALaListaYLaGuarda() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/categorias").param("nombre", "Casa"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/categorias"));

        assertThat(categoriaService.allCategoriasUsuario(usuarioId)).hasSize(1);
    }

    @Test
    public void crearCategoriaRepetidaMuestraError() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/categorias").param("nombre", "casa"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));

        assertThat(categoriaService.allCategoriasUsuario(usuarioId)).hasSize(1);
    }

    @Test
    public void borrarCategoriaPropiaRedirigeYLaBorra() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/categorias/" + categoriaId + "/borrar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/categorias"));

        assertThat(categoriaService.findById(categoriaId)).isNull();
    }

    @Test
    public void borrarCategoriaDeOtroUsuarioDevuelve401() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long otroId = addUsuarioBD("otro@ua");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);

        this.mockMvc.perform(post("/categorias/" + categoriaId + "/borrar"))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/categorias/999999/borrar"))
                .andExpect(status().isNotFound());

        assertThat(categoriaService.findById(categoriaId)).isNotNull();
    }

    //
    // Columna "Categoría" y filtro en el listado de tareas personales
    //

    @Test
    public void listadoTareasMuestraLaColumnaCategoria() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        tareaService.asignaCategorias(tareaId, Set.of(categoriaId));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<th>Categoría</th>"),
                        containsString("Trámites"))));
    }

    @Test
    public void listadoTareasFiltraPorCategoria() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long renovar = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        tareaService.asignaCategorias(renovar, Set.of(categoriaId));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas").param("categoria", categoriaId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Renovar DNI"),
                        not(containsString("Lavar coche")))));

        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(
                        containsString("Renovar DNI"),
                        containsString("Lavar coche"))));
    }

    @Test
    public void listadoTareasFiltraPorCategoriaConUnDesplegableYCasillasDeDestacadasYCompletadas() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        String base = "/usuarios/" + usuarioId + "/tareas";

        // Sin filtros: un único formulario con el desplegable ("Todas las categorías" y una opción
        // por categoría, sin un botón por categoría) y las casillas de destacadas y completadas desmarcadas
        String html = this.mockMvc.perform(get(base)).andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<form class=\"chips\" method=\"get\"[^>]*action=\"" + base + "\"");
        assertThat(html).containsPattern("<select[^>]*name=\"categoria\"");
        assertThat(html).contains("<option value=\"\">Todas las categorías</option>");
        assertThat(html).contains("<option value=\"" + categoriaId + "\">Trámites</option>");
        assertThat(html).doesNotContain("href=\"" + base + "?categoria=");
        assertThat(html).containsPattern("<input[^>]*type=\"checkbox\"[^>]*name=\"destacadas\"[^>]*value=\"true\"");
        assertThat(html).containsPattern("<input[^>]*type=\"checkbox\"[^>]*name=\"completadas\"[^>]*value=\"true\"");
        assertThat(html).doesNotContain("checked=\"checked\"");

        // Con una categoría elegida: aparece seleccionada
        html = this.mockMvc.perform(get(base).param("categoria", categoriaId.toString()))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<option value=\"" + categoriaId + "\" selected=\"selected\">Trámites</option>");

        // Con solo destacadas y completadas activos: las dos casillas están marcadas
        html = this.mockMvc.perform(get(base).param("destacadas", "true").param("completadas", "true"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("name=\"destacadas\"[^>]*checked=\"checked\"");
        assertThat(html).containsPattern("name=\"completadas\"[^>]*checked=\"checked\"");
    }

    @Test
    public void nuevaTareaConCategoriaLaAsigna() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El formulario ofrece las categorías del usuario
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andExpect(content().string(containsString("Casa")));

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Lavar coche")
                        .param("categoriaIds", categoriaId.toString()))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.allTareasUsuario(usuarioId, categoriaId)).hasSize(1);
    }

    @Test
    public void editarTareaCambiaSuCategoria() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche").getId();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andExpect(content().string(containsString("Casa")));

        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("categoriaIds", categoriaId.toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).containsExactly(categoriaId);

        // Y se puede dejar sin categoría
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                        .param("titulo", "Lavar coche")
                        .param("categoriaIds", ""))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).isEmpty();
    }

    //
    // Categorías de equipo
    //

    @Test
    public void categoriasDeEquipoSoloParaMiembros() throws Exception {
        Long miembroId = addUsuarioBD("user@ua");
        Long otroId = addUsuarioBD("otro@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, miembroId);
        categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina");

        when(managerUserSession.usuarioLogeado()).thenReturn(miembroId);
        this.mockMvc.perform(get("/equipos/" + equipoId + "/categorias"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Categorías del equipo Piso compartido"),
                        containsString("Cocina"))));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/categorias").param("nombre", "Baño"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/categorias"));
        assertThat(categoriaService.allCategoriasEquipo(equipoId)).hasSize(2);

        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);
        this.mockMvc.perform(get("/equipos/" + equipoId + "/categorias"))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/equipos/" + equipoId + "/categorias").param("nombre", "Salón"))
                .andExpect(status().isUnauthorized());
        assertThat(categoriaService.allCategoriasEquipo(equipoId)).hasSize(2);
    }

    @Test
    public void detalleEquipoMuestraYFiltraPorCategoria() throws Exception {
        Long miembroId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, miembroId);
        Long platos = tareaService.nuevaTareaEquipo(equipoId, miembroId, "Limpiar los platos").getId();
        tareaService.nuevaTareaEquipo(equipoId, null, "Pagar la luz");
        Long cocina = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();
        tareaService.asignaCategorias(platos, Set.of(cocina));
        when(managerUserSession.usuarioLogeado()).thenReturn(miembroId);

        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(content().string(allOf(
                        containsString("Limpiar los platos"),
                        containsString("Pagar la luz"),
                        containsString("Cocina"))));

        this.mockMvc.perform(get("/equipos/" + equipoId).param("categoria", cocina.toString()))
                .andExpect(content().string(allOf(
                        containsString("Limpiar los platos"),
                        not(containsString("Pagar la luz")))));
    }

    @Test
    public void nuevaYEditarTareaDeEquipoConCategoria() throws Exception {
        Long miembroId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, miembroId);
        Long cocina = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(miembroId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(content().string(containsString("Cocina")));

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Limpiar los platos")
                        .param("categoriaIds", cocina.toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.allTareasEquipo(equipoId, cocina)).hasSize(1);

        Long tareaId = tareaService.allTareasEquipo(equipoId).get(0).getId();
        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(content().string(containsString("Cocina")));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Limpiar los platos")
                        .param("categoriaIds", ""))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).isEmpty();
    }

    //
    // Color de las categorías
    //

    @Test
    public void crearCategoriaConColorYMostrarloEnLosListados() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // El formulario de crear categoría ofrece los colores
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andExpect(content().string(allOf(
                        containsString("Rojo"),
                        containsString("Verde"))));

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/categorias")
                        .param("nombre", "Coche").param("color", "ROJO"))
                .andExpect(status().is3xxRedirection());

        Long categoriaId = categoriaService.allCategoriasUsuario(usuarioId).get(0).getId();
        assertThat(categoriaService.findById(categoriaId).getColor()).isEqualTo(ColorCategoriaEnum.ROJO);
        tareaService.asignaCategorias(tareaId, Set.of(categoriaId));

        // La categoría se pinta con su color en la página de categorías y en la columna del listado
        String rojo = "background-color: " + ColorCategoriaEnum.ROJO.getHex();
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andExpect(content().string(containsString(rojo)));
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(containsString(rojo)));
    }

    @Test
    public void crearCategoriaConColorInvalidoDevuelve400() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/categorias")
                        .param("nombre", "Coche").param("color", "FUCSIA"))
                .andExpect(status().isBadRequest());
        assertThat(categoriaService.allCategoriasUsuario(usuarioId)).isEmpty();
    }

    @Test
    public void elFormularioOfreceMuestrasDeColorConGrisMarcado() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // Cada color se elige con un radio cuya etiqueta es una muestra pintada de ese color
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("<select");
        for (ColorCategoriaEnum color : ColorCategoriaEnum.values()) {
            assertThat(html).containsPattern(
                    "<input[^>]*type=\"radio\"[^>]*name=\"color\"[^>]*value=\"" + color.name() + "\"");
            assertThat(html).containsPattern(
                    "<label[^>]*class=\"muestra-color\"[^>]*style=\"background-color: " + color.getHex() + "\"");
        }
        assertThat(html).containsPattern("<input[^>]*value=\"GRIS\"[^>]*checked");
        assertThat(html).doesNotContainPattern("<input[^>]*value=\"AZUL\"[^>]*checked");
    }

    @Test
    public void lasMuestrasDeColorEstanEnUnDesplegableQueMuestraElColorElegido() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andReturn().getResponse().getContentAsString();

        // Un botón de desplegable enseña el color elegido (gris al principio)
        // y las muestras van dentro del menú del desplegable
        assertThat(html).containsPattern(
                "<button[^>]*dropdown-toggle[^>]*>\\s*<span[^>]*id=\"color-elegido\"[^>]*style=\"background-color: "
                        + ColorCategoriaEnum.GRIS.getHex() + "\"");
        assertThat(html).containsPattern("(?s)<div[^>]*dropdown-menu[^>]*>.*<input[^>]*name=\"color\"");
    }

    @Test
    public void elDesplegableDeColorSeAbreHaciaAbajoConLosColoresEnColumna() throws Exception {
        Long usuarioId = addUsuarioBD("user@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias"))
                .andReturn().getResponse().getContentAsString();

        // Bootstrap no lo recoloca: siempre sale debajo del botón, aunque falte sitio
        assertThat(html).containsPattern("<button[^>]*id=\"boton-color\"[^>]*data-bs-display=\"static\"");
        // Los colores van uno debajo de otro
        assertThat(html).containsPattern("<div[^>]*class=\"selector-color[^\"]*flex-column[^\"]*\"");
    }

    @Test
    public void detalleEquipoMuestraElColorDeLaCategoria() throws Exception {
        Long miembroId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, miembroId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        Long cocina = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina", ColorCategoriaEnum.VERDE).getId();
        tareaService.asignaCategorias(tareaId, Set.of(cocina));
        when(managerUserSession.usuarioLogeado()).thenReturn(miembroId);

        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(content().string(containsString("background-color: " + ColorCategoriaEnum.VERDE.getHex())));
    }
}
