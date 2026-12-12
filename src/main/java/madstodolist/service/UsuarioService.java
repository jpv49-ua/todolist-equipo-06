package madstodolist.service;

import madstodolist.dto.UsuarioData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static madstodolist.service.ExcepcionConCodigo.args;

@Service
public class UsuarioService {

    // SIN_PASSWORD: el usuario se creó al entrar con GitHub o Google y aún no tiene contraseña
    public enum LoginStatus {LOGIN_OK, USER_NOT_FOUND, ERROR_PASSWORD, USER_BLOCKED, SIN_PASSWORD}

    // Proveedores con los que se puede entrar sin contraseña
    public enum ProveedorLogin {GITHUB, GOOGLE}

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ModelMapper modelMapper;

    @Transactional(readOnly = true)
    public LoginStatus login(String eMail, String password) {
        Optional<Usuario> usuario = usuarioRepository.findByEmail(eMail);
        if (!usuario.isPresent()) {
            return LoginStatus.USER_NOT_FOUND;
        } else if (usuario.get().getPassword() == null) {
            return LoginStatus.SIN_PASSWORD;
        } else if (!usuario.get().getPassword().equals(password)) {
            return LoginStatus.ERROR_PASSWORD;
        } else if (usuario.get().isBloqueado()) {
            return LoginStatus.USER_BLOCKED;
        } else {
            return LoginStatus.LOGIN_OK;
        }
    }

    // Se añade un usuario en la aplicación.
    // El email y password del usuario deben ser distinto de null
    // El email no debe estar registrado en la base de datos
    // Solo puede existir un usuario administrador
    @Transactional
    public UsuarioData registrar(UsuarioData usuario) {
        Optional<Usuario> usuarioBD = usuarioRepository.findByEmail(usuario.getEmail());
        if (usuarioBD.isPresent())
            throw new UsuarioServiceException("El usuario " + usuario.getEmail() + " ya está registrado");
        else if (usuario.getEmail() == null)
            throw new UsuarioServiceException("El usuario no tiene email");
        else if (usuario.getPassword() == null)
            throw new UsuarioServiceException("El usuario no tiene password");
        else if (usuario.isAdmin() && existeAdministrador())
            throw new UsuarioServiceException("Ya existe un usuario administrador");
        else {
            Usuario usuarioNuevo = modelMapper.map(usuario, Usuario.class);
            usuarioNuevo = usuarioRepository.save(usuarioNuevo);
            return modelMapper.map(usuarioNuevo, UsuarioData.class);
        }
    }

    // Usuario con el que se entra al iniciar sesión con GitHub o Google:
    //  1. Con GitHub, el usuario que tiene ese usuario de GitHub (githubLogin).
    //  2. Si no, el usuario con ese email, que queda vinculado a su cuenta de GitHub.
    //     Así quien ya tenía cuenta con contraseña la conserva.
    //  3. Si no hay ninguno, se crea uno nuevo sin contraseña y sin ser administrador.
    // Con Google solo se usa el email (el proveedor tiene que haberlo verificado).
    // No comprueba si el usuario está bloqueado: lo hace quien inicia la sesión.
    @Transactional
    public UsuarioData loginExterno(ProveedorLogin proveedor, String githubLogin, String email, String nombre) {
        if (email == null || email.trim().isEmpty())
            throw new UsuarioServiceException("usuario.error.sinEmailVerificado", args());
        email = email.trim();
        if (proveedor == ProveedorLogin.GITHUB && (githubLogin == null || githubLogin.trim().isEmpty()))
            throw new UsuarioServiceException("usuario.error.faltaGitHub", args());

        Usuario usuario = null;
        if (proveedor == ProveedorLogin.GITHUB)
            usuario = usuarioRepository.findByGithubLoginIgnoreCase(githubLogin).orElse(null);

        if (usuario == null) {
            usuario = usuarioRepository.findByEmail(email).orElse(null);
            if (usuario != null && proveedor == ProveedorLogin.GITHUB) {
                if (usuario.getGithubLogin() != null)
                    throw new UsuarioServiceException("usuario.error.yaVinculadoGitHub",
                            args(email, usuario.getGithubLogin()));
                usuario.setGithubLogin(githubLogin);
                usuario = usuarioRepository.save(usuario);
            }
        }

        if (usuario == null) {
            usuario = new Usuario(email);
            usuario.setNombre(nombre == null || nombre.trim().isEmpty() ? githubLogin : nombre.trim());
            if (proveedor == ProveedorLogin.GITHUB)
                usuario.setGithubLogin(githubLogin);
            usuario = usuarioRepository.save(usuario);
        }
        return modelMapper.map(usuario, UsuarioData.class);
    }

    @Transactional(readOnly = true)
    public UsuarioData findByEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        if (usuario == null) return null;
        else {
            return modelMapper.map(usuario, UsuarioData.class);
        }
    }

    @Transactional(readOnly = true)
    public UsuarioData findById(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null) return null;
        else {
            return modelMapper.map(usuario, UsuarioData.class);
        }
    }

    // Devuelve todos los usuarios registrados ordenados por id
    @Transactional(readOnly = true)
    public List<UsuarioData> findAllUsuarios() {
        return StreamSupport.stream(usuarioRepository.findAll().spliterator(), false)
                .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .collect(Collectors.toList());
    }

    // Los usuarios cuyo nombre o email contiene el texto, sin distinguir mayúsculas ni tildes,
    // por orden de alta. Sin texto (null o en blanco), todos
    @Transactional(readOnly = true)
    public List<UsuarioData> buscarUsuarios(String texto) {
        if (texto == null || texto.isBlank()) {
            return findAllUsuarios();
        }
        String buscado = Textos.normaliza(texto.trim());
        return findAllUsuarios().stream()
                .filter(u -> Textos.normaliza(u.getNombre()).contains(buscado)
                        || Textos.normaliza(u.getEmail()).contains(buscado))
                .collect(Collectors.toList());
    }

    // Indica si ya hay un usuario administrador registrado
    @Transactional(readOnly = true)
    public boolean existeAdministrador() {
        return usuarioRepository.existsByAdminTrue();
    }

    // Bloquea o habilita el acceso de un usuario.
    // El usuario debe existir y no se puede bloquear al administrador
    @Transactional
    public UsuarioData setBloqueoUsuario(Long usuarioId, boolean bloqueado) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null)
            throw new UsuarioServiceException("usuario.error.noExiste", args(usuarioId));
        if (usuario.isAdmin() && bloqueado)
            throw new UsuarioServiceException("usuario.error.bloquearAdministrador", args());
        usuario.setBloqueado(bloqueado);
        usuario = usuarioRepository.save(usuario);
        return modelMapper.map(usuario, UsuarioData.class);
    }

    // Modifica los datos del perfil de un usuario: email, nombre y fecha de nacimiento.
    // El usuario debe existir, el email no puede ser vacío
    // y no puede pertenecer ya a otro usuario.
    // No se modifican la contraseña ni los atributos admin y bloqueado.
    @Transactional
    public UsuarioData modificaUsuario(Long usuarioId, UsuarioData usuarioModificado) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null)
            throw new UsuarioServiceException("usuario.error.noExiste", args(usuarioId));

        String email = usuarioModificado.getEmail();
        if (email == null || email.trim().isEmpty())
            throw new UsuarioServiceException("usuario.error.emailVacio", args());

        email = email.trim();
        Optional<Usuario> usuarioConEseEmail = usuarioRepository.findByEmail(email);
        if (usuarioConEseEmail.isPresent() && !usuarioConEseEmail.get().getId().equals(usuarioId))
            throw new UsuarioServiceException("usuario.error.emailRegistrado", args(email));

        usuario.setEmail(email);
        usuario.setNombre(usuarioModificado.getNombre());
        usuario.setFechaNacimiento(usuarioModificado.getFechaNacimiento());
        usuario = usuarioRepository.save(usuario);
        return modelMapper.map(usuario, UsuarioData.class);
    }

    // Cambia la contraseña de un usuario.
    // El usuario debe existir, la contraseña actual indicada debe ser la correcta
    // (si no tiene, porque entró con GitHub o Google, crea una sin pedir la actual),
    // la nueva no puede estar vacía (se guarda tal cual, sin recortar)
    // y no puede ser igual a la actual.
    // No se modifica ningún otro dato del usuario.
    @Transactional
    public UsuarioData cambiaPassword(Long usuarioId, String passwordActual, String passwordNueva) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null)
            throw new UsuarioServiceException("usuario.error.noExiste", args(usuarioId));
        if (usuario.getPassword() != null && !usuario.getPassword().equals(passwordActual))
            throw new UsuarioServiceException("usuario.error.passwordActual", args());
        if (passwordNueva == null || passwordNueva.trim().isEmpty())
            throw new UsuarioServiceException("usuario.error.passwordVacia", args());
        if (passwordNueva.equals(usuario.getPassword()))
            throw new UsuarioServiceException("usuario.error.passwordIgual", args());
        usuario.setPassword(passwordNueva);
        usuario = usuarioRepository.save(usuario);
        return modelMapper.map(usuario, UsuarioData.class);
    }
}
