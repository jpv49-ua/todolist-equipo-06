package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.ColumnaTablero;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

// Pestaña «Tablero» del equipo: un kanban con una columna por estado, como el tablero de
// GitHub Projects. Arrastrar una tarjeta (o el menú «Mover a…») cambia su estado, con Deshacer.
// Las descartadas solo salen con descartadas=true.
@Controller
public class TableroController {

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    HitoService hitoService;

    @Autowired
    ManagerUserSession managerUserSession;

    // Filtros del tablero, que se conservan al mover una tarjeta
    public static class FiltrosTablero {
        private Long categoria;
        private Long responsable;
        private Long hito;
        private boolean destacadas;
        private boolean descartadas;

        public Long getCategoria() { return categoria; }
        public void setCategoria(Long categoria) { this.categoria = categoria; }
        public Long getResponsable() { return responsable; }
        public void setResponsable(Long responsable) { this.responsable = responsable; }
        public Long getHito() { return hito; }
        public void setHito(Long hito) { this.hito = hito; }
        public boolean isDestacadas() { return destacadas; }
        public void setDestacadas(boolean destacadas) { this.destacadas = destacadas; }
        public boolean isDescartadas() { return descartadas; }
        public void setDescartadas(boolean descartadas) { this.descartadas = descartadas; }

        boolean deja(TareaData t) {
            return (responsable == null || t.getResponsableIds().contains(responsable))
                    && (hito == null || hito.equals(t.getHitoId()))
                    && (descartadas || t.getEstado() != EstadoTareaEnum.DESCARTADA);
        }

        String redirige(Long idEquipo, RedirectAttributes redirect) {
            if (categoria != null) redirect.addAttribute("categoria", categoria);
            if (responsable != null) redirect.addAttribute("responsable", responsable);
            if (hito != null) redirect.addAttribute("hito", hito);
            if (destacadas) redirect.addAttribute("destacadas", true);
            if (descartadas) redirect.addAttribute("descartadas", true);
            return "redirect:/equipos/" + idEquipo + "/tablero";
        }
    }

    private UsuarioData comprobarMiembro(Long idEquipo, Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        if (!equipoService.esMiembroDeEquipo(idEquipo, usuario.getId())) {
            throw new UsuarioNoMiembroEquipoException();
        }
        if (model != null) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("logeado", true);
            model.addAttribute("equipo", equipo);
        }
        return usuario;
    }

    @GetMapping("/equipos/{id}/tablero")
    public String tableroEquipo(@PathVariable("id") Long idEquipo, @ModelAttribute("filtros") FiltrosTablero filtros,
                                Model model) {
        comprobarMiembro(idEquipo, model);

        List<TareaData> tareas = tareaService.allTareasEquipo(idEquipo, filtros.getCategoria(),
                        filtros.isDestacadas(), true).stream()
                .filter(filtros::deja)
                .collect(Collectors.toList());

        List<ColumnaTablero> columnas = new ArrayList<>();
        for (EstadoTareaEnum estado : EstadoTareaEnum.values()) {
            if (estado == EstadoTareaEnum.DESCARTADA && !filtros.isDescartadas()) {
                continue;
            }
            columnas.add(new ColumnaTablero(estado, tareas.stream()
                    .filter(t -> t.getEstado() == estado).collect(Collectors.toList())));
        }

        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        miembros.sort(Comparator.comparing((UsuarioData m) -> m.getNombre() != null ? m.getNombre() : m.getEmail(),
                String.CASE_INSENSITIVE_ORDER));

        model.addAttribute("columnas", columnas);
        model.addAttribute("estados", EstadoTareaEnum.values());
        model.addAttribute("numTareas", tareas.size());
        model.addAttribute("miembros", miembros);
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("categoriaSeleccionada", filtros.getCategoria());
        model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo));
        model.addAttribute("hitoSeleccionado", filtros.getHito());
        return "tableroEquipo";
    }

    // Cambia el estado de una tarea del equipo desde el tablero (arrastrando la tarjeta, con el
    // menú «Mover a…» o con Deshacer) y vuelve al tablero con los mismos filtros
    @PostMapping("/equipos/{id}/tareas/{idTarea}/mover")
    public String moverTarea(@PathVariable("id") Long idEquipo, @PathVariable("idTarea") Long idTarea,
                             @RequestParam EstadoTareaEnum estado,
                             @ModelAttribute FiltrosTablero filtros, RedirectAttributes redirect) {
        comprobarMiembro(idEquipo, null);
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || !idEquipo.equals(tarea.getEquipoId())) {
            throw new TareaNotFoundException();
        }

        if (tarea.getEstado() != estado) {
            tareaService.cambiaEstadoTarea(idTarea, estado);
            redirect.addFlashAttribute("mensaje", "«" + tarea.getTitulo() + "» pasa a " + estado.getDescripcion());
            redirect.addFlashAttribute("deshacerTareaId", idTarea);
            redirect.addFlashAttribute("deshacerEstado", tarea.getEstado());
        }
        return filtros.redirige(idEquipo, redirect);
    }
}
