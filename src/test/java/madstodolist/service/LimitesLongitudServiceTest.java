package madstodolist.service;

import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Títulos y nombres de como mucho 255 caracteres (lo que cabe en su columna) y descripciones de
// como mucho 10000. Pasarse da un error con mensaje, que el formulario muestra, en lugar de un 500
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class LimitesLongitudServiceTest {

    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @Autowired private HitoService hitoService;
    @Autowired private RolEquipoService rolEquipoService;
    @Autowired private CategoriaService categoriaService;

    private static final String LARGO_255 = "a".repeat(Textos.MAX_NOMBRE);
    private static final String LARGO_256 = "a".repeat(Textos.MAX_NOMBRE + 1);

    private Long usuario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void losLimitesSonLosDeLasColumnas() {
        assertThat(Textos.MAX_NOMBRE).isEqualTo(255);
        assertThat(Textos.MAX_DESCRIPCION).isEqualTo(10000);
    }

    @Test
    public void elTituloDeUnaTareaTieneComoMucho255Caracteres() {
        Long ana = usuario();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long tarea = tareaService.nuevaTareaUsuario(ana, LARGO_255).getId();
        Long deEquipo = tareaService.nuevaTareaEquipo(equipo, ana, LARGO_255).getId();

        assertThatThrownBy(() -> tareaService.nuevaTareaUsuario(ana, LARGO_256))
                .isInstanceOf(TareaServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipo, ana, LARGO_256))
                .isInstanceOf(TareaServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> tareaService.modificaTarea(tarea, LARGO_256))
                .isInstanceOf(TareaServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> tareaService.modificaTareaEquipo(deEquipo, LARGO_256, java.util.List.of()))
                .isInstanceOf(TareaServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> tareaService.compruebaTextos(LARGO_256, null))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void laDescripcionDeUnaTareaTieneComoMucho10000Caracteres() {
        Long ana = usuario();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Tarea").getId();
        tareaService.asignaDescripcion(tarea, "d".repeat(Textos.MAX_DESCRIPCION));

        assertThatThrownBy(() -> tareaService.asignaDescripcion(tarea, "d".repeat(Textos.MAX_DESCRIPCION + 1)))
                .isInstanceOf(TareaServiceException.class).hasMessageContaining("10000 caracteres");
        assertThatThrownBy(() -> tareaService.compruebaTextos("Tarea", "d".repeat(Textos.MAX_DESCRIPCION + 1)))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void losNombresDeEquiposHitosCategoriasYRolesTienenComoMucho255Caracteres() {
        Long ana = usuario();
        Long equipo = equipoService.crearEquipo(LARGO_255, ana).getId();
        assertThatThrownBy(() -> equipoService.crearEquipo(LARGO_256, ana))
                .isInstanceOf(EquipoServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> equipoService.modificarNombreEquipo(equipo, LARGO_256))
                .isInstanceOf(EquipoServiceException.class).hasMessageContaining("255 caracteres");

        hitoService.nuevoHito(equipo, LARGO_255, null, null);
        assertThatThrownBy(() -> hitoService.nuevoHito(equipo, LARGO_256, null, null))
                .isInstanceOf(HitoServiceException.class).hasMessageContaining("255 caracteres");
        assertThatThrownBy(() -> hitoService.nuevoHito(equipo, "Beta", "d".repeat(Textos.MAX_DESCRIPCION + 1), null))
                .isInstanceOf(HitoServiceException.class).hasMessageContaining("10000 caracteres");

        categoriaService.nuevaCategoriaEquipo(equipo, LARGO_255);
        assertThatThrownBy(() -> categoriaService.nuevaCategoriaEquipo(equipo, LARGO_256))
                .isInstanceOf(CategoriaServiceException.class).hasMessageContaining("255 caracteres");

        rolEquipoService.crearRol(equipo, LARGO_255);
        assertThatThrownBy(() -> rolEquipoService.crearRol(equipo, LARGO_256))
                .isInstanceOf(RolEquipoServiceException.class).hasMessageContaining("255 caracteres");
    }
}
