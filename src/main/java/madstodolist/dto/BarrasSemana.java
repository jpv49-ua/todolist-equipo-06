package madstodolist.dto;

import java.util.List;

// Las barras de las tareas de una semana del calendario. Cada barra va en la primera fila
// (carril) en la que no coincide con ninguna de las anteriores, como en Google Calendar.
public class BarrasSemana {

    private final List<BarraCalendario> barras;
    private int carriles = 0;

    public BarrasSemana(List<BarraCalendario> barras) {
        this.barras = barras;
        for (int i = 0; i < barras.size(); i++) {
            BarraCalendario barra = barras.get(i);
            List<BarraCalendario> anteriores = barras.subList(0, i);
            int carril = 1;
            while (ocupado(anteriores, carril, barra)) {
                carril++;
            }
            barra.setCarril(carril);
            carriles = Math.max(carriles, carril);
        }
    }

    private static boolean ocupado(List<BarraCalendario> anteriores, int carril, BarraCalendario barra) {
        return anteriores.stream().anyMatch(otra -> otra.getCarril() == carril && otra.coincideCon(barra));
    }

    public List<BarraCalendario> getBarras() {
        return barras;
    }

    // Filas que hacen falta en la semana para todas sus barras (0 si no tiene ninguna)
    public int getCarriles() {
        return carriles;
    }
}
