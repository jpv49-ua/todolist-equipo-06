--
-- Datos de prueba para el esquema 1.4.0 (PostgreSQL)
--
-- Son los mismos que crea InitDbService en el perfil dev (H2): si se
-- cambian aquí, hay que cambiarlos también allí.
--
-- Se cargan sobre una base de datos vacía con el esquema 1.4.0:
--   sql/cargar-bd.sh --reset --datos
-- o a mano, en una sola transacción:
--   docker exec -i postgres-develop psql -U mads mads -1 -v ON_ERROR_STOP=1 -f - < sql/datos-prueba-1.4.0.sql
--

-- Usuarios (contraseña 123, salvo admin@ua/admin)
INSERT INTO public.usuarios (id, admin, bloqueado, email, fecha_nacimiento, nombre, password) VALUES
    (1, false, false, 'user@ua',      '2001-03-15', 'Carlos Sánchez',  '123'),
    (2, true,  false, 'admin@ua',     NULL,         'Administrador',   'admin'),
    (3, false, false, 'ana@ua',       '2002-07-22', 'Ana García',      '123'),
    (4, false, false, 'luis@ua',      '2000-11-05', 'Luis Pérez',      '123'),
    (5, false, false, 'marta@ua',     NULL,         'Marta López',     '123'),
    (6, false, true,  'bloqueado@ua', NULL,         'Pepe Bloqueado',  '123');

-- Equipos
INSERT INTO public.equipos (id, nombre) VALUES
    (1, 'Proyecto Web'),
    (2, 'App Móvil'),
    (3, 'Marketing');

-- Miembros: Proyecto Web (user, ana, luis), App Móvil (user, marta, ana),
-- Marketing (luis, marta; user no es miembro)
INSERT INTO public.equipo_usuario (fk_equipo, fk_usuario) VALUES
    (1, 1), (1, 3), (1, 4),
    (2, 1), (2, 5), (2, 3),
    (3, 4), (3, 5);

-- Categorías: personales de user y de los equipos Proyecto Web y App Móvil
INSERT INTO public.categorias (id, nombre, color, usuario_id, equipo_id) VALUES
    (1, 'Personal', 'AZUL',     1,    NULL),
    (2, 'Trámites', 'NARANJA',  1,    NULL),
    (3, 'Salud',    'VERDE',    1,    NULL),
    (4, 'Backend',  'MORADO',   NULL, 1),
    (5, 'Frontend', 'TURQUESA', NULL, 1),
    (6, 'Bugs',     'ROJO',     NULL, 2);

-- Tareas. usuario_id NULL con equipo_id = tarea de equipo sin asignar
INSERT INTO public.tareas (id, titulo, usuario_id, equipo_id, estado, categoria_id, destacada, comentario) VALUES
    -- Personales de user
    (1,  'Lavar coche',                             1,    NULL, 'TODO',        1,    false, NULL),
    (2,  'Renovar DNI',                             1,    NULL, 'TODO',        2,    true,  'Pedir cita previa en la web de la policía'),
    (3,  'Pedir cita con el dentista',              1,    NULL, 'IN_PROGRESS', 3,    false, NULL),
    (4,  'Pagar la matrícula',                      1,    NULL, 'DONE',        2,    false, NULL),
    (5,  'Comprar regalo de cumpleaños',            1,    NULL, 'TODO',        1,    true,  'Para el sábado'),
    (6,  'Ir al gimnasio',                          1,    NULL, 'DONE',        NULL, false, NULL),
    -- Personales de otros usuarios
    (7,  'Preparar el examen de MADS',              3,    NULL, 'IN_PROGRESS', NULL, true,  NULL),
    (8,  'Devolver libros a la biblioteca',         3,    NULL, 'TODO',        NULL, false, NULL),
    (9,  'Arreglar la bicicleta',                   4,    NULL, 'TODO',        NULL, false, NULL),
    -- Equipo Proyecto Web
    (10, 'Diseñar el modelo de datos',              1,    1,    'DONE',        4,    false, NULL),
    (11, 'Maquetar la página de inicio',            3,    1,    'IN_PROGRESS', 5,    true,  'Seguir el prototipo de Figma'),
    (12, 'Crear la API de usuarios',                4,    1,    'IN_PROGRESS', 4,    false, NULL),
    (13, 'Añadir validación a los formularios',     1,    1,    'TODO',        5,    false, NULL),
    (14, 'Configurar la integración continua',      NULL, 1,    'TODO',        4,    false, NULL),
    (15, 'Revisar la accesibilidad',                NULL, 1,    'TODO',        5,    false, NULL),
    -- Equipo App Móvil
    (16, 'Corregir el cierre al girar la pantalla', 5,    2,    'IN_PROGRESS', 6,    true,  NULL),
    (17, 'Las notificaciones llegan duplicadas',    3,    2,    'TODO',        6,    false, NULL),
    (18, 'Publicar la beta en la tienda',           1,    2,    'DONE',        NULL, false, NULL),
    (19, 'El botón de volver no responde',          NULL, 2,    'TODO',        6,    false, NULL),
    -- Equipo Marketing
    (20, 'Preparar la campaña de lanzamiento',      4,    3,    'IN_PROGRESS', NULL, false, NULL),
    (21, 'Escribir la nota de prensa',              5,    3,    'TODO',        NULL, false, NULL),
    (22, 'Diseñar los carteles',                    NULL, 3,    'TODO',        NULL, false, NULL),
    -- Personales del administrador (no es miembro de ningún equipo)
    (23, 'Revisar los usuarios bloqueados',         2,    NULL, 'TODO',        NULL, true,  NULL),
    (24, 'Preparar la copia de seguridad',          2,    NULL, 'IN_PROGRESS', NULL, false, 'Antes del viernes'),
    (25, 'Actualizar la página Acerca de',          2,    NULL, 'DONE',        NULL, false, NULL);

-- Las secuencias siguen después del último id, para que la app pueda crear más filas
SELECT setval('public.usuarios_id_seq',   (SELECT max(id) FROM public.usuarios));
SELECT setval('public.equipos_id_seq',    (SELECT max(id) FROM public.equipos));
SELECT setval('public.categorias_id_seq', (SELECT max(id) FROM public.categorias));
SELECT setval('public.tareas_id_seq',     (SELECT max(id) FROM public.tareas));
