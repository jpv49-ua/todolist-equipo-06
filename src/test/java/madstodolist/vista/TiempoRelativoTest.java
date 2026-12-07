package madstodolist.vista;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

public class TiempoRelativoTest {

    private final TiempoRelativo tiempo = new TiempoRelativo();
    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 7, 12, 0);

    @Test
    public void muestraElTiempoTranscurridoComoGitHub() {
        assertThat(tiempo.hace(ahora.minusSeconds(20), ahora)).isEqualTo("hace unos segundos");
        assertThat(tiempo.hace(ahora.minusMinutes(5), ahora)).isEqualTo("hace 5 min");
        assertThat(tiempo.hace(ahora.minusHours(1), ahora)).isEqualTo("hace 1 hora");
        assertThat(tiempo.hace(ahora.minusHours(3), ahora)).isEqualTo("hace 3 horas");
        assertThat(tiempo.hace(ahora.minusDays(1), ahora)).isEqualTo("ayer");
        assertThat(tiempo.hace(ahora.minusDays(3), ahora)).isEqualTo("hace 3 días");
        assertThat(tiempo.hace(ahora.minusDays(40), ahora)).isEqualTo("el 28/10/2026");
        assertThat(tiempo.hace(null, ahora)).isEmpty();
    }
}
