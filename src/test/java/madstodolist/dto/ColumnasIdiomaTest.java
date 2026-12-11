package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Las columnas del tablero y del reparto dan sus textos en el idioma que se les pide,
// y en español si no se pide ninguno, como antes
public class ColumnasIdiomaTest {

    private static final Locale INGLES = Locale.ENGLISH;

    private static List<TareaData> tareas(int n) {
        return java.util.stream.IntStream.range(0, n).mapToObj(i -> new TareaData())
                .collect(java.util.stream.Collectors.toList());
    }

    private static UsuarioData luis() {
        UsuarioData luis = new UsuarioData();
        luis.setId(7L);
        luis.setEmail("luis@ua");
        luis.setNombre("Luis Martínez");
        return luis;
    }

    @Test
    public void unaColumnaDelTableroEnIngles() {
        // WHEN
        // se crean columnas del tablero en inglés, con una y con dos tareas
        ColumnaTablero una = new ColumnaTablero(EstadoTareaEnum.IN_PROGRESS, tareas(1), INGLES);
        ColumnaTablero dos = new ColumnaTablero(EstadoTareaEnum.DONE, tareas(2), INGLES);

        // THEN
        // el nombre es el del estado en inglés y el resumen va en singular o en plural
        assertThat(una.getNombre()).isEqualTo("In progress");
        assertThat(una.getResumen()).isEqualTo("In progress: 1 task");
        assertThat(dos.getResumen()).isEqualTo("Done: 2 tasks");
    }

    @Test
    public void unaColumnaDelTableroSinIdiomaSigueEnEspanyol() {
        // WHEN
        // se crea una columna del tablero como hasta ahora
        ColumnaTablero columna = new ColumnaTablero(EstadoTareaEnum.IN_PROGRESS, tareas(3));

        // THEN
        // sus textos siguen en español
        assertThat(columna.getNombre()).isEqualTo("En progreso");
        assertThat(columna.getResumen()).isEqualTo("En progreso: 3 tareas");
    }

    @Test
    public void lasColumnasDelRepartoEnIngles() {
        // WHEN
        // se crean en inglés la columna «Sin asignar», la del usuario logeado y la de alguien de GitHub
        ColumnaReparto sinAsignar = ColumnaReparto.sinAsignar(tareas(2), INGLES);
        ColumnaReparto tu = ColumnaReparto.deMiembro(luis(), true, tareas(1), INGLES);
        ColumnaReparto deGitHub = ColumnaReparto.deGitHub("octocat", tareas(1), INGLES);

        // THEN
        // salen en inglés, y el usuario logeado con «(you)»
        assertThat(sinAsignar.getNombre()).isEqualTo("Unassigned");
        assertThat(sinAsignar.getEtiqueta()).isEqualTo("Unassigned");
        assertThat(sinAsignar.getResumen()).isEqualTo("Unassigned: 2 tasks");
        assertThat(tu.getEtiqueta()).isEqualTo("Luis Martínez (you)");
        assertThat(tu.getResumen()).isEqualTo("Luis Martínez (you): 1 task");
        assertThat(deGitHub.getResumen()).isEqualTo("@octocat: 1 task");
    }

    @Test
    public void lasColumnasDelRepartoSinIdiomaSiguenEnEspanyol() {
        // WHEN
        // se crean las columnas como hasta ahora
        ColumnaReparto sinAsignar = ColumnaReparto.sinAsignar(tareas(1));
        ColumnaReparto tu = ColumnaReparto.deMiembro(luis(), true, tareas(2));

        // THEN
        // sus textos siguen en español
        assertThat(sinAsignar.getEtiqueta()).isEqualTo("Sin asignar");
        assertThat(sinAsignar.getResumen()).isEqualTo("Sin asignar: 1 tarea");
        assertThat(tu.getEtiqueta()).isEqualTo("Luis Martínez (tú)");
        assertThat(tu.getResumen()).isEqualTo("Luis Martínez (tú): 2 tareas");
    }
}
