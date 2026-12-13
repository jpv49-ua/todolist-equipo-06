package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.controller.exception.CategoriaNotFoundException;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.CategoriaData;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.CategoriaServiceException;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Gestión de las categorías de tareas: las personales de cada usuario
// y las de cada equipo (que gestiona cualquier miembro del equipo)
@Controller
public class CategoriaController {

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    Mensajes mensajes;

    // Comprueba que hay un usuario logeado y lo devuelve (401 si no)
    private UsuarioData comprobarUsuarioLogeado() {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null)
            throw new UsuarioNoLogeadoException();
        UsuarioData usuario = usuarioService.findById(idUsuarioLogeado);
        if (usuario == null)
            throw new UsuarioNoLogeadoException();
        return usuario;
    }

    // Comprueba que el usuario logeado es el indicado (401 si no)
    private UsuarioData comprobarUsuarioLogeado(Long idUsuario) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        if (!usuario.getId().equals(idUsuario))
            throw new UsuarioNoLogeadoException();
        return usuario;
    }

    // Comprueba que el equipo existe (404) y que el usuario es miembro (401)
    private EquipoData comprobarMiembroDeEquipo(Long idEquipo, UsuarioData usuario) {
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        if (!equipoService.esMiembroDeEquipo(idEquipo, usuario.getId()))
            throw new UsuarioNoMiembroEquipoException();
        return equipo;
    }

    // Categorías personales

    // Adónde lleva «Volver» desde una lista de categorías: la página desde la que se abrió
    // (ver Volver), salvo que sea la propia lista; si no, la de siempre
    private static String urlVolver(String volver, String lista, String porDefecto) {
        String url = Volver.seguro(volver, porDefecto);
        return url.equals(lista) || url.startsWith(lista + "?") ? porDefecto : url;
    }

    // Vuelve a la lista de categorías sin perder adónde lleva su «Volver»
    private static String redirigeALista(String lista, String volver, RedirectAttributes flash) {
        if (Volver.esRutaLocal(volver)) {
            flash.addAttribute("volver", volver);
        }
        return "redirect:" + lista;
    }

    @GetMapping("/usuarios/{id}/categorias")
    public String listaCategoriasUsuario(@PathVariable(value="id") Long idUsuario,
                                         @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado(idUsuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("titulo", mensajes.texto("menu.misCategorias"));
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("urlCrear", "/usuarios/" + idUsuario + "/categorias");
        model.addAttribute("urlVolver", urlVolver(volver, "/usuarios/" + idUsuario + "/categorias",
                "/usuarios/" + idUsuario + "/tareas"));
        model.addAttribute("textoVolver", mensajes.texto("comun.volver"));
        model.addAttribute("colores", ColorCategoriaEnum.values());
        return "listaCategorias";
    }

    @PostMapping("/usuarios/{id}/categorias")
    public String nuevaCategoriaUsuario(@PathVariable(value="id") Long idUsuario,
                                        @RequestParam(required = false) String nombre,
                                        @RequestParam(required = false) ColorCategoriaEnum color,
                                        @RequestParam(value="volver", required=false) String volver,
                                        RedirectAttributes flash) {
        comprobarUsuarioLogeado(idUsuario);
        try {
            categoriaService.nuevaCategoriaUsuario(idUsuario, nombre, color);
            flash.addFlashAttribute("mensaje", mensajes.texto("categorias.creada"));
        } catch (CategoriaServiceException e) {
            flash.addFlashAttribute("error", mensajes.error(e));
        }
        return redirigeALista("/usuarios/" + idUsuario + "/categorias", volver, flash);
    }

    // Categorías de equipo

    @GetMapping("/equipos/{id}/categorias")
    public String listaCategoriasEquipo(@PathVariable(value="id") Long idEquipo,
                                        @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("titulo", mensajes.texto("categorias.deEquipo", equipo.getNombre()));
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("urlCrear", "/equipos/" + idEquipo + "/categorias");
        model.addAttribute("urlVolver", urlVolver(volver, "/equipos/" + idEquipo + "/categorias",
                "/equipos/" + idEquipo));
        model.addAttribute("textoVolver", mensajes.texto("comun.volver"));
        model.addAttribute("colores", ColorCategoriaEnum.values());
        return "listaCategorias";
    }

    @PostMapping("/equipos/{id}/categorias")
    public String nuevaCategoriaEquipo(@PathVariable(value="id") Long idEquipo,
                                       @RequestParam(required = false) String nombre,
                                       @RequestParam(required = false) ColorCategoriaEnum color,
                                       @RequestParam(value="volver", required=false) String volver,
                                       RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        try {
            categoriaService.nuevaCategoriaEquipo(idEquipo, nombre, color);
            flash.addFlashAttribute("mensaje", mensajes.texto("categorias.creada"));
        } catch (CategoriaServiceException e) {
            flash.addFlashAttribute("error", mensajes.error(e));
        }
        return redirigeALista("/equipos/" + idEquipo + "/categorias", volver, flash);
    }

    // Borra una categoría personal del usuario logeado o de uno de sus equipos.
    // Las tareas que la tenían se quedan sin categoría.
    @PostMapping("/categorias/{id}/borrar")
    public String borrarCategoria(@PathVariable(value="id") Long idCategoria,
                                  @RequestParam(value="volver", required=false) String volver, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        CategoriaData categoria = categoriaService.findById(idCategoria);
        if (categoria == null)
            throw new CategoriaNotFoundException();

        String urlVolver;
        if (categoria.getEquipoId() != null) {
            comprobarMiembroDeEquipo(categoria.getEquipoId(), usuario);
            urlVolver = "/equipos/" + categoria.getEquipoId() + "/categorias";
        } else {
            comprobarUsuarioLogeado(categoria.getUsuarioId());
            urlVolver = "/usuarios/" + categoria.getUsuarioId() + "/categorias";
        }

        categoriaService.borraCategoria(idCategoria);
        flash.addFlashAttribute("mensaje", mensajes.texto("categorias.borrada"));
        return redirigeALista(urlVolver, volver, flash);
    }
}
