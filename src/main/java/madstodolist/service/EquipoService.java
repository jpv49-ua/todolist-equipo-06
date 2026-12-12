package madstodolist.service;

import madstodolist.config.Mensajes;
import madstodolist.config.WebConfig;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.repository.HitoRepository;
import madstodolist.repository.RolEquipoRepository;
import madstodolist.model.EstadoSolicitudEnum;
import madstodolist.model.Usuario;
import madstodolist.repository.*;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static madstodolist.service.ExcepcionConCodigo.args;

@Service
public class EquipoService {

    @Autowired
    EquipoRepository equipoRepository;

    @Autowired
    HitoRepository hitoRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    CategoriaRepository categoriaRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    RolEquipoRepository rolEquipoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    SolicitudEquipoRepository solicitudEquipoRepository;

    private void comprobarNombreValido(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new EquipoServiceException("equipo.error.nombreVacio", args());
        }
        if (Textos.excede(nombre, Textos.MAX_NOMBRE)) {
            throw new EquipoServiceException("textos.equipoNombreLargo", args(String.valueOf(Textos.MAX_NOMBRE)));
        }
    }

    //Password == null  => equipo público
    //Password en blanco => error: han marcado privado sin escribir nada
    private String hashearPassword(String password) {
        if (password == null) return null;
        if (password.trim().isEmpty())
            throw new EquipoServiceException("equipo.error.privadoSinPassword", args());
        return passwordEncoder.encode(password);
    }

    @Transactional
    public EquipoData crearEquipo(String nombre) {
        comprobarNombreValido(nombre);
        Equipo equipo = new Equipo(nombre);
        equipoRepository.save(equipo);
        return aEquipoData(equipo);
    }

    //Crea un equipo con un líder
    @Transactional
    public EquipoData crearEquipo(String nombre, Long idAdministrador) {
        return crearEquipo(nombre, idAdministrador, null);
    }

    //Crea un equipo con líder y, opcionalmente, contraseña. password null => equipo público
    @Transactional
    public EquipoData crearEquipo(String nombre, Long idAdministrador, String password) {
        comprobarNombreValido(nombre);
        String hash = hashearPassword(password);
        Usuario administrador = usuarioRepository.findById(idAdministrador).orElse(null);
        if (administrador == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(idAdministrador));
        }
        Equipo equipo = new Equipo(nombre);
        equipo.setAdministrador(administrador);
        equipo.setPassword(hash);
        equipo.addUsuario(administrador);
        equipoRepository.save(equipo);
        return aEquipoData(equipo);
    }

    // Comprueba que un límite de tareas en progreso es válido: null (sin límite) o al menos 1
    public void compruebaLimiteEnProgreso(Integer limite) {
        if (limite != null && limite < 1) {
            throw new EquipoServiceException("equipo.error.limiteMinimo", args());
        }
    }

    // Cambia el límite de tareas en progreso del equipo (null: sin límite)
    @Transactional
    public EquipoData cambiaLimiteEnProgreso(Long id, Integer limite) {
        compruebaLimiteEnProgreso(limite);
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        equipo.setLimiteEnProgreso(limite);
        return modelMapper.map(equipoRepository.save(equipo), EquipoData.class);
    }

    // Número de tareas del equipo que están en progreso
    @Transactional(readOnly = true)
    public int tareasEnProgreso(Long id) {
        return (int) tareaRepository.findByEquipoIdOrderByIdAsc(id).stream()
                .filter(t -> t.getEstado() == EstadoTareaEnum.IN_PROGRESS).count();
    }

    // Aviso si el equipo tiene más tareas en progreso que su límite (null si no lo supera o no tiene)
    @Transactional(readOnly = true)
    public String avisoLimiteEnProgreso(Long id) {
        return avisoLimiteEnProgreso(id, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // Como la anterior, en el idioma indicado
    @Transactional(readOnly = true)
    public String avisoLimiteEnProgreso(Long id, Locale idioma) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null || equipo.getLimiteEnProgreso() == null) {
            return null;
        }
        int enProgreso = tareasEnProgreso(id);
        if (enProgreso <= equipo.getLimiteEnProgreso()) {
            return null;
        }
        return Mensajes.enIdioma(idioma, "equipo.avisoLimite", String.valueOf(enProgreso),
                String.valueOf(equipo.getLimiteEnProgreso()));
    }

    @Transactional
    public EquipoData modificarNombreEquipo(Long id, String nombre) {
        comprobarNombreValido(nombre);
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        equipo.setNombre(nombre);
        return aEquipoData(equipo);
    }

    @Transactional
    public void eliminarEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        // Hay que actualizar ambas colecciones antes de borrar, porque
        // JPA/Hibernate no lo hace automáticamente
        new ArrayList<>(equipo.getUsuarios()).forEach(equipo::removeUsuario);
        // Las tareas del equipo se eliminan con él. Antes se quitan de la colección
        // de tareas de su responsable, porque JPA no lo hace automáticamente
        tareaRepository.findByEquipoIdOrderByIdAsc(id).forEach(tarea -> {
            tarea.setUsuario(null);
            tarea.getResponsables().clear();
            tareaRepository.delete(tarea);
        });
        // Sus hitos también
        hitoRepository.deleteAll(hitoRepository.findByEquipoId(id));
        // Las categorías del equipo desaparecen con él (sus tareas se quedan sin categoría)
        categoriaRepository.findByEquipoIdOrderByNombreAsc(id)
                .forEach(categoria -> categoriaService.borraCategoria(categoria.getId()));

        // Las solicitudes de acceso desaparecen con el equipo
        solicitudEquipoRepository.deleteAll(solicitudEquipoRepository.findByEquipoId(id));

        equipoRepository.delete(equipo);
    }

    @Transactional(readOnly = true)
    public EquipoData recuperarEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        return aEquipoData(equipo);
    }

    @Transactional(readOnly = true)
    public List<EquipoData> findAllOrdenadoPorNombre() {
        return equipoRepository.findAll().stream()
                .sorted(Comparator.comparing(Equipo::getNombre))
                .map(equipo -> aEquipoData(equipo))
                .collect(Collectors.toList());
    }

    // Los equipos cuyo nombre contiene el texto, sin distinguir mayúsculas ni tildes,
    // ordenados por nombre. Sin texto (null o en blanco), todos
    @Transactional(readOnly = true)
    public List<EquipoData> buscarEquipos(String texto) {
        if (texto == null || texto.isBlank()) {
            return findAllOrdenadoPorNombre();
        }
        String buscado = Textos.normaliza(texto.trim());
        return findAllOrdenadoPorNombre().stream()
                .filter(equipo -> Textos.normaliza(equipo.getNombre()).contains(buscado))
                .collect(Collectors.toList());
    }

    @Transactional
    public void añadirUsuarioAEquipo(Long id, Long id1) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        Usuario usuario = usuarioRepository.findById(id1).orElse(null);
        if (usuario == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(id1));
        }
        if (equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException("equipo.error.yaPertenece", args(id1, id));
        }
        equipo.addUsuario(usuario);
    }

    //Actualiza la privacidad del equipo desde el formulario de editar.
    //Si sigue siendo privado y no escriben contraseña nueva, se mantiene la que tenía.
    @Transactional
    public void actualizarPrivacidadEquipo(Long idEquipo, boolean privado, String password) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(idEquipo));
        }
        if (!privado) {
            equipo.setPassword(null);
            return;
        }
        boolean sinEscribir = password == null || password.trim().isEmpty();
        if (sinEscribir) {
            if (!esPrivado(equipo)) {
                throw new EquipoServiceException("equipo.error.privadoSinPassword", args());
            }
            return;
        }
        equipo.setPassword(passwordEncoder.encode(password));
    }

    //Un usuario se une a un equipo. Si es privado, tiene que acertar la contraseña
    @Transactional
    public void unirseAEquipo(Long idEquipo, Long idUsuario, String password) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(idEquipo));
        }
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(idUsuario));
        }
        //El administrador de la aplicación entra en cualquier equipo
        if (esPrivado(equipo) && !usuario.isAdmin()
                && (password == null || !passwordEncoder.matches(password, equipo.getPassword()))) {
            throw new EquipoServiceException("equipo.error.passwordIncorrecta", args());
        }
        añadirUsuarioAEquipo(idEquipo, idUsuario);
    }

    //Saca a un usuario del equipo, ya sea porque se va o porque lo expulsan.
    //El líder no puede salir sin ceder antes el liderazgo, y las tareas del equipo que tuviera asignadas quedan sin responsable, no se borran.
    //También pierde sus roles del equipo: si vuelve a entrar, no los recupera.
    @Transactional
    public void eliminarUsuarioDeEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(equipoId));
        }
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(usuarioId));
        }
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new EquipoServiceException("equipo.error.noPertenece", args(usuarioId, equipoId));
        }
        Usuario administrador = equipo.getAdministrador();
        if (administrador != null && administrador.getId().equals(usuarioId)) {
            throw new EquipoServiceException("equipo.error.liderNoPuedeSalir", args());
        }

        // Sus tareas del equipo se quedan en el equipo, pero deja de ser uno de sus responsables
        tareaRepository.findByEquipoIdOrderByIdAsc(equipoId)
                .forEach(tarea -> tarea.getResponsables().remove(usuario));
        rolEquipoRepository.findByEquipoIdOrderByNombreAsc(equipoId)
                .forEach(rol -> rol.removeUsuario(usuario));

        equipo.removeUsuario(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioData> usuariosEquipo(Long id) {
        Equipo equipo = equipoRepository.findById(id).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(id));
        }
        return equipo.getUsuarios().stream()
                .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public boolean esMiembroDeEquipo(Long equipoId, Long usuarioId) {

        Equipo equipo = equipoRepository.findById(equipoId).orElse(null);
        if(equipo == null) {

            throw new EquipoServiceException("equipo.error.noExiste", args(equipoId));
        }

        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if(usuario == null) {

            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(usuarioId));
        }

        return equipo.getUsuarios().contains(usuario);
    }

    @Transactional(readOnly = true)
    public boolean esAdministradorDeEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(equipoId));
        }
        Usuario administrador = equipo.getAdministrador();
        if (administrador == null || !administrador.getId().equals(usuarioId)) {
            return false;
        }
        // Un ex-miembro no sigue siendo líder aunque la columna lo diga
        return equipo.getUsuarios().stream().anyMatch(u -> u.getId().equals(usuarioId));
    }

    @Transactional(readOnly = true)
    public List<EquipoData> equiposUsuario(Long id) {
        Usuario usuario = usuarioRepository.findById(id).orElse(null);
        if (usuario == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(id));
        }
        return usuario.getEquipos().stream()
                .sorted(Comparator.comparing(Equipo::getNombre))
                .map(equipo -> aEquipoData(equipo))
                .collect(Collectors.toList());
    }

    @Transactional
    public void cambiarAdministrador(Long equipoId, Long nuevoAdministradorId) {
        Equipo equipo = equipoRepository.findById(equipoId).orElse(null);
        if (equipo == null) {
            throw new EquipoServiceException("equipo.error.noExiste", args(equipoId));
        }
        Usuario nuevo = usuarioRepository.findById(nuevoAdministradorId).orElse(null);
        if (nuevo == null) {
            throw new EquipoServiceException("equipo.error.usuarioNoExiste", args(nuevoAdministradorId));
        }
        if (!equipo.getUsuarios().contains(nuevo)) {
            throw new EquipoServiceException("equipo.error.noPertenece", args(nuevoAdministradorId, equipoId));
        }
        equipo.setAdministrador(nuevo);
    }

    private boolean esPrivado(Equipo equipo) {
        return equipo.getPassword() != null && !equipo.getPassword().isEmpty();
    }

    // Convierte a DTO rellenando 'privado', que ModelMapper no puede
    // deducir porque en el modelo no existe ese campo.
    private EquipoData aEquipoData(Equipo equipo) {
        EquipoData equipoData = modelMapper.map(equipo, EquipoData.class);
        equipoData.setPrivado(esPrivado(equipo));
        equipoData.setGithubProyecto(equipo.getTableroGitHub() == null ? null : equipo.getTableroGitHub().getUrl());
        return equipoData;
    }
}
