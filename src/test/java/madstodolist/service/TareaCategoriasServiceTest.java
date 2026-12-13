package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Una tarea puede tener varias categorías, como una issue de GitHub tiene varias labels
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaCategoriasServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    EquipoService equipoService;

    private Long addUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void unaTareaPuedeTenerVariasCategoriasOrdenadasPorNombre() {
        Long usuarioId = addUsuario("user@ua");
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();

        tareaService.asignaCategorias(tareaId, Set.of(tramites, casa));

        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getCategoriaIds()).containsExactlyInAnyOrder(tramites, casa);
        assertThat(tarea.getCategorias()).extracting(CategoriaData::getNombre).containsExactly("Casa", "Trámites");
    }

    @Test
    public void asignarCategoriasSustituyeLasAnterioresYVacioLasQuita() {
        Long usuarioId = addUsuario("user@ua");
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.asignaCategorias(tareaId, Set.of(tramites, casa));

        tareaService.asignaCategorias(tareaId, Set.of(casa));
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).containsExactly(casa);

        tareaService.asignaCategorias(tareaId, Set.of());
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).isEmpty();
        tareaService.asignaCategorias(tareaId, null);
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).isEmpty();
    }

    @Test
    public void noSeAceptaUnaCategoriaDeOtroDuenoYNoSeCambiaNada() {
        Long usuarioId = addUsuario("user@ua");
        Long otroId = addUsuario("otro@ua");
        Long mia = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long ajena = categoriaService.nuevaCategoriaUsuario(otroId, "Ajena").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.asignaCategorias(tareaId, Set.of(mia));

        assertThatThrownBy(() -> tareaService.asignaCategorias(tareaId, Set.of(mia, ajena)))
                .isInstanceOf(TareaServiceException.class);
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).containsExactly(mia);
    }

    @Test
    public void elFiltroEncuentraLaTareaPorCualquieraDeSusCategorias() {
        Long usuarioId = addUsuario("user@ua");
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long dni = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        Long luz = tareaService.nuevaTareaUsuario(usuarioId, "Pagar la luz").getId();
        tareaService.asignaCategorias(dni, Set.of(tramites, casa));
        tareaService.asignaCategorias(luz, Set.of(casa));

        assertThat(tareaService.allTareasUsuario(usuarioId, tramites))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
        assertThat(tareaService.allTareasUsuario(usuarioId, casa))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI", "Pagar la luz");

        // Igual en un equipo
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        Long backend = categoriaService.nuevaCategoriaEquipo(equipoId, "Backend").getId();
        Long frontend = categoriaService.nuevaCategoriaEquipo(equipoId, "Frontend").getId();
        Long api = tareaService.nuevaTareaEquipo(equipoId, null, "Validar formularios").getId();
        tareaService.asignaCategorias(api, Set.of(backend, frontend));
        assertThat(tareaService.allTareasEquipo(equipoId, frontend)).hasSize(1);
        assertThat(tareaService.allTareasEquipo(equipoId, backend)).hasSize(1);
    }

    @Test
    public void borrarUnaCategoriaLaQuitaDeLasTareasSinBorrarlas() {
        Long usuarioId = addUsuario("user@ua");
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.asignaCategorias(tareaId, Set.of(tramites, casa));

        categoriaService.borraCategoria(tramites);

        assertThat(tareaService.findById(tareaId).getCategoriaIds()).containsExactly(casa);
    }

    @Test
    public void deshacerElBorradoConservaLasCategorias() {
        Long usuarioId = addUsuario("user@ua");
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.asignaCategorias(tareaId, Set.of(tramites, casa));

        TareaData recuperada = tareaService.restauraTarea(tareaService.borraTarea(tareaId));

        assertThat(recuperada.getCategoriaIds()).containsExactlyInAnyOrder(tramites, casa);
    }
}
