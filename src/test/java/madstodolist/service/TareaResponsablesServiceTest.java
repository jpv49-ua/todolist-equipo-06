package madstodolist.service;

import madstodolist.dto.ResponsableData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Una tarea de equipo puede tener varios responsables, como una issue de GitHub varios assignees
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaResponsablesServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Ana, Luis y Marta
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long marta = addUsuario("marta@ua", "Marta López");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
            equipoService.añadirUsuarioAEquipo(equipo, marta);
        }
    }

    @Test
    public void unaTareaDeEquipoPuedeTenerVariosResponsables() {
        Escenario e = new Escenario();

        TareaData tarea = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana, e.luis), "Crear la API", e.ana);

        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getResponsableIds()).containsExactlyInAnyOrder(e.ana, e.luis);
        // Ordenados por nombre, con sus iniciales para los avatares
        assertThat(guardada.getResponsables()).extracting(ResponsableData::getNombre)
                .containsExactly("Ana García", "Luis Pérez");
        assertThat(guardada.getResponsables()).extracting(ResponsableData::getIniciales)
                .containsExactly("AG", "LP");
        // El usuario de una tarea de equipo ya no es su responsable
        assertThat(guardada.getUsuarioId()).isNull();
    }

    @Test
    public void soloPuedenSerResponsablesLosMiembrosDelEquipo() {
        Escenario e = new Escenario();
        Long pedro = addUsuario("pedro@ua", "Pedro");
        Long tareaId = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana), "Crear la API", e.ana).getId();

        assertThatThrownBy(() -> tareaService.asignaResponsables(tareaId, Set.of(e.luis, pedro)))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.anadeResponsable(tareaId, pedro))
                .isInstanceOf(TareaServiceException.class);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactly(e.ana);
    }

    @Test
    public void seAnadenYSeQuitanResponsablesYSinNingunoQuedaSinAsignar() {
        Escenario e = new Escenario();
        Long tareaId = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana), "Crear la API", e.ana).getId();

        tareaService.anadeResponsable(tareaId, e.luis);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactlyInAnyOrder(e.ana, e.luis);

        tareaService.quitaResponsable(tareaId, e.ana);
        tareaService.quitaResponsable(tareaId, e.luis);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).isEmpty();
    }

    @Test
    public void moverDeUnResponsableAOtroNoQuitaALosDemas() {
        Escenario e = new Escenario();
        Long tareaId = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana, e.luis), "Crear la API", e.ana).getId();

        // Como al arrastrar la tarjeta de la columna de Ana a la de Marta
        tareaService.cambiaResponsable(tareaId, e.ana, e.marta);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactlyInAnyOrder(e.luis, e.marta);

        // A «Sin asignar» desde la columna de Luis: solo se quita Luis
        tareaService.cambiaResponsable(tareaId, e.luis, null);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactly(e.marta);

        // Desde «Sin asignar» a Ana: se añade
        tareaService.cambiaResponsable(tareaId, null, e.ana);
        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactlyInAnyOrder(e.marta, e.ana);
    }

    @Test
    public void quienSaleDelEquipoDejaDeSerResponsableDeSusTareas() {
        Escenario e = new Escenario();
        Long tareaId = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana, e.luis), "Crear la API", e.ana).getId();

        equipoService.eliminarUsuarioDeEquipo(e.equipo, e.luis);

        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactly(e.ana);
    }

    @Test
    public void deshacerElBorradoConservaLosResponsablesQueSiguenEnElEquipo() {
        Escenario e = new Escenario();
        Long tareaId = tareaService.nuevaTareaEquipo(e.equipo, Set.of(e.ana, e.luis), "Crear la API", e.ana).getId();
        TareaData copia = tareaService.borraTarea(tareaId);
        equipoService.eliminarUsuarioDeEquipo(e.equipo, e.luis);

        TareaData recuperada = tareaService.restauraTarea(copia);

        assertThat(recuperada.getResponsableIds()).containsExactly(e.ana);
    }
}
