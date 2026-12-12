package madstodolist.dto;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

// Vista «Hoy» (pendiente)
public class AgendaDias {

    public static class Grupo {
        public String getTitulo() { return null; }
        public List<TareaData> getTareas() { return List.of(); }
    }

    public AgendaDias(LocalDate hoy, Collection<TareaData> tareas) {
    }

    public List<Grupo> getGrupos() { return List.of(); }

    public boolean isVacia() { return false; }
}
