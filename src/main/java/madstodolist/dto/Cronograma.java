package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

// Cronograma del equipo (como la vista Roadmap de GitHub Projects): una rejilla de SEMANAS
// semanas, un día por columna (la 1 es el lunes «desde»), con una barra por tarea desde su
// inicio hasta su fin. Las columnas se usan como grid-column en la plantilla.
public class Cronograma {

    public static final int SEMANAS = 8;
    public static final int DIAS = SEMANAS * 7;
    // Lo que se avanza o retrocede con «Siguiente» y «Anterior»
    public static final int SEMANAS_PASO = 4;
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final LocalDate desde;
    private final LocalDate hoy;
    private final List<GrupoCronograma> grupos = new ArrayList<>();
    private final List<TareaData> sinFechas = new ArrayList<>();
    private final List<MarcaHito> hitos = new ArrayList<>();

    // El lunes de la semana de la fecha pedida; sin fecha, el de hace dos semanas
    public Cronograma(LocalDate pedido, LocalDate hoy) {
        LocalDate base = pedido != null ? pedido : hoy.minusWeeks(2);
        this.desde = base.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        this.hoy = hoy;
    }

    public LocalDate getDesde() { return desde; }

    public LocalDate getHasta() { return desde.plusDays(DIAS - 1L); }

    public LocalDate getAnterior() { return desde.minusWeeks(SEMANAS_PASO); }

    public LocalDate getSiguiente() { return desde.plusWeeks(SEMANAS_PASO); }

    public int getDias() { return DIAS; }

    // Columna de una fecha (1 = desde), o null si cae fuera
    public Integer columna(LocalDate fecha) {
        if (fecha == null || fecha.isBefore(desde) || fecha.isAfter(getHasta())) {
            return null;
        }
        return (int) ChronoUnit.DAYS.between(desde, fecha) + 1;
    }

    public Integer getColumnaHoy() {
        return columna(hoy);
    }

    // Una etiqueta por semana: el día y el mes de su lunes
    public List<String> getSemanas() {
        List<String> semanas = new ArrayList<>();
        for (int i = 0; i < SEMANAS; i++) {
            semanas.add(desde.plusWeeks(i).format(DIA_MES));
        }
        return semanas;
    }

    public String getRango() {
        return desde.format(DIA_MES) + " – " + getHasta().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public List<GrupoCronograma> getGrupos() { return grupos; }

    public List<TareaData> getSinFechas() { return sinFechas; }

    public List<MarcaHito> getHitos() { return hitos; }

    // Añade la marca de la fecha límite de un hito, si cae dentro
    public void anadeHito(HitoData hito) {
        Integer columna = columna(hito.getFechaLimite());
        if (columna != null) {
            hitos.add(new MarcaHito(hito.getNombre(), hito.getFechaLimite(), columna));
        }
    }

    // La fila de una tarea, con su barra recortada a lo que se ve
    public FilaCronograma fila(TareaData tarea) {
        LocalDate inicio = tarea.getFechaInicio() != null ? tarea.getFechaInicio() : tarea.getFechaFin();
        LocalDate fin = tarea.getFechaFin() != null ? tarea.getFechaFin() : tarea.getFechaInicio();
        boolean retrasada = !tarea.getEstado().isCerrada() && fin.isBefore(hoy);
        if (fin.isBefore(desde) || inicio.isAfter(getHasta())) {
            return new FilaCronograma(tarea, null, null, false, false, retrasada);
        }
        LocalDate a = inicio.isBefore(desde) ? desde : inicio;
        LocalDate b = fin.isAfter(getHasta()) ? getHasta() : fin;
        return new FilaCronograma(tarea, columna(a), columna(b) + 1, inicio.isBefore(desde), fin.isAfter(getHasta()),
                retrasada);
    }

    public static class GrupoCronograma {
        private final String nombre;
        private final List<FilaCronograma> filas = new ArrayList<>();

        public GrupoCronograma(String nombre) { this.nombre = nombre; }

        public String getNombre() { return nombre; }

        public List<FilaCronograma> getFilas() { return filas; }
    }

    public static class FilaCronograma {
        private final TareaData tarea;
        private final Integer columnaInicio;
        private final Integer columnaFin;
        private final boolean cortaAntes;
        private final boolean cortaDespues;
        private final boolean retrasada;

        FilaCronograma(TareaData tarea, Integer columnaInicio, Integer columnaFin, boolean cortaAntes,
                       boolean cortaDespues, boolean retrasada) {
            this.tarea = tarea;
            this.columnaInicio = columnaInicio;
            this.columnaFin = columnaFin;
            this.cortaAntes = cortaAntes;
            this.cortaDespues = cortaDespues;
            this.retrasada = retrasada;
        }

        public TareaData getTarea() { return tarea; }

        // Si la barra se ve (la tarea cae, al menos en parte, dentro del cronograma)
        public boolean isVisible() { return columnaInicio != null; }

        public String getGridColumn() {
            return "grid-column: " + columnaInicio + " / " + columnaFin;
        }

        public boolean isCortaAntes() { return cortaAntes; }

        public boolean isCortaDespues() { return cortaDespues; }

        public boolean isRetrasada() { return retrasada; }
    }

    public static class MarcaHito {
        private final String nombre;
        private final LocalDate fecha;
        private final int columna;

        MarcaHito(String nombre, LocalDate fecha, int columna) {
            this.nombre = nombre;
            this.fecha = fecha;
            this.columna = columna;
        }

        public String getNombre() { return nombre; }

        public LocalDate getFecha() { return fecha; }

        public String getGridColumn() { return "grid-column: " + columna + " / span 1"; }
    }
}
