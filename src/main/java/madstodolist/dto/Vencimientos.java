package madstodolist.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

// Vencimientos de las tareas pendientes (las hechas y las descartadas no cuentan):
// - vencidas: su fecha de fin es anterior a hoy
// - una semana (de lunes a domingo) por cada una de las 8 desde la actual, con las que acaban en
//   ella desde hoy (las de días anteriores de esta semana ya están vencidas)
// - masAdelante: acaban después de esas 8 semanas
// - sinFecha: no tienen fecha de fin
public class Vencimientos {

    private final int vencidas;
    private final int sinFecha;
    private final int masAdelante;
    private final List<SemanaVencimientos> semanas;

    public Vencimientos(int vencidas, int sinFecha, int masAdelante, List<SemanaVencimientos> semanas) {
        this.vencidas = vencidas;
        this.sinFecha = sinFecha;
        this.masAdelante = masAdelante;
        this.semanas = semanas;
    }

    public static Vencimientos de(Collection<TareaData> tareas, LocalDate hoy) {
        LocalDate primerLunes = Graficas.lunes(hoy);
        LocalDate finSemanas = primerLunes.plusWeeks(Graficas.SEMANAS);
        int[] porSemana = new int[Graficas.SEMANAS];
        int vencidas = 0;
        int sinFecha = 0;
        int masAdelante = 0;
        for (TareaData tarea : tareas) {
            if (!Graficas.pendiente(tarea)) {
                continue;
            }
            LocalDate fin = tarea.getFechaFin();
            if (fin == null) {
                sinFecha++;
            } else if (fin.isBefore(hoy)) {
                vencidas++;
            } else if (!fin.isBefore(finSemanas)) {
                masAdelante++;
            } else {
                porSemana[(int) (ChronoUnit.DAYS.between(primerLunes, fin) / 7)]++;
            }
        }
        int maximo = 0;
        for (int n : porSemana) {
            maximo = Math.max(maximo, n);
        }
        List<SemanaVencimientos> semanas = new ArrayList<>();
        for (int i = 0; i < Graficas.SEMANAS; i++) {
            semanas.add(new SemanaVencimientos(primerLunes.plusWeeks(i), porSemana[i], maximo));
        }
        return new Vencimientos(vencidas, sinFecha, masAdelante, semanas);
    }

    public int getVencidas() { return vencidas; }

    public int getSinFecha() { return sinFecha; }

    public int getMasAdelante() { return masAdelante; }

    public List<SemanaVencimientos> getSemanas() { return semanas; }

    // Tareas de la semana con más
    public int getMaximo() {
        return semanas.stream().mapToInt(SemanaVencimientos::getTareas).max().orElse(0);
    }

    // Sin ninguna tarea pendiente
    public boolean isVacia() {
        return vencidas + sinFecha + masAdelante + semanas.stream().mapToInt(SemanaVencimientos::getTareas).sum() == 0;
    }
}
