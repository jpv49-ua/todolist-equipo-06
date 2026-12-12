package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.model.Categoria;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.Equipo;
import madstodolist.model.Usuario;
import madstodolist.repository.CategoriaRepository;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

import static madstodolist.service.ExcepcionConCodigo.args;

// Categorías con las que cada usuario (o cada equipo) clasifica sus tareas
@Service
public class CategoriaService {

    Logger logger = LoggerFactory.getLogger(CategoriaService.class);

    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private ModelMapper modelMapper;

    // Devuelve el nombre sin espacios sobrantes, o lanza excepción si queda vacío
    private String nombreValido(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new CategoriaServiceException("categoria.error.nombreVacio", args());
        }
        if (Textos.excede(nombre, Textos.MAX_NOMBRE)) {
            throw new CategoriaServiceException("textos.categoriaNombreLarga", args(String.valueOf(Textos.MAX_NOMBRE)));
        }
        return nombre.trim();
    }

    // Sin color, la categoría queda en gris
    @Transactional
    public CategoriaData nuevaCategoriaUsuario(Long idUsuario, String nombre) {
        return nuevaCategoriaUsuario(idUsuario, nombre, null);
    }

    @Transactional
    public CategoriaData nuevaCategoriaUsuario(Long idUsuario, String nombre, ColorCategoriaEnum color) {
        logger.debug("Añadiendo categoría " + nombre + " al usuario " + idUsuario);
        String nombreLimpio = nombreValido(nombre);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new CategoriaServiceException("Usuario " + idUsuario + " no existe");
        }
        if (categoriaRepository.existsByUsuarioIdAndNombreIgnoreCase(idUsuario, nombreLimpio)) {
            throw new CategoriaServiceException("categoria.error.repetidaUsuario", args(nombreLimpio));
        }
        Categoria categoria = new Categoria(usuario, nombreLimpio);
        if (color != null) categoria.setColor(color);
        categoria = categoriaRepository.save(categoria);
        return aData(categoria);
    }

    @Transactional
    public CategoriaData nuevaCategoriaEquipo(Long idEquipo, String nombre) {
        return nuevaCategoriaEquipo(idEquipo, nombre, null);
    }

    @Transactional
    public CategoriaData nuevaCategoriaEquipo(Long idEquipo, String nombre, ColorCategoriaEnum color) {
        logger.debug("Añadiendo categoría " + nombre + " al equipo " + idEquipo);
        String nombreLimpio = nombreValido(nombre);
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new CategoriaServiceException("Equipo " + idEquipo + " no existe");
        }
        if (categoriaRepository.existsByEquipoIdAndNombreIgnoreCase(idEquipo, nombreLimpio)) {
            throw new CategoriaServiceException("categoria.error.repetidaEquipo", args(nombreLimpio));
        }
        Categoria categoria = new Categoria(equipo, nombreLimpio);
        if (color != null) categoria.setColor(color);
        categoria = categoriaRepository.save(categoria);
        return aData(categoria);
    }

    @Transactional(readOnly = true)
    public List<CategoriaData> allCategoriasUsuario(Long idUsuario) {
        return categoriaRepository.findByUsuarioIdOrderByNombreAsc(idUsuario).stream()
                .map(categoria -> aData(categoria))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CategoriaData> allCategoriasEquipo(Long idEquipo) {
        return categoriaRepository.findByEquipoIdOrderByNombreAsc(idEquipo).stream()
                .map(categoria -> aData(categoria))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CategoriaData findById(Long idCategoria) {
        Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
        if (categoria == null) return null;
        return aData(categoria);
    }

    // Borra la categoría. Sus tareas no se borran: se quedan sin ella.
    @Transactional
    public void borraCategoria(Long idCategoria) {
        logger.debug("Borrando categoría " + idCategoria);
        Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
        if (categoria == null) {
            throw new CategoriaServiceException("No existe categoría con id " + idCategoria);
        }
        tareaRepository.findByCategoriasId(idCategoria).forEach(tarea -> tarea.getCategorias().remove(categoria));
        categoriaRepository.delete(categoria);
    }

    private CategoriaData aData(Categoria categoria) {
        CategoriaData datos = modelMapper.map(categoria, CategoriaData.class);
        datos.setEnGitHub(categoria.getGithubLabelId() != null && categoria.getEquipo() != null
                && categoria.getEquipo().getGithubRepo() != null);
        return datos;
    }
}
