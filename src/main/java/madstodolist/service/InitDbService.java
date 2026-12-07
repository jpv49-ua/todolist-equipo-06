package madstodolist.service;

import madstodolist.model.*;
import madstodolist.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.sql.Date;

import static madstodolist.model.EstadoTareaEnum.DONE;
import static madstodolist.model.EstadoTareaEnum.IN_PROGRESS;
import static madstodolist.model.EstadoTareaEnum.TODO;

// Datos de prueba para ver la aplicación funcionando. Son los mismos
// que carga sql/datos-prueba-1.4.0.sql en PostgreSQL: si se cambian aquí,
// hay que cambiarlos también allí.
@Service
// Se ejecuta solo si el perfil activo es 'dev'
@Profile("dev")
public class InitDbService {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private RolEquipoRepository rolEquipoRepository;

    // Se ejecuta tras crear el contexto de la aplicación
    // para inicializar la base de datos
    @PostConstruct
    public void initDatabase() {
        // Usuarios
        Usuario user = crearUsuario("user@ua", "Carlos Sánchez", "123", "2001-03-15");
        Usuario admin = crearUsuario("admin@ua", "Administrador", "admin", null);
        admin.setAdmin(true);
        usuarioRepository.save(admin);
        Usuario ana = crearUsuario("ana@ua", "Ana García", "123", "2002-07-22");
        Usuario luis = crearUsuario("luis@ua", "Luis Pérez", "123", "2000-11-05");
        Usuario marta = crearUsuario("marta@ua", "Marta López", "123", null);
        Usuario bloqueado = crearUsuario("bloqueado@ua", "Pepe Bloqueado", "123", null);
        bloqueado.setBloqueado(true);
        usuarioRepository.save(bloqueado);

        // Equipos
        Equipo web = crearEquipo("Proyecto Web", user, ana, luis);
        Equipo movil = crearEquipo("App Móvil", user, marta, ana);
        Equipo marketing = crearEquipo("Marketing", luis, marta);

        // Categorías personales de user
        Categoria personal = crearCategoria(new Categoria(user, "Personal"), ColorCategoriaEnum.AZUL);
        Categoria tramites = crearCategoria(new Categoria(user, "Trámites"), ColorCategoriaEnum.NARANJA);
        Categoria salud = crearCategoria(new Categoria(user, "Salud"), ColorCategoriaEnum.VERDE);
        // Categorías de equipo
        Categoria backend = crearCategoria(new Categoria(web, "Backend"), ColorCategoriaEnum.MORADO);
        Categoria frontend = crearCategoria(new Categoria(web, "Frontend"), ColorCategoriaEnum.TURQUESA);
        Categoria bugs = crearCategoria(new Categoria(movil, "Bugs"), ColorCategoriaEnum.ROJO);
        // Categorías personales de Ana, Luis y Marta
        Categoria universidad = crearCategoria(new Categoria(ana, "Universidad"), ColorCategoriaEnum.MORADO);
        Categoria deporte = crearCategoria(new Categoria(luis, "Deporte"), ColorCategoriaEnum.VERDE);
        Categoria casa = crearCategoria(new Categoria(marta, "Casa"), ColorCategoriaEnum.NARANJA);

        // Tareas personales de user
        crearTarea(user, null, "Lavar coche", TODO, personal, false, null);
        crearTarea(user, null, "Renovar DNI", TODO, tramites, true, "Pedir cita previa en la web de la policía");
        crearTarea(user, null, "Pedir cita con el dentista", IN_PROGRESS, salud, false, null);
        crearTarea(user, null, "Pagar la matrícula", DONE, tramites, false, null);
        crearTarea(user, null, "Comprar regalo de cumpleaños", TODO, personal, true, "Para el sábado");
        crearTarea(user, null, "Ir al gimnasio", DONE, null, false, null);
        // Tareas personales de otros usuarios
        crearTarea(ana, null, "Preparar el examen de MADS", IN_PROGRESS, null, true, null);
        crearTarea(ana, null, "Devolver libros a la biblioteca", TODO, null, false, null);
        crearTarea(luis, null, "Arreglar la bicicleta", TODO, null, false, null);

        // Tareas del equipo Proyecto Web
        crearTarea(user, web, "Diseñar el modelo de datos", DONE, backend, false, null);
        crearTarea(ana, web, "Maquetar la página de inicio", IN_PROGRESS, frontend, true, "Seguir el prototipo de Figma");
        crearTarea(luis, web, "Crear la API de usuarios", IN_PROGRESS, backend, false, null);
        crearTarea(user, web, "Añadir validación a los formularios", TODO, frontend, false, null);
        crearTarea(null, web, "Configurar la integración continua", TODO, backend, false, null);
        crearTarea(null, web, "Revisar la accesibilidad", TODO, frontend, false, null);

        // Tareas del equipo App Móvil
        crearTarea(marta, movil, "Corregir el cierre al girar la pantalla", IN_PROGRESS, bugs, true, null);
        crearTarea(ana, movil, "Las notificaciones llegan duplicadas", TODO, bugs, false, null);
        crearTarea(user, movil, "Publicar la beta en la tienda", DONE, null, false, null);
        crearTarea(null, movil, "El botón de volver no responde", TODO, bugs, false, null);

        // Tareas del equipo Marketing (user no es miembro)
        crearTarea(luis, marketing, "Preparar la campaña de lanzamiento", IN_PROGRESS, null, false, null);
        crearTarea(marta, marketing, "Escribir la nota de prensa", TODO, null, false, null);
        crearTarea(null, marketing, "Diseñar los carteles", TODO, null, false, null);

        // Tareas personales del administrador (no es miembro de ningún equipo)
        crearTarea(admin, null, "Revisar los usuarios bloqueados", TODO, null, true, null);
        crearTarea(admin, null, "Preparar la copia de seguridad", IN_PROGRESS, null, false, "Antes del viernes");
        crearTarea(admin, null, "Actualizar la página Acerca de", DONE, null, false, null);

        // Más tareas personales de user
        crearTarea(user, null, "Llamar al fontanero", TODO, personal, false, null);
        crearTarea(user, null, "Hacer la declaración de la renta", IN_PROGRESS, tramites, true, "Plazo hasta el 30 de junio");
        // Más tareas personales del administrador
        crearTarea(admin, null, "Revisar el registro de nuevos usuarios", TODO, null, false, null);
        crearTarea(admin, null, "Eliminar los equipos sin miembros", DONE, null, false, null);
        // Más tareas personales de Ana
        crearTarea(ana, null, "Entregar la práctica de MADS", IN_PROGRESS, universidad, false, "Falta la memoria");
        crearTarea(ana, null, "Comprar los billetes de tren", TODO, null, true, null);
        crearTarea(ana, null, "Renovar el carné de la biblioteca", DONE, universidad, false, null);
        // Más tareas personales de Luis
        crearTarea(luis, null, "Preparar la presentación del TFG", IN_PROGRESS, null, true, null);
        crearTarea(luis, null, "Apuntarse a pádel", TODO, deporte, false, null);
        crearTarea(luis, null, "Pagar el alquiler", DONE, null, false, null);
        // Tareas personales de Marta
        crearTarea(marta, null, "Organizar la cena del equipo", TODO, null, true, null);
        crearTarea(marta, null, "Pedir las vacaciones", IN_PROGRESS, null, false, "Del 1 al 15 de agosto");
        crearTarea(marta, null, "Revisar el contrato de la luz", TODO, casa, false, null);
        crearTarea(marta, null, "Enviar el currículum", DONE, null, false, null);
        // Tarea personal de Pepe (bloqueado): la ve si el administrador lo desbloquea
        crearTarea(bloqueado, null, "Recuperar la contraseña", TODO, null, false, null);
        // Más tareas de equipo
        crearTarea(luis, web, "Escribir los tests de la API", TODO, backend, false, null);
        crearTarea(marta, movil, "Añadir el modo oscuro", IN_PROGRESS, null, false, null);
        crearTarea(luis, marketing, "Publicar el anuncio en redes sociales", DONE, null, false, null);
    }

    private Usuario crearUsuario(String email, String nombre, String password, String fechaNacimiento) {
        Usuario usuario = new Usuario(email);
        usuario.setNombre(nombre);
        usuario.setPassword(password);
        if (fechaNacimiento != null) {
            usuario.setFechaNacimiento(Date.valueOf(fechaNacimiento));
        }
        return usuarioRepository.save(usuario);
    }

    private Equipo crearEquipo(String nombre, Usuario lider, Usuario... otros) {
        Equipo equipo = new Equipo(nombre);
        equipo.setAdministrador(lider);
        equipo.addUsuario(lider);
        for (Usuario miembro : otros) {
            equipo.addUsuario(miembro);
        }
        return equipoRepository.save(equipo);
    }

    private Categoria crearCategoria(Categoria categoria, ColorCategoriaEnum color) {
        categoria.setColor(color);
        return categoriaRepository.save(categoria);
    }

    // Tarea personal (equipo null), de equipo asignada (los dos)
    // o de equipo sin asignar (usuario null)
    private void crearTarea(Usuario usuario, Equipo equipo, String titulo, EstadoTareaEnum estado,
                            Categoria categoria, boolean destacada, String comentario) {
        Tarea tarea = usuario != null ? new Tarea(usuario, titulo) : new Tarea(equipo, titulo);
        tarea.setEquipo(equipo);
        tarea.setEstado(estado);
        tarea.setCategoria(categoria);
        tarea.setDestacada(destacada);
        tarea.setComentario(comentario);
        tareaRepository.save(tarea);
    }
    private RolEquipo crearRol(Equipo equipo, String nombre, Usuario... miembros) {
        RolEquipo rol = new RolEquipo(equipo, nombre);
        for (Usuario miembro : miembros) {
            rol.addUsuario(miembro);
        }
        return rolEquipoRepository.save(rol);
    }
}
