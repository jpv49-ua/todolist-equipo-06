package madstodolist.dto;

import madstodolist.config.Mensajes;
import madstodolist.config.WebConfig;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// Vista «Hoy»: las tareas pendientes repartidas en Vencidas, Hoy, Mañana y Próximos 7 días.
// Cuenta la fecha de fin; si no tiene, la de inicio (una tarea ya empezada sin fecha de fin sale en
// Hoy). Las que no tienen fechas o acaban más adelante no salen. Dentro de cada grupo, primero las
// que acaban antes (las que no tienen fecha de fin, al final) y, el mismo día, las de más prioridad.
// Los grupos vacíos no se muestran.
public class AgendaDias {

    public static class Grupo {
        private final String id;
        private final String titulo;
        private final List<TareaData> tareas;

        Grupo(String id, String titulo, List<TareaData> tareas) {
            this.id = id;
            this.titulo = titulo;
            this.tareas = tareas;
        }

        public String getId() { return id; }
        public String getTitulo() { return titulo; }
        public List<TareaData> getTareas() { return tareas; }
    }

    private static final Comparator<TareaData> ORDEN = Comparator
            .comparing(TareaData::getFechaFin, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(TareaData::getPrioridad, Comparator.nullsLast(
                    Comparator.comparing(PrioridadTareaEnum::ordinal).reversed()))
            .thenComparing(TareaData::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final List<Grupo> grupos = new ArrayList<>();
    private final String fechaHoy;
    private final Locale idioma;

    public AgendaDias(LocalDate hoy, Collection<TareaData> tareas) {
        this(hoy, tareas, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // idioma: el de la página, para la fecha de la cabecera y los nombres de los grupos
    public AgendaDias(LocalDate hoy, Collection<TareaData> tareas, Locale idioma) {
        this.idioma = idioma;
        // «Sábado, 12 de diciembre» o «Saturday, December 12», para la cabecera
        String fecha = hoy.format(DateTimeFormatter.ofPattern(Mensajes.enIdioma(idioma, "hoy.formatoFecha"), idioma));
        this.fechaHoy = Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1);
        List<TareaData> pendientes = tareas.stream()
                .filter(t -> t.getEstado() != EstadoTareaEnum.DONE
                        && t.getEstado() != EstadoTareaEnum.DESCARTADA)
                .filter(t -> fechaClave(t) != null)
                .collect(Collectors.toList());
        añade("vencidas", pendientes, t -> t.getFechaFin() != null && t.getFechaFin().isBefore(hoy));
        añade("hoy", pendientes, t -> fechaClave(t).isEqual(hoy)
                || (t.getFechaFin() == null && t.getFechaInicio().isBefore(hoy)));
        añade("manana", pendientes, t -> fechaClave(t).isEqual(hoy.plusDays(1)));
        añade("semana", pendientes, t -> fechaClave(t).isAfter(hoy.plusDays(1))
                && !fechaClave(t).isAfter(hoy.plusDays(7)));
    }

    private void añade(String id, List<TareaData> tareas, Predicate<TareaData> enGrupo) {
        String titulo = Mensajes.enIdioma(idioma, "hoy.grupo." + id);
        List<TareaData> delGrupo = tareas.stream().filter(enGrupo).sorted(ORDEN).collect(Collectors.toList());
        if (!delGrupo.isEmpty()) {
            grupos.add(new Grupo(id, titulo, delGrupo));
        }
    }

    private static LocalDate fechaClave(TareaData tarea) {
        return tarea.getFechaFin() != null ? tarea.getFechaFin() : tarea.getFechaInicio();
    }

    public List<Grupo> getGrupos() {
        return grupos;
    }

    public String getFechaHoy() {
        return fechaHoy;
    }

    public boolean isVacia() {
        return grupos.isEmpty();
    }
}
