package madstodolist.dto;

import java.time.LocalDate;

// Una semana (de lunes a domingo) de la evolución: cuántas tareas se crearon y cuántas se hicieron
public class SemanaEvolucion {

    private final LocalDate lunes;
    private final int creadas;
    private final int hechas;

    public SemanaEvolucion(LocalDate lunes, int creadas, int hechas) {
        this.lunes = lunes;
        this.creadas = creadas;
        this.hechas = hechas;
    }

    public LocalDate getLunes() { return lunes; }

    public String getEtiqueta() { return Graficas.etiqueta(lunes); }

    public int getCreadas() { return creadas; }

    public int getHechas() { return hechas; }
}
