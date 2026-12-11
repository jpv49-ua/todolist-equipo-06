package madstodolist.vista;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Fechas relativas («hace 3 días») en inglés
public class TiempoRelativoIdiomaTest {

    private final TiempoRelativo tiempo = new TiempoRelativo();
    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 7, 12, 0);

    @Test
    public void muestraElTiempoTranscurridoEnIngles() {
        // WHEN, THEN
        // cada tramo sale en inglés, y la fecha en dd/MM/yyyy
        assertThat(tiempo.hace(ahora.minusSeconds(20), ahora, Locale.ENGLISH)).isEqualTo("a few seconds ago");
        assertThat(tiempo.hace(ahora.minusMinutes(5), ahora, Locale.ENGLISH)).isEqualTo("5 min ago");
        assertThat(tiempo.hace(ahora.minusHours(1), ahora, Locale.ENGLISH)).isEqualTo("1 hour ago");
        assertThat(tiempo.hace(ahora.minusHours(3), ahora, Locale.ENGLISH)).isEqualTo("3 hours ago");
        assertThat(tiempo.hace(ahora.minusDays(1), ahora, Locale.ENGLISH)).isEqualTo("yesterday");
        assertThat(tiempo.hace(ahora.minusDays(3), ahora, Locale.ENGLISH)).isEqualTo("3 days ago");
        assertThat(tiempo.hace(ahora.minusDays(40), ahora, Locale.ENGLISH)).isEqualTo("on 28/10/2026");
        assertThat(tiempo.hace(null, ahora, Locale.ENGLISH)).isEmpty();
    }

    @Test
    public void enEspanyolAunqueElSistemaEsteEnIngles() {
        // GIVEN
        // Un servidor con el sistema en inglés
        Locale anterior = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);

            // WHEN, THEN
            // en español sigue saliendo en español
            assertThat(tiempo.hace(ahora.minusDays(3), ahora, new Locale("es"))).isEqualTo("hace 3 días");
        } finally {
            Locale.setDefault(anterior);
        }
    }
}
