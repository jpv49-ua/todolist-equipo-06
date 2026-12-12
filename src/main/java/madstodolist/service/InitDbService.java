package madstodolist.service;

import madstodolist.model.Hito;
import madstodolist.model.*;
import madstodolist.repository.HitoRepository;
import madstodolist.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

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
    private HitoRepository hitoRepository;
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
        // Con un límite de 2 tareas en progreso (y ya tiene 2)
        web.setLimiteEnProgreso(2);
        web = equipoRepository.save(web);
        // user lidera Proyecto Web; en App Móvil es un miembro más (para probar los dos casos de permisos)
        Equipo movil = crearEquipo("App Móvil", marta, user, ana);
        Equipo marketing = crearEquipo("Marketing", luis, marta);

        // Roles de los equipos y su reparto entre los miembros
        crearRol(web, "Frontend", ana);
        crearRol(web, "Backend", luis, user);
        crearRol(movil, "Diseño", marta);
        crearRol(movil, "Desarrollo", user, ana);
        crearRol(marketing, "Redes sociales", marta);
        crearRol(marketing, "Contenidos", luis);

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

        // Hitos: el Prototipo (cerrado) y la Primera versión de Proyecto Web, y la Beta de
        // App Móvil, con la fecha límite ya pasada para verla con retraso
        Hito prototipo = crearHito(web, "Prototipo", "Modelo de datos y primeras pantallas", -14, true);
        Hito primeraVersion = crearHito(web, "Primera versión", "Lo mínimo para publicar la web", 14, false);
        Hito beta = crearHito(movil, "Beta", null, -1, false);

        // Tareas personales de user
        crearTarea(user, null, "Lavar coche", TODO, personal, false, null, 2, 3);
        Tarea dni = crearTarea(user, null, "Renovar DNI", TODO, tramites, true, "Pedir cita previa en la web de la policía", 5, 20);
        crearTarea(user, null, "Pedir cita con el dentista", IN_PROGRESS, salud, false, null, -3, 4);
        crearTarea(user, null, "Pagar la matrícula", DONE, tramites, false, null, -20, -15);
        crearTarea(user, null, "Comprar regalo de cumpleaños", TODO, personal, true, "Para el sábado", 1, 5);
        crearTarea(user, null, "Ir al gimnasio", DONE, null, false, null, -7, -1);
        // Tareas personales de otros usuarios
        crearTarea(ana, null, "Preparar el examen de MADS", IN_PROGRESS, null, true, null, -10, 6);
        crearTarea(ana, null, "Devolver libros a la biblioteca", TODO, null, false, null, 1, 7);
        crearTarea(luis, null, "Arreglar la bicicleta", TODO, null, false, null, 3, 10);

        // Tareas del equipo Proyecto Web
        enHito(prototipo, crearTarea(user, web, "Diseñar el modelo de datos", DONE, backend, false, null, -21, -14));
        enHito(primeraVersion, crearTarea(ana, web, "Maquetar la página de inicio", IN_PROGRESS, frontend, true, "Seguir el prototipo de Figma\n\n- [x] Cabecera\n- [ ] Portada\n- [ ] Pie", -7, 5));
        // Compartida: Luis y Ana
        Tarea api = enHito(primeraVersion, crearTarea(luis, web, "Crear la API de usuarios", IN_PROGRESS, backend, false, null, -5, 9));
        api.getResponsables().add(ana);
        tareaRepository.save(api);
        Tarea validacion = enHito(primeraVersion, crearTarea(user, web, "Añadir validación a los formularios", TODO, frontend, false, null, 6, 13));
        crearTarea(null, web, "Configurar la integración continua", TODO, backend, false, null, 3, 8);
        crearTarea(null, web, "Revisar la accesibilidad", TODO, frontend, false, null, 10, 20);

        // Tareas del equipo App Móvil
        enHito(beta, crearTarea(marta, movil, "Corregir el cierre al girar la pantalla", IN_PROGRESS, bugs, true, null, -2, 3));
        enHito(beta, crearTarea(ana, movil, "Las notificaciones llegan duplicadas", TODO, bugs, false, null, 2, 6));
        enHito(beta, crearTarea(user, movil, "Publicar la beta en la tienda", DONE, null, false, null, -12, -8));
        crearTarea(null, movil, "El botón de volver no responde", TODO, bugs, false, null, 4, 7);

        // Tareas del equipo Marketing (user no es miembro)
        crearTarea(luis, marketing, "Preparar la campaña de lanzamiento", IN_PROGRESS, null, false, null, -14, 14);
        crearTarea(marta, marketing, "Escribir la nota de prensa", TODO, null, false, null, 7, 10);
        crearTarea(null, marketing, "Diseñar los carteles", TODO, null, false, null, 5, 12);

        // Tareas personales del administrador (no es miembro de ningún equipo)
        crearTarea(admin, null, "Revisar los usuarios bloqueados", TODO, null, true, null, 1, 2);
        crearTarea(admin, null, "Preparar la copia de seguridad", IN_PROGRESS, null, false, "Antes del viernes", -1, 3);
        crearTarea(admin, null, "Actualizar la página Acerca de", DONE, null, false, null, -6, -4);

        // Más tareas personales de user
        crearTarea(user, null, "Llamar al fontanero", TODO, personal, false, null, 1, 1);
        crearTarea(user, null, "Hacer la declaración de la renta", IN_PROGRESS, tramites, true, "Plazo hasta el 30 de junio\n\n- [x] Descargar el borrador\n- [ ] Revisar las deducciones\n- [ ] Presentarla", -15, 30);
        // Más tareas personales del administrador
        crearTarea(admin, null, "Revisar el registro de nuevos usuarios", TODO, null, false, null, 2, 4);
        crearTarea(admin, null, "Eliminar los equipos sin miembros", DONE, null, false, null, -9, -9);
        // Más tareas personales de Ana
        crearTarea(ana, null, "Entregar la práctica de MADS", IN_PROGRESS, universidad, false, "Falta la memoria", -12, 4);
        crearTarea(ana, null, "Comprar los billetes de tren", TODO, null, true, null, 3, 6);
        crearTarea(ana, null, "Renovar el carné de la biblioteca", DONE, universidad, false, null, -4, -3);
        // Más tareas personales de Luis
        crearTarea(luis, null, "Preparar la presentación del TFG", IN_PROGRESS, null, true, null, -20, 25);
        crearTarea(luis, null, "Apuntarse a pádel", TODO, deporte, false, null, 7, 14);
        crearTarea(luis, null, "Pagar el alquiler", DONE, null, false, null, -6, -6);
        // Tareas personales de Marta
        crearTarea(marta, null, "Organizar la cena del equipo", TODO, null, true, null, 10, 18);
        crearTarea(marta, null, "Pedir las vacaciones", IN_PROGRESS, null, false, "Del 1 al 15 de agosto", -2, 5);
        crearTarea(marta, null, "Revisar el contrato de la luz", TODO, casa, false, null, 4, 11);
        crearTarea(marta, null, "Enviar el currículum", DONE, null, false, null, -3, -2);
        // Tarea personal de Pepe (bloqueado): la ve si el administrador lo desbloquea
        crearTarea(bloqueado, null, "Recuperar la contraseña", TODO, null, false, null, 1, 3);
        // Más tareas de equipo
        enHito(primeraVersion, crearTarea(luis, web, "Escribir los tests de la API", TODO, backend, false, null, 9, 16));
        crearTarea(marta, movil, "Añadir el modo oscuro", IN_PROGRESS, null, false, null, -4, 10);
        crearTarea(luis, marketing, "Publicar el anuncio en redes sociales", DONE, null, false, null, -10, -7);
        // Tareas con subtareas (casillas en la descripción): a medias, sin empezar y todas hechas
        crearTarea(user, null, "Preparar la mudanza", IN_PROGRESS, personal, false,
                "Al piso nuevo a final de mes\n\n- [x] Pedir presupuesto a dos empresas\n- [x] Comprar cajas\n"
                        + "- [ ] Dar de baja la luz y el agua\n- [ ] Empaquetar la cocina\n- [ ] Cambiar la dirección en el banco",
                -6, 9);
        crearTarea(user, null, "Organizar el viaje a Lisboa", TODO, null, true,
                "- [ ] Reservar el vuelo\n- [ ] Buscar alojamiento\n- [ ] Mirar qué visitar", 8, 12);
        crearTarea(user, null, "Hacer la compra de la semana", DONE, null, false,
                "- [x] Fruta\n- [x] Leche\n- [x] Pan\n- [x] Detergente", -3, -2);
        crearTarea(ana, null, "Estudiar para el examen de inglés", IN_PROGRESS, universidad, false,
                "Examen oral y escrito\n\n- [x] Repasar el vocabulario\n- [ ] Hacer dos exámenes de práctica\n"
                        + "- [ ] Preparar la presentación oral", -4, 6);
        crearTarea(marta, movil, "Preparar la versión 1.1", TODO, null, false,
                "- [ ] Actualizar las dependencias\n- [ ] Probar en Android\n- [ ] Probar en iOS\n"
                        + "- [ ] Escribir las notas de la versión", 2, 9);
        enHito(primeraVersion, crearTarea(luis, web, "Preparar la demo para el cliente", TODO, frontend, false,
                "Reunión con el cliente al acabar la primera versión\n\n- [ ] Preparar los datos de ejemplo\n"
                        + "- [ ] Ensayar la demo\n- [ ] Grabar un vídeo por si falla la conexión", 11, 13));
        crearTarea(luis, marketing, "Planificar las publicaciones de diciembre", IN_PROGRESS, null, false,
                "- [x] Calendario de publicaciones\n- [x] Textos de la primera semana\n- [ ] Imágenes\n"
                        + "- [ ] Programar en las redes", -3, 6);

        // Algunas tareas tienen dos categorías
        dni.getCategorias().add(personal);
        tareaRepository.save(dni);
        validacion.getCategorias().add(backend);
        tareaRepository.save(validacion);

        // Prioridades: tareas de las tres y sin prioridad (las demás), para ver las etiquetas
        // de colores. Las mismas que en sql/datos-prueba-1.4.0.sql
        prioridad(PrioridadTareaEnum.ALTA,
                "Renovar DNI",
                "Pedir cita con el dentista",
                "Hacer la declaración de la renta",
                "Preparar el examen de MADS",
                "Crear la API de usuarios",
                "Corregir el cierre al girar la pantalla",
                "Preparar la campaña de lanzamiento",
                "Revisar los usuarios bloqueados",
                "Entregar la práctica de MADS",
                "Preparar la presentación del TFG",
                "Preparar la mudanza",
                "Preparar la versión 1.1");
        prioridad(PrioridadTareaEnum.MEDIA,
                "Comprar regalo de cumpleaños",
                "Llamar al fontanero",
                "Devolver libros a la biblioteca",
                "Maquetar la página de inicio",
                "Añadir validación a los formularios",
                "Configurar la integración continua",
                "Las notificaciones llegan duplicadas",
                "Escribir la nota de prensa",
                "Preparar la copia de seguridad",
                "Comprar los billetes de tren",
                "Pedir las vacaciones",
                "Escribir los tests de la API",
                "Organizar el viaje a Lisboa",
                "Estudiar para el examen de inglés",
                "Preparar la demo para el cliente");
        prioridad(PrioridadTareaEnum.BAJA,
                "Lavar coche",
                "Ir al gimnasio",
                "Arreglar la bicicleta",
                "Revisar la accesibilidad",
                "Diseñar los carteles",
                "Revisar el registro de nuevos usuarios",
                "Apuntarse a pádel",
                "Revisar el contrato de la luz",
                "Planificar las publicaciones de diciembre");
    }

    // Pone la prioridad a las tareas con esos títulos (en los datos de prueba no se repiten)
    private void prioridad(PrioridadTareaEnum prioridad, String... titulos) {
        java.util.Set<String> buscados = java.util.Set.of(titulos);
        int puestas = 0;
        for (Tarea tarea : tareaRepository.findAll()) {
            if (buscados.contains(tarea.getTitulo())) {
                tarea.setPrioridad(prioridad);
                tareaRepository.save(tarea);
                puestas++;
            }
        }
        if (puestas != titulos.length) {
            throw new IllegalStateException("Datos de prueba: no se encuentran todas las tareas de prioridad " + prioridad);
        }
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

    // Tarea personal (equipo null), de equipo con ese responsable (los dos)
    // o de equipo sin asignar (usuario null). Las fechas de inicio y de fin se dan en días
    // desde hoy (negativos, en el pasado), igual que en sql/datos-prueba-1.4.0.sql
    private Tarea crearTarea(Usuario usuario, Equipo equipo, String titulo, EstadoTareaEnum estado,
                            Categoria categoria, boolean destacada, String descripcion,
                            int diasInicio, int diasFin) {
        Tarea tarea = equipo == null ? new Tarea(usuario, titulo) : new Tarea(equipo, titulo);
        if (equipo != null) {
            // Al final del tablero de su equipo
            tarea.setPosicion(posiciones.merge(equipo.getId(), 1, Integer::sum));
        }
        if (equipo != null && usuario != null) {
            tarea.getResponsables().add(usuario);
        }
        // Cada tarea la creó su usuario (las de equipo sin asignar quedan sin creador)
        tarea.setCreadaPor(usuario);
        tarea.setEstado(estado);
        if (categoria != null) {
            tarea.getCategorias().add(categoria);
        }
        tarea.setDestacada(destacada);
        tarea.setDescripcion(descripcion);
        tarea.setFechaInicio(LocalDate.now().plusDays(diasInicio));
        tarea.setFechaFin(LocalDate.now().plusDays(diasFin));
        return tareaRepository.save(tarea);
    }
    // Última posición usada en el tablero de cada equipo
    private final Map<Long, Integer> posiciones = new HashMap<>();

    private Hito crearHito(Equipo equipo, String nombre, String descripcion, int diasLimite, boolean cerrado) {
        Hito hito = new Hito(equipo, nombre);
        hito.setDescripcion(descripcion);
        hito.setFechaLimite(LocalDate.now().plusDays(diasLimite));
        hito.setCerrado(cerrado);
        return hitoRepository.save(hito);
    }

    private Tarea enHito(Hito hito, Tarea tarea) {
        tarea.setHito(hito);
        return tareaRepository.save(tarea);
    }

    private RolEquipo crearRol(Equipo equipo, String nombre, Usuario... miembros) {
        RolEquipo rol = new RolEquipo(equipo, nombre);
        for (Usuario miembro : miembros) {
            rol.addUsuario(miembro);
        }
        return rolEquipoRepository.save(rol);
    }
}
