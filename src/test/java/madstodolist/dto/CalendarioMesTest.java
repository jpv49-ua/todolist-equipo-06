package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Tests de la cuadrícula de un mes del calendario (semanas de lunes a domingo)
public class CalendarioMesTest {

    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);

    @Test
    public void losDiasVisiblesVanDelLunesDeLaPrimeraSemanaAlDomingoDeLaUltima() {
        // El 1 de diciembre de 2026 es martes y el 31, jueves
        assertThat(CalendarioMes.primerDiaVisible(DICIEMBRE)).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(CalendarioMes.ultimoDiaVisible(DICIEMBRE)).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    public void elMesSeDivideEnSemanasDeSieteDiasSeguidos() {
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of());

        // Del lunes 30 de noviembre al domingo 3 de enero hay 5 semanas
        assertThat(calendario.getSemanas()).hasSize(5);
        assertThat(calendario.getSemanas()).allSatisfy(semana -> assertThat(semana).hasSize(7));
        assertThat(calendario.getSemanas().get(0).get(0).getFecha()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(calendario.getSemanas().get(0).get(6).getFecha()).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(calendario.getSemanas().get(4).get(6).getFecha()).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    public void cadaDiaSabeSiEsDelMesYSiEsHoy() {
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of());

        DiaCalendario lunes30Noviembre = calendario.getSemanas().get(0).get(0);
        DiaCalendario martes1Diciembre = calendario.getSemanas().get(0).get(1);
        DiaCalendario lunes7Diciembre = calendario.getSemanas().get(1).get(0);
        assertThat(lunes30Noviembre.isDelMes()).isFalse();
        assertThat(martes1Diciembre.isDelMes()).isTrue();
        assertThat(martes1Diciembre.isHoy()).isFalse();
        assertThat(lunes7Diciembre.isHoy()).isTrue();
    }
}
