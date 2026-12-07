package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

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
}
