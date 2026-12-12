package madstodolist.controller;

import madstodolist.dto.TareaData;
import madstodolist.service.TareaService;
import madstodolist.service.TareaServiceException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

// Arrastrar una tarea a otro día del calendario (personal o de equipo): mueve sus fechas y deja
// el aviso de cómo han quedado, o el error si no se ha podido
final class MoverFechas {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private MoverFechas() {}

    static void mueve(TareaService tareaService, Long idTarea, long dias, RedirectAttributes flash) {
        try {
            TareaData tarea = tareaService.desplazaFechas(idTarea, dias);
            flash.addFlashAttribute("mensaje", "Fechas de «" + tarea.getTitulo() + "» movidas: "
                    + describe(tarea.getFechaInicio(), tarea.getFechaFin()));
        } catch (TareaServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
    }

    // «13/12/2026 → 15/12/2026», «desde 13/12/2026» o «hasta 15/12/2026»
    static String describe(LocalDate inicio, LocalDate fin) {
        if (inicio != null && fin != null) {
            return inicio.format(FECHA) + " → " + fin.format(FECHA);
        }
        return inicio != null ? "desde " + inicio.format(FECHA) : "hasta " + fin.format(FECHA);
    }
}
