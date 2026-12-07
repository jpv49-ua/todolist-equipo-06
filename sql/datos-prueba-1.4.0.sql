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

-- Líder de cada equipo: user lidera Proyecto Web, en App Móvil es un miembro más
UPDATE public.equipos SET administrador_id = 1 WHERE id = 1;
UPDATE public.equipos SET administrador_id = 5 WHERE id = 2;
UPDATE public.equipos SET administrador_id = 4 WHERE id = 3;

-- Roles de los equipos y su reparto entre los miembros
INSERT INTO public.roles_equipo (id, nombre, equipo_id) VALUES
                                                            (1, 'Frontend', 1),
                                                            (2, 'Backend',  1),
                                                            (3, 'Diseño',   2);

INSERT INTO public.rol_usuario (fk_rol, fk_usuario) VALUES
                                                        (1, 3),
                                                        (2, 4), (2, 1),
                                                        (3, 5);

-- Categorías: personales de user, Ana, Luis y Marta, y de los equipos Proyecto Web y App Móvil
INSERT INTO public.categorias (id, nombre, color, usuario_id, equipo_id) VALUES
    (1, 'Personal', 'AZUL',     1,    NULL),
    (2, 'Trámites', 'NARANJA',  1,    NULL),
    (3, 'Salud',    'VERDE',    1,    NULL),
    (4, 'Backend',  'MORADO',   NULL, 1),
    (5, 'Frontend', 'TURQUESA', NULL, 1),
    (6, 'Bugs',     'ROJO',     NULL, 2),
    (7, 'Universidad', 'MORADO',  3,    NULL),
    (8, 'Deporte',     'VERDE',   4,    NULL),
    (9, 'Casa',        'NARANJA', 5,    NULL);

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
    (25, 'Actualizar la página Acerca de',          2,    NULL, 'DONE',        NULL, false, NULL),
    -- Más tareas personales de user
    (26, 'Llamar al fontanero',                     1,    NULL, 'TODO',        1,    false, NULL),
    (27, 'Hacer la declaración de la renta',        1,    NULL, 'IN_PROGRESS', 2,    true,  'Plazo hasta el 30 de junio'),
    -- Más tareas personales del administrador
    (28, 'Revisar el registro de nuevos usuarios',  2,    NULL, 'TODO',        NULL, false, NULL),
    (29, 'Eliminar los equipos sin miembros',       2,    NULL, 'DONE',        NULL, false, NULL),
    -- Más tareas personales de Ana
    (30, 'Entregar la práctica de MADS',            3,    NULL, 'IN_PROGRESS', 7,    false, 'Falta la memoria'),
    (31, 'Comprar los billetes de tren',            3,    NULL, 'TODO',        NULL, true,  NULL),
    (32, 'Renovar el carné de la biblioteca',       3,    NULL, 'DONE',        7,    false, NULL),
    -- Más tareas personales de Luis
    (33, 'Preparar la presentación del TFG',        4,    NULL, 'IN_PROGRESS', NULL, true,  NULL),
    (34, 'Apuntarse a pádel',                       4,    NULL, 'TODO',        8,    false, NULL),
    (35, 'Pagar el alquiler',                       4,    NULL, 'DONE',        NULL, false, NULL),
    -- Tareas personales de Marta
    (36, 'Organizar la cena del equipo',            5,    NULL, 'TODO',        NULL, true,  NULL),
    (37, 'Pedir las vacaciones',                    5,    NULL, 'IN_PROGRESS', NULL, false, 'Del 1 al 15 de agosto'),
    (38, 'Revisar el contrato de la luz',           5,    NULL, 'TODO',        9,    false, NULL),
    (39, 'Enviar el currículum',                    5,    NULL, 'DONE',        NULL, false, NULL),
    -- Tarea personal de Pepe (bloqueado): la ve si el administrador lo desbloquea
    (40, 'Recuperar la contraseña',                 6,    NULL, 'TODO',        NULL, false, NULL),
    -- Más tareas de equipo
    (41, 'Escribir los tests de la API',            4,    1,    'TODO',        4,    false, NULL),
    (42, 'Añadir el modo oscuro',                   5,    2,    'IN_PROGRESS', NULL, false, NULL),
    (43, 'Publicar el anuncio en redes sociales',   4,    3,    'DONE',        NULL, false, NULL);

-- Las secuencias siguen después del último id, para que la app pueda crear más filas
SELECT setval('public.usuarios_id_seq',   (SELECT max(id) FROM public.usuarios));
SELECT setval('public.equipos_id_seq',    (SELECT max(id) FROM public.equipos));
SELECT setval('public.categorias_id_seq', (SELECT max(id) FROM public.categorias));
SELECT setval('public.tareas_id_seq',     (SELECT max(id) FROM public.tareas));
SELECT setval('public.roles_equipo_id_seq', (SELECT max(id) FROM public.roles_equipo));
