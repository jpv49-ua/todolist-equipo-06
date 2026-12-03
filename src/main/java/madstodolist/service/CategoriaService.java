package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.model.Categoria;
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
            throw new CategoriaServiceException("El nombre de la categoría no puede estar vacío");
        }
        return nombre.trim();
    }

    @Transactional
    public CategoriaData nuevaCategoriaUsuario(Long idUsuario, String nombre) {
        logger.debug("Añadiendo categoría " + nombre + " al usuario " + idUsuario);
        String nombreLimpio = nombreValido(nombre);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new CategoriaServiceException("Usuario " + idUsuario + " no existe");
        }
        if (categoriaRepository.existsByUsuarioIdAndNombreIgnoreCase(idUsuario, nombreLimpio)) {
            throw new CategoriaServiceException("Ya tienes una categoría llamada " + nombreLimpio);
        }
        Categoria categoria = categoriaRepository.save(new Categoria(usuario, nombreLimpio));
        return modelMapper.map(categoria, CategoriaData.class);
    }

    @Transactional
    public CategoriaData nuevaCategoriaEquipo(Long idEquipo, String nombre) {
        logger.debug("Añadiendo categoría " + nombre + " al equipo " + idEquipo);
        String nombreLimpio = nombreValido(nombre);
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new CategoriaServiceException("Equipo " + idEquipo + " no existe");
        }
        if (categoriaRepository.existsByEquipoIdAndNombreIgnoreCase(idEquipo, nombreLimpio)) {
            throw new CategoriaServiceException("El equipo ya tiene una categoría llamada " + nombreLimpio);
        }
        Categoria categoria = categoriaRepository.save(new Categoria(equipo, nombreLimpio));
        return modelMapper.map(categoria, CategoriaData.class);
    }

    @Transactional(readOnly = true)
    public List<CategoriaData> allCategoriasUsuario(Long idUsuario) {
        return categoriaRepository.findByUsuarioIdOrderByNombreAsc(idUsuario).stream()
                .map(categoria -> modelMapper.map(categoria, CategoriaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CategoriaData> allCategoriasEquipo(Long idEquipo) {
        return categoriaRepository.findByEquipoIdOrderByNombreAsc(idEquipo).stream()
                .map(categoria -> modelMapper.map(categoria, CategoriaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CategoriaData findById(Long idCategoria) {
        Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
        if (categoria == null) return null;
        return modelMapper.map(categoria, CategoriaData.class);
    }

    // Borra la categoría. Sus tareas no se borran: se quedan sin categoría.
    @Transactional
    public void borraCategoria(Long idCategoria) {
        logger.debug("Borrando categoría " + idCategoria);
        Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
        if (categoria == null) {
            throw new CategoriaServiceException("No existe categoría con id " + idCategoria);
        }
        tareaRepository.findByCategoriaId(idCategoria).forEach(tarea -> tarea.setCategoria(null));
        categoriaRepository.delete(categoria);
    }
}
