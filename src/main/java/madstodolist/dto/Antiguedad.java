package madstodolist.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

// Antigüedad de las tareas pendientes según cuándo se crearon, en días de calendario hasta hoy:
// menos de 1 semana (0 a 6 días), de 1 a 4 semanas (7 a 30 días) y más de 1 mes (31 o más)
public class Antiguedad {

    private final int menosDeUnaSemana;
    private final int deUnaACuatroSemanas;
    private final int masDeUnMes;

    public Antiguedad(int menosDeUnaSemana, int deUnaACuatroSemanas, int masDeUnMes) {
        this.menosDeUnaSemana = menosDeUnaSemana;
        this.deUnaACuatroSemanas = deUnaACuatroSemanas;
        this.masDeUnMes = masDeUnMes;
    }

    public static Antiguedad de(Collection<TareaData> tareas, LocalDate hoy) {
        int menos = 0;
        int entre = 0;
        int mas = 0;
        for (TareaData tarea : tareas) {
            if (!Graficas.pendiente(tarea) || tarea.getCreadaEn() == null) {
                continue;
            }
            long dias = ChronoUnit.DAYS.between(tarea.getCreadaEn().toLocalDate(), hoy);
            if (dias < 7) {
                menos++;
            } else if (dias <= 30) {
                entre++;
            } else {
                mas++;
            }
        }
        return new Antiguedad(menos, entre, mas);
    }

    public int getMenosDeUnaSemana() { return menosDeUnaSemana; }

    public int getDeUnaACuatroSemanas() { return deUnaACuatroSemanas; }

    public int getMasDeUnMes() { return masDeUnMes; }

    public int getTotal() { return menosDeUnaSemana + deUnaACuatroSemanas + masDeUnMes; }

    // Pendientes del grupo con más
    public int getMaximo() { return Math.max(menosDeUnaSemana, Math.max(deUnaACuatroSemanas, masDeUnMes)); }

    // Ancho de la barra de un grupo, relativo al grupo con más
    public double getAncho(int valor) { return Graficas.ancho(valor, getMaximo()); }

    public boolean isVacia() { return getTotal() == 0; }
}
