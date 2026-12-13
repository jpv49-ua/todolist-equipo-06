package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Cuántas tareas están pendientes, hechas y descartadas, y el porcentaje de hechas
public class EstadisticasTareasTest {

    private static List<TareaData> tareas(EstadoTareaEnum... estados) {
        List<TareaData> tareas = new ArrayList<>();
        for (EstadoTareaEnum estado : estados) {
            TareaData tarea = new TareaData();
            tarea.setEstado(estado);
            tareas.add(tarea);
        }
        return tareas;
    }

    @Test
    public void pendientesSonPorHacerYEnProgresoHechasLasDoneYDescartadasAparte() {
        // GIVEN tareas en todos los estados
        List<TareaData> tareas = tareas(EstadoTareaEnum.TODO, EstadoTareaEnum.TODO, EstadoTareaEnum.IN_PROGRESS,
                EstadoTareaEnum.DONE, EstadoTareaEnum.DESCARTADA, EstadoTareaEnum.DESCARTADA);

        // WHEN se cuentan
        EstadisticasTareas estadisticas = EstadisticasTareas.de(tareas);

        // THEN las pendientes son las por hacer y en progreso, las hechas las DONE
        // y las descartadas no cuentan en el total
        assertThat(estadisticas.getPendientes()).isEqualTo(3);
        assertThat(estadisticas.getHechas()).isEqualTo(1);
        assertThat(estadisticas.getDescartadas()).isEqualTo(2);
        assertThat(estadisticas.getTotalContado()).isEqualTo(4);
    }

    @Test
    public void elPorcentajeEsHechasEntrePendientesMasHechasSinLasDescartadas() {
        // GIVEN 1 hecha, 3 pendientes y 5 descartadas
        EstadisticasTareas estadisticas = new EstadisticasTareas(3, 1, 5);

        // WHEN / THEN el porcentaje de hechas es 1 de 4, sin contar las descartadas
        assertThat(estadisticas.getPorcentajeHechas()).isEqualTo(25);
        assertThat(estadisticas.getPorcentajePendientes()).isEqualTo(75);
    }

    @Test
    public void elPorcentajeSeRedondeaAEnteroYLosDosSumanCien() {
        // GIVEN / WHEN / THEN 1 de 3 es el 33 %, 2 de 3 el 67 % y 1 de 8 (12,5 %) el 13 %
        assertThat(new EstadisticasTareas(2, 1, 0).getPorcentajeHechas()).isEqualTo(33);
        assertThat(new EstadisticasTareas(1, 2, 0).getPorcentajeHechas()).isEqualTo(67);
        assertThat(new EstadisticasTareas(7, 1, 0).getPorcentajeHechas()).isEqualTo(13);
        // Y el de pendientes es el resto, para que las barras sumen siempre 100
        assertThat(new EstadisticasTareas(7, 1, 0).getPorcentajePendientes()).isEqualTo(87);
        assertThat(new EstadisticasTareas(2, 1, 0).getPorcentajePendientes()).isEqualTo(67);
    }

    @Test
    public void sinTareasPendientesNiHechasEstaVaciaYNoSeDivide() {
        // GIVEN solo tareas descartadas
        EstadisticasTareas estadisticas = EstadisticasTareas.de(tareas(EstadoTareaEnum.DESCARTADA));

        // WHEN / THEN está vacía y el porcentaje es 0, sin dividir entre 0
        assertThat(estadisticas.isVacia()).isTrue();
        assertThat(estadisticas.getTotalContado()).isZero();
        assertThat(estadisticas.getPorcentajeHechas()).isZero();
        assertThat(estadisticas.getPorcentajePendientes()).isZero();
        assertThat(estadisticas.getDescartadas()).isEqualTo(1);

        // Y con alguna tarea ya no está vacía
        assertThat(new EstadisticasTareas(0, 1, 0).isVacia()).isFalse();
        assertThat(new EstadisticasTareas(0, 1, 0).getPorcentajeHechas()).isEqualTo(100);
    }
}
