package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// Una tarea está vencida si su fecha de fin ya pasó y no está hecha ni descartada;
// vence hoy si su fecha de fin es hoy, con la misma condición
public class TareaVencidaTest {

    private static TareaData tarea(EstadoTareaEnum estado, LocalDate fin) {
        TareaData tarea = new TareaData();
        tarea.setEstado(estado);
        tarea.setFechaFin(fin);
        return tarea;
    }

    @Test
    public void conElFinPasadoYSinHacerEstaVencida() {
        LocalDate ayer = LocalDate.now().minusDays(1);
        assertThat(tarea(EstadoTareaEnum.TODO, ayer).isVencida()).isTrue();
        assertThat(tarea(EstadoTareaEnum.IN_PROGRESS, ayer).isVencida()).isTrue();
        assertThat(tarea(EstadoTareaEnum.TODO, ayer).isVenceHoy()).isFalse();
    }

    @Test
    public void hechaODescartadaNoEstaVencida() {
        LocalDate ayer = LocalDate.now().minusDays(1);
        assertThat(tarea(EstadoTareaEnum.DONE, ayer).isVencida()).isFalse();
        assertThat(tarea(EstadoTareaEnum.DESCARTADA, ayer).isVencida()).isFalse();
        assertThat(tarea(EstadoTareaEnum.DONE, LocalDate.now()).isVenceHoy()).isFalse();
    }

    @Test
    public void conElFinHoyVenceHoyYNoEstaVencida() {
        TareaData hoy = tarea(EstadoTareaEnum.IN_PROGRESS, LocalDate.now());
        assertThat(hoy.isVenceHoy()).isTrue();
        assertThat(hoy.isVencida()).isFalse();
    }

    @Test
    public void sinFechaDeFinOConElFinFuturoNo() {
        assertThat(tarea(EstadoTareaEnum.TODO, null).isVencida()).isFalse();
        assertThat(tarea(EstadoTareaEnum.TODO, null).isVenceHoy()).isFalse();
        assertThat(tarea(EstadoTareaEnum.TODO, LocalDate.now().plusDays(1)).isVencida()).isFalse();
    }
}
