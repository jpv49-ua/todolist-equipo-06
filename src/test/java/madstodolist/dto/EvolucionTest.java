package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Datos de la evolución semanal que necesita la vista: rango de fechas, totales y JSON para la gráfica
public class EvolucionTest {

    private static final LocalDate LUNES = LocalDate.of(2026, 10, 26);

    private static Evolucion evolucion(int[] creadas, int[] hechas) {
        SemanaEvolucion[] semanas = new SemanaEvolucion[creadas.length];
        for (int i = 0; i < creadas.length; i++) {
            semanas[i] = new SemanaEvolucion(LUNES.plusWeeks(i), creadas[i], hechas[i]);
        }
        return new Evolucion(List.of(semanas));
    }

    @Test
    public void elRangoVaDelPrimerLunesAlUltimoDomingo() {
        // GIVEN 8 semanas, del lunes 26/10 a la semana del 14/12
        Evolucion evolucion = evolucion(new int[8], new int[8]);

        // WHEN se piden el inicio y el final
        // THEN van del lunes 26/10 al domingo 20/12
        assertThat(evolucion.getDesde()).isEqualTo("26/10");
        assertThat(evolucion.getHasta()).isEqualTo("20/12");
    }

    @Test
    public void losTotalesSumanTodasLasSemanas() {
        // GIVEN tres semanas con creadas y hechas
        Evolucion evolucion = evolucion(new int[]{1, 0, 4}, new int[]{0, 2, 3});

        // WHEN se piden los totales
        // THEN suman las tres semanas
        assertThat(evolucion.getTotalCreadas()).isEqualTo(5);
        assertThat(evolucion.getTotalHechas()).isEqualTo(5);
    }

    @Test
    public void elJsonTieneLasSemanasLasCreadasYLasHechas() {
        // GIVEN dos semanas
        Evolucion evolucion = evolucion(new int[]{1, 0}, new int[]{0, 2});

        // WHEN se pide el JSON para la gráfica
        // THEN tiene las etiquetas de las semanas y las dos series, en el mismo orden
        assertThat(evolucion.getJson()).isEqualTo(
                "{\"semanas\":[\"26/10\",\"02/11\"],\"creadas\":[1,0],\"hechas\":[0,2]}");
    }
}
