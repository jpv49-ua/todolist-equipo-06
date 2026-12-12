package madstodolist.dto;

import madstodolist.model.ColorCategoriaEnum;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Una barra de la gráfica de pendientes por categoría: una categoría con su color, o «Sin categoría»
// (nombre y color null). El ancho es relativo a la categoría con más pendientes.
public class CategoriaPendientes {

    private final String nombre;
    private final ColorCategoriaEnum color;
    private final int pendientes;
    private final int maximo;

    public CategoriaPendientes(String nombre, ColorCategoriaEnum color, int pendientes, int maximo) {
        this.nombre = nombre;
        this.color = color;
        this.pendientes = pendientes;
        this.maximo = maximo;
    }

    // Las categorías con alguna pendiente, de más a menos pendientes (con las mismas, por nombre),
    // y al final «Sin categoría» si hay pendientes sin ninguna. Una tarea con varias categorías
    // cuenta en cada una.
    public static List<CategoriaPendientes> de(Collection<TareaData> tareas) {
        Map<Long, CategoriaData> categorias = new LinkedHashMap<>();
        Map<Long, Integer> cuenta = new LinkedHashMap<>();
        int sinCategoria = 0;
        for (TareaData tarea : tareas) {
            if (!Graficas.pendiente(tarea)) {
                continue;
            }
            if (tarea.getCategorias().isEmpty()) {
                sinCategoria++;
            }
            for (CategoriaData categoria : tarea.getCategorias()) {
                categorias.putIfAbsent(categoria.getId(), categoria);
                cuenta.merge(categoria.getId(), 1, Integer::sum);
            }
        }
        int maximo = Math.max(sinCategoria, cuenta.values().stream().mapToInt(Integer::intValue).max().orElse(0));
        List<CategoriaPendientes> filas = new ArrayList<>();
        for (Map.Entry<Long, Integer> entrada : cuenta.entrySet()) {
            CategoriaData categoria = categorias.get(entrada.getKey());
            filas.add(new CategoriaPendientes(categoria.getNombre(), categoria.getColor(), entrada.getValue(), maximo));
        }
        filas.sort(Comparator.comparing(CategoriaPendientes::getPendientes).reversed()
                .thenComparing(CategoriaPendientes::getNombre, String.CASE_INSENSITIVE_ORDER));
        if (sinCategoria > 0) {
            filas.add(new CategoriaPendientes(null, null, sinCategoria, maximo));
        }
        return filas;
    }

    public String getNombre() { return nombre; }

    public ColorCategoriaEnum getColor() { return color; }

    public boolean isSinCategoria() { return nombre == null; }

    // Color de la barra (null en «Sin categoría», que usa uno de Bootstrap)
    public String getHex() { return color == null ? null : color.getHex(); }

    public int getPendientes() { return pendientes; }

    // Pendientes de la barra más larga
    public int getMaximo() { return maximo; }

    public double getAncho() { return Graficas.ancho(pendientes, maximo); }
}
