package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.Set;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class CategoriaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    @Autowired
    CategoriaService categoriaService;

    Long addUsuarioBD(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void nuevaCategoriaUsuarioAparaceEnSusCategoriasOrdenadas() {
        // GIVEN un usuario
        Long usuarioId = addUsuarioBD("user@ua");

        // WHEN crea dos categorías
        CategoriaData tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "  Trámites ");
        categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");

        // THEN se guardan sin espacios y se listan ordenadas por nombre
        assertThat(tramites.getId()).isNotNull();
        assertThat(tramites.getNombre()).isEqualTo("Trámites");
        assertThat(tramites.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(categoriaService.allCategoriasUsuario(usuarioId))
                .extracting(CategoriaData::getNombre).containsExactly("Casa", "Trámites");
    }

    @Test
    public void lasCategoriasDeUnUsuarioNoLasVeOtro() {
        Long usuarioId = addUsuarioBD("user@ua");
        Long otroId = addUsuarioBD("otro@ua");

        categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");

        assertThat(categoriaService.allCategoriasUsuario(otroId)).isEmpty();
        // Y otro usuario puede tener una categoría con el mismo nombre
        categoriaService.nuevaCategoriaUsuario(otroId, "Casa");
        assertThat(categoriaService.allCategoriasUsuario(otroId)).hasSize(1);
    }

    @Test
    public void nuevaCategoriaConNombreVacioLanzaExcepcion() {
        Long usuarioId = addUsuarioBD("user@ua");

        assertThatThrownBy(() -> categoriaService.nuevaCategoriaUsuario(usuarioId, "   "))
                .isInstanceOf(CategoriaServiceException.class);
        assertThatThrownBy(() -> categoriaService.nuevaCategoriaUsuario(usuarioId, null))
                .isInstanceOf(CategoriaServiceException.class);
    }

    @Test
    public void nuevaCategoriaRepetidaLanzaExcepcion() {
        Long usuarioId = addUsuarioBD("user@ua");
        categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");

        assertThatThrownBy(() -> categoriaService.nuevaCategoriaUsuario(usuarioId, "casa"))
                .isInstanceOf(CategoriaServiceException.class);
    }

    @Test
    public void nuevaCategoriaDeUsuarioInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> categoriaService.nuevaCategoriaUsuario(999999L, "Casa"))
                .isInstanceOf(CategoriaServiceException.class);
    }

    @Test
    public void nuevaCategoriaEquipo() {
        // GIVEN un equipo
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();

        // WHEN se crea una categoría para él
        CategoriaData categoria = categoriaService.nuevaCategoriaEquipo(equipoId, "Backend");

        // THEN pertenece al equipo y aparece en sus categorías
        assertThat(categoria.getEquipoId()).isEqualTo(equipoId);
        assertThat(categoria.getUsuarioId()).isNull();
        assertThat(categoriaService.allCategoriasEquipo(equipoId)).containsExactly(categoria);
        assertThatThrownBy(() -> categoriaService.nuevaCategoriaEquipo(equipoId, "BACKEND"))
                .isInstanceOf(CategoriaServiceException.class);
        assertThatThrownBy(() -> categoriaService.nuevaCategoriaEquipo(999999L, "Backend"))
                .isInstanceOf(CategoriaServiceException.class);
    }

    @Test
    public void findByIdDevuelveLaCategoriaONull() {
        Long usuarioId = addUsuarioBD("user@ua");
        CategoriaData categoria = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");

        assertThat(categoriaService.findById(categoria.getId()).getNombre()).isEqualTo("Casa");
        assertThat(categoriaService.findById(999999L)).isNull();
    }

    @Test
    public void borrarCategoriaDejaSusTareasSinCategoria() {
        // GIVEN una tarea con categoría
        Long usuarioId = addUsuarioBD("user@ua");
        CategoriaData categoria = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        tareaService.asignaCategorias(tarea.getId(), Set.of(categoria.getId()));

        // WHEN se borra la categoría
        categoriaService.borraCategoria(categoria.getId());

        // THEN la categoría ya no existe y la tarea sigue, sin categoría
        assertThat(categoriaService.allCategoriasUsuario(usuarioId)).isEmpty();
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getCategoriaIds()).isEmpty();
    }

    @Test
    public void borrarCategoriaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> categoriaService.borraCategoria(999999L))
                .isInstanceOf(CategoriaServiceException.class);
    }

    //
    // Color de las categorías
    //

    @Test
    public void nuevaCategoriaConColorGuardaElColor() {
        Long usuarioId = addUsuarioBD("user@ua");

        CategoriaData categoria = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trabajo", ColorCategoriaEnum.AZUL);

        assertThat(categoria.getColor()).isEqualTo(ColorCategoriaEnum.AZUL);
        assertThat(categoriaService.findById(categoria.getId()).getColor()).isEqualTo(ColorCategoriaEnum.AZUL);
    }

    @Test
    public void nuevaCategoriaSinColorQuedaEnGris() {
        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();

        assertThat(categoriaService.nuevaCategoriaUsuario(usuarioId, "Ocio", null).getColor())
                .isEqualTo(ColorCategoriaEnum.GRIS);
        assertThat(categoriaService.nuevaCategoriaEquipo(equipoId, "Backend", null).getColor())
                .isEqualTo(ColorCategoriaEnum.GRIS);
    }

    @Test
    public void laTareaConoceElColorDeSuCategoria() {
        Long usuarioId = addUsuarioBD("user@ua");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Coche", ColorCategoriaEnum.ROJO).getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche").getId();
        tareaService.asignaCategorias(tareaId, Set.of(categoriaId));

        assertThat(tareaService.findById(tareaId).getCategorias()).extracting(CategoriaData::getColor).containsExactly(ColorCategoriaEnum.ROJO);
    }
}
