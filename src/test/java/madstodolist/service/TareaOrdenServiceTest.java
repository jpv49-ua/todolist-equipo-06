package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Orden de las tarjetas del tablero del equipo: cada tarea de equipo tiene una posición, que se
// usa en el tablero, el reparto y el detalle del equipo
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaOrdenServiceTest {

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    class Escenario {
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long a = tareaService.nuevaTareaEquipo(equipo, null, "A").getId();
        Long b = tareaService.nuevaTareaEquipo(equipo, null, "B").getId();
        Long c = tareaService.nuevaTareaEquipo(equipo, null, "C").getId();
    }

    private String orden(Long equipo) {
        StringBuilder sb = new StringBuilder();
        tareaService.allTareasEquipo(equipo).forEach(t -> sb.append(t.getTitulo()));
        return sb.toString();
    }

    @Test
    public void lasTareasNuevasVanAlFinal() {
        Escenario e = new Escenario();

        assertThat(tareaService.findById(e.a).getPosicion()).isLessThan(tareaService.findById(e.b).getPosicion());
        assertThat(tareaService.findById(e.b).getPosicion()).isLessThan(tareaService.findById(e.c).getPosicion());
        assertThat(orden(e.equipo)).isEqualTo("ABC");
    }

    @Test
    public void moverDentroDeUnaColumnaCambiaElOrden() {
        Escenario e = new Escenario();

        // C al principio de su columna
        tareaService.mueveTarea(e.c, EstadoTareaEnum.TODO, null);
        assertThat(orden(e.equipo)).isEqualTo("CAB");

        // A detrás de B
        tareaService.mueveTarea(e.a, EstadoTareaEnum.TODO, e.b);
        assertThat(orden(e.equipo)).isEqualTo("CBA");
    }

    @Test
    public void moverAOtraColumnaCambiaElEstadoYLaDejaEnSuSitio() {
        Escenario e = new Escenario();
        tareaService.cambiaEstadoTarea(e.b, EstadoTareaEnum.IN_PROGRESS);
        Long d = tareaService.nuevaTareaEquipo(e.equipo, null, "D").getId();
        tareaService.cambiaEstadoTarea(d, EstadoTareaEnum.IN_PROGRESS);

        // A detrás de B, en «En progreso»: queda entre B y D
        TareaData movida = tareaService.mueveTarea(e.a, EstadoTareaEnum.IN_PROGRESS, e.b);
        assertThat(movida.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        assertThat(orden(e.equipo)).isEqualTo("BACD");

        // C al principio de «En progreso»: antes que B
        tareaService.mueveTarea(e.c, EstadoTareaEnum.IN_PROGRESS, null);
        assertThat(orden(e.equipo)).isEqualTo("CBAD");
    }

    @Test
    public void laTareaAnteriorTieneQueSerDelMismoEquipoYEstado() {
        Escenario e = new Escenario();
        Long otro = equipoService.crearEquipo("Otro").getId();
        Long ajena = tareaService.nuevaTareaEquipo(otro, null, "Ajena").getId();
        tareaService.cambiaEstadoTarea(e.b, EstadoTareaEnum.DONE);

        assertThatThrownBy(() -> tareaService.mueveTarea(e.a, EstadoTareaEnum.TODO, ajena))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.mueveTarea(e.a, EstadoTareaEnum.TODO, e.b))
                .isInstanceOf(TareaServiceException.class);
        assertThat(orden(e.equipo)).isEqualTo("ABC");
    }

    @Test
    public void deshacerElBorradoLaDevuelveASuSitio() {
        Escenario e = new Escenario();

        tareaService.restauraTarea(tareaService.borraTarea(e.b));

        assertThat(orden(e.equipo)).isEqualTo("ABC");
    }
}
