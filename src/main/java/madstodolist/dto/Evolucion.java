package madstodolist.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

// Evolución de las últimas 8 semanas, de lunes a domingo e incluida la actual: tareas creadas
// (por creadaEn, en cualquier estado) y hechas (por completadaEn)
public class Evolucion {

    private final List<SemanaEvolucion> semanas;

    public Evolucion(List<SemanaEvolucion> semanas) {
        this.semanas = semanas;
    }

    public static Evolucion de(Collection<TareaData> tareas, LocalDate hoy) {
        LocalDate primerLunes = Graficas.lunes(hoy).minusWeeks(Graficas.SEMANAS - 1);
        int[] creadas = new int[Graficas.SEMANAS];
        int[] hechas = new int[Graficas.SEMANAS];
        for (TareaData tarea : tareas) {
            suma(creadas, primerLunes, tarea.getCreadaEn());
            suma(hechas, primerLunes, tarea.getCompletadaEn());
        }
        List<SemanaEvolucion> semanas = new ArrayList<>();
        for (int i = 0; i < Graficas.SEMANAS; i++) {
            semanas.add(new SemanaEvolucion(primerLunes.plusWeeks(i), creadas[i], hechas[i]));
        }
        return new Evolucion(semanas);
    }

    // Suma 1 a la semana de esa fecha, si está en las 8 semanas
    private static void suma(int[] porSemana, LocalDate primerLunes, LocalDateTime cuando) {
        if (cuando == null) {
            return;
        }
        long dias = ChronoUnit.DAYS.between(primerLunes, cuando.toLocalDate());
        if (dias >= 0 && dias < 7L * Graficas.SEMANAS) {
            porSemana[(int) (dias / 7)]++;
        }
    }

    public List<SemanaEvolucion> getSemanas() { return semanas; }

    // Primer lunes de las semanas, «26/10»
    public String getDesde() {
        return Graficas.etiqueta(semanas.get(0).getLunes());
    }

    // Último domingo de las semanas, «20/12»
    public String getHasta() {
        return Graficas.etiqueta(semanas.get(semanas.size() - 1).getLunes().plusDays(6));
    }

    public int getTotalCreadas() {
        return semanas.stream().mapToInt(SemanaEvolucion::getCreadas).sum();
    }

    public int getTotalHechas() {
        return semanas.stream().mapToInt(SemanaEvolucion::getHechas).sum();
    }

    // Datos para la gráfica de estadisticas.js: {"semanas":["26/10",…],"creadas":[…],"hechas":[…]}.
    // Las etiquetas solo tienen dígitos y «/», así que no hace falta escapar nada
    public String getJson() {
        return "{\"semanas\":" + semanas.stream().map(s -> "\"" + s.getEtiqueta() + "\"")
                        .collect(Collectors.joining(",", "[", "]"))
                + ",\"creadas\":" + serie(SemanaEvolucion::getCreadas)
                + ",\"hechas\":" + serie(SemanaEvolucion::getHechas) + "}";
    }

    private String serie(ToIntFunction<SemanaEvolucion> valor) {
        return semanas.stream().map(s -> String.valueOf(valor.applyAsInt(s)))
                .collect(Collectors.joining(",", "[", "]"));
    }

    // Ninguna tarea creada ni hecha en las 8 semanas
    public boolean isVacia() {
        return semanas.stream().allMatch(s -> s.getCreadas() == 0 && s.getHechas() == 0);
    }
}
