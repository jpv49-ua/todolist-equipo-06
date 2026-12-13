package madstodolist.dto;

import java.util.List;

// Las gráficas de las estadísticas (además de la barra de hechas y pendientes): carga por
// miembro y prioridad (solo en un equipo; null en las personales), vencimientos, pendientes
// por categoría, antigüedad de las pendientes y evolución semanal
public class GraficasTareas {

    private final List<CargaPrioridad> carga;
    private final Vencimientos vencimientos;
    private final List<CategoriaPendientes> categorias;
    private final Antiguedad antiguedad;
    private final Evolucion evolucion;

    public GraficasTareas(List<CargaPrioridad> carga, Vencimientos vencimientos, List<CategoriaPendientes> categorias,
                          Antiguedad antiguedad, Evolucion evolucion) {
        this.carga = carga;
        this.vencimientos = vencimientos;
        this.categorias = categorias;
        this.antiguedad = antiguedad;
        this.evolucion = evolucion;
    }

    public List<CargaPrioridad> getCarga() { return carga; }

    // Sin ninguna pendiente en ninguna fila de la carga
    public boolean isCargaVacia() { return carga == null || carga.stream().allMatch(CargaPrioridad::isVacia); }

    // Si alguna fila de la carga tiene pendientes sin prioridad (solo entonces sale ese segmento)
    public boolean isCargaConSinPrioridad() {
        return carga != null && carga.stream().anyMatch(c -> c.getSinPrioridad() > 0);
    }

    public Vencimientos getVencimientos() { return vencimientos; }

    public List<CategoriaPendientes> getCategorias() { return categorias; }

    public Antiguedad getAntiguedad() { return antiguedad; }

    public Evolucion getEvolucion() { return evolucion; }
}
