package madstodolist.service;

import madstodolist.dto.RolEquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.model.RolEquipo;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.RolEquipoRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

//Roles que el líder define dentro de su equipo y reparte entre los miembros.
@Service
public class RolEquipoService {

    @Autowired
    private RolEquipoRepository rolEquipoRepository;

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ModelMapper modelMapper;

    private Equipo recuperarEquipo(Long equipoId) {
        Equipo equipo = equipoRepository.findById(equipoId).orElse(null);
        if (equipo == null) {
            throw new RolEquipoServiceException("Equipo " + equipoId + " no existe");
        }
        return equipo;
    }

    private RolEquipo recuperarRol(Long rolId) {
        RolEquipo rol = rolEquipoRepository.findById(rolId).orElse(null);
        if (rol == null) {
            throw new RolEquipoServiceException("Rol " + rolId + " no existe");
        }
        return rol;
    }

    @Transactional
    public RolEquipoData crearRol(Long equipoId, String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new RolEquipoServiceException("El nombre del rol no puede estar vacío");
        }
        if (Textos.excede(nombre, Textos.MAX_NOMBRE)) {
            throw new RolEquipoServiceException("El nombre del rol no puede tener más de "
                    + Textos.MAX_NOMBRE + " caracteres");
        }
        Equipo equipo = recuperarEquipo(equipoId);
        String limpio = nombre.trim();
        if (rolEquipoRepository.existsByEquipoIdAndNombreIgnoreCase(equipoId, limpio)) {
            throw new RolEquipoServiceException("El equipo " + equipoId
                    + " ya tiene un rol llamado " + limpio);
        }
        RolEquipo rol = new RolEquipo(equipo, limpio);
        rolEquipoRepository.save(rol);
        return modelMapper.map(rol, RolEquipoData.class);
    }

    @Transactional
    public RolEquipoData renombrarRol(Long rolId, String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new RolEquipoServiceException("El nombre del rol no puede estar vacío");
        }
        if (Textos.excede(nombre, Textos.MAX_NOMBRE)) {
            throw new RolEquipoServiceException("El nombre del rol no puede tener más de "
                    + Textos.MAX_NOMBRE + " caracteres");
        }
        RolEquipo rol = recuperarRol(rolId);
        String limpio = nombre.trim();
        if (!limpio.equalsIgnoreCase(rol.getNombre())
                && rolEquipoRepository.existsByEquipoIdAndNombreIgnoreCase(rol.getEquipo().getId(), limpio)) {
            throw new RolEquipoServiceException("El equipo ya tiene un rol llamado " + limpio);
        }
        rol.setNombre(limpio);
        return modelMapper.map(rol, RolEquipoData.class);
    }

    //Al borrar el rol se pierden sus asignaciones, pero nadie sale del equipo
    @Transactional
    public void eliminarRol(Long rolId) {
        RolEquipo rol = recuperarRol(rolId);
        rol.getUsuarios().clear();
        rolEquipoRepository.delete(rol);
    }

    @Transactional(readOnly = true)
    public List<RolEquipoData> rolesEquipo(Long equipoId) {
        recuperarEquipo(equipoId);
        List<RolEquipoData> roles = new ArrayList<>();
        for (RolEquipo rol : rolEquipoRepository.findByEquipoIdOrderByNombreAsc(equipoId)) {
            RolEquipoData data = modelMapper.map(rol, RolEquipoData.class);
            // Se recorre aquí dentro: la colección es perezosa y fuera de la
            // transacción no se puede leer
            data.setMiembros(rol.getUsuarios().stream()
                    // Solo los que siguen en el equipo (quien salió antes de quitarle los roles al salir)
                    .filter(usuario -> rol.getEquipo().getUsuarios().contains(usuario))
                    .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                    .sorted(Comparator.comparing(u -> u.getNombre() != null ? u.getNombre() : u.getEmail(),
                            String.CASE_INSENSITIVE_ORDER))
                    .collect(Collectors.toList()));
            roles.add(data);
        }
        return roles;
    }

    @Transactional
    public void asignarRol(Long rolId, Long usuarioId) {
        RolEquipo rol = recuperarRol(rolId);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null) {
            throw new RolEquipoServiceException("Usuario " + usuarioId + " no existe");
        }
        if (!rol.getEquipo().getUsuarios().contains(usuario)) {
            throw new RolEquipoServiceException("Usuario " + usuarioId
                    + " no pertenece al equipo " + rol.getEquipo().getId());
        }
        rol.addUsuario(usuario);
    }

    @Transactional
    public void quitarRol(Long rolId, Long usuarioId) {
        RolEquipo rol = recuperarRol(rolId);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null) {
            throw new RolEquipoServiceException("Usuario " + usuarioId + " no existe");
        }
        rol.removeUsuario(usuario);
    }

    //Roles de cada miembro del equipo, indexados por el id del usuario.
    @Transactional(readOnly = true)
    public Map<Long, List<RolEquipoData>> rolesPorMiembro(Long equipoId) {
        Map<Long, List<RolEquipoData>> rolesPorMiembro = new HashMap<>();
        for (RolEquipo rol : rolEquipoRepository.findByEquipoIdOrderByNombreAsc(equipoId)) {
            RolEquipoData data = modelMapper.map(rol, RolEquipoData.class);
            for (Usuario usuario : rol.getUsuarios()) {
                if (!rol.getEquipo().getUsuarios().contains(usuario)) {
                    continue;
                }
                rolesPorMiembro.computeIfAbsent(usuario.getId(), id -> new ArrayList<>()).add(data);
            }
        }
        return rolesPorMiembro;
    }
}