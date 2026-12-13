package madstodolist.controller;

import madstodolist.config.Mensajes;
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

    static void mueve(TareaService tareaService, Mensajes mensajes, Long idTarea, long dias, RedirectAttributes flash) {
        try {
            TareaData tarea = tareaService.desplazaFechas(idTarea, dias);
            flash.addFlashAttribute("mensaje", mensajes.texto("calendario.fechasMovidas", tarea.getTitulo(),
                    describe(mensajes, tarea.getFechaInicio(), tarea.getFechaFin())));
        } catch (TareaServiceException e) {
            flash.addFlashAttribute("error", mensajes.error(e));
        }
    }

    // «13/12/2026 → 15/12/2026», «desde 13/12/2026» o «hasta 15/12/2026» (en el idioma de la página)
    static String describe(Mensajes mensajes, LocalDate inicio, LocalDate fin) {
        if (inicio != null && fin != null) {
            return inicio.format(FECHA) + " → " + fin.format(FECHA);
        }
        return inicio != null ? mensajes.texto("calendario.fechasDesde", inicio.format(FECHA))
                : mensajes.texto("calendario.fechasHasta", fin.format(FECHA));
    }
}
