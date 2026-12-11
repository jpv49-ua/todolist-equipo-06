package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Título del mes del calendario en el idioma de la página
public class CalendarioMesIdiomaTest {

    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 7);

    @Test
    public void enInglesElTituloEsElMesYElAnyo() {
        // WHEN, THEN
        // en inglés, «December 2026»
        assertThat(new CalendarioMes(DICIEMBRE, HOY, List.of(), Locale.ENGLISH).getTitulo())
                .isEqualTo("December 2026");
    }

    @Test
    public void enEspanyolElTituloSigueIgual() {
        // WHEN, THEN
        // en español, «Diciembre de 2026», aunque el sistema esté en inglés
        Locale anterior = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);
            assertThat(new CalendarioMes(DICIEMBRE, HOY, List.of(), new Locale("es")).getTitulo())
                    .isEqualTo("Diciembre de 2026");
        } finally {
            Locale.setDefault(anterior);
        }
    }
}
