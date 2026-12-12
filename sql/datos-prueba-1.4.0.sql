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

-- Roles de los equipos (dos en cada uno) y su reparto entre los miembros
INSERT INTO public.roles_equipo (id, nombre, equipo_id) VALUES
    (1, 'Frontend',       1),
    (2, 'Backend',        1),
    (3, 'Diseño',         2),
    (4, 'Desarrollo',     2),
    (5, 'Redes sociales', 3),
    (6, 'Contenidos',     3);

-- Frontend: Ana; Backend: Luis y user; Diseño: Marta; Desarrollo: user y Ana;
-- Redes sociales: Marta; Contenidos: Luis
INSERT INTO public.rol_usuario (fk_rol, fk_usuario) VALUES
    (1, 3),
    (2, 4), (2, 1),
    (3, 5),
    (4, 1), (4, 3),
    (5, 5),
    (6, 4);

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
-- Fechas de inicio y de fin relativas al día de la carga, para que los datos no se queden
-- viejos: las hechas ya acabaron, las que están en progreso empezaron y aún no han
-- acabado, y las pendientes empiezan más adelante
-- Hitos: en Proyecto Web, el Prototipo (cerrado) y la Primera versión; en App Móvil, la Beta,
-- con la fecha límite ya pasada y tareas sin hacer, para verla con retraso
INSERT INTO public.hitos (id, nombre, descripcion, fecha_limite, cerrado, equipo_id) VALUES
    (1, 'Prototipo',        'Modelo de datos y primeras pantallas', CURRENT_DATE - 14, true,  1),
    (2, 'Primera versión',  'Lo mínimo para publicar la web',       CURRENT_DATE + 14, false, 1),
    (3, 'Beta',             NULL,                                   CURRENT_DATE - 1,  false, 2);

INSERT INTO public.tareas (id, titulo, usuario_id, equipo_id, estado, destacada, descripcion, fecha_inicio, fecha_fin) VALUES
    -- Personales de user
    (1,  'Lavar coche',                             1,    NULL, 'TODO',    false, NULL, CURRENT_DATE + 2, CURRENT_DATE + 3),
    (2,  'Renovar DNI',                             1,    NULL, 'TODO',    true,  'Pedir cita previa en la web de la policía', CURRENT_DATE + 5, CURRENT_DATE + 20),
    (3,  'Pedir cita con el dentista',              1,    NULL, 'IN_PROGRESS',    false, NULL, CURRENT_DATE - 3, CURRENT_DATE + 4),
    (4,  'Pagar la matrícula',                      1,    NULL, 'DONE',    false, NULL, CURRENT_DATE - 20, CURRENT_DATE - 15),
    (5,  'Comprar regalo de cumpleaños',            1,    NULL, 'TODO',    true,  'Para el sábado', CURRENT_DATE + 1, CURRENT_DATE + 5),
    (6,  'Ir al gimnasio',                          1,    NULL, 'DONE', false, NULL, CURRENT_DATE - 7, CURRENT_DATE - 1),
    -- Personales de otros usuarios
    (7,  'Preparar el examen de MADS',              3,    NULL, 'IN_PROGRESS', true,  NULL, CURRENT_DATE - 10, CURRENT_DATE + 6),
    (8,  'Devolver libros a la biblioteca',         3,    NULL, 'TODO', false, NULL, CURRENT_DATE + 1, CURRENT_DATE + 7),
    (9,  'Arreglar la bicicleta',                   4,    NULL, 'TODO', false, NULL, CURRENT_DATE + 3, CURRENT_DATE + 10),
    -- Equipo Proyecto Web
    (10, 'Diseñar el modelo de datos',              1,    1,    'DONE',    false, NULL, CURRENT_DATE - 21, CURRENT_DATE - 14),
    (11, 'Maquetar la página de inicio',            3,    1,    'IN_PROGRESS',    true,  E'Seguir el prototipo de Figma\n\n- [x] Cabecera\n- [ ] Portada\n- [ ] Pie', CURRENT_DATE - 7, CURRENT_DATE + 5),
    (12, 'Crear la API de usuarios',                4,    1,    'IN_PROGRESS',    false, NULL, CURRENT_DATE - 5, CURRENT_DATE + 9),
    (13, 'Añadir validación a los formularios',     1,    1,    'TODO',    false, NULL, CURRENT_DATE + 6, CURRENT_DATE + 13),
    (14, 'Configurar la integración continua',      NULL, 1,    'TODO',    false, NULL, CURRENT_DATE + 3, CURRENT_DATE + 8),
    (15, 'Revisar la accesibilidad',                NULL, 1,    'TODO',    false, NULL, CURRENT_DATE + 10, CURRENT_DATE + 20),
    -- Equipo App Móvil
    (16, 'Corregir el cierre al girar la pantalla', 5,    2,    'IN_PROGRESS',    true,  NULL, CURRENT_DATE - 2, CURRENT_DATE + 3),
    (17, 'Las notificaciones llegan duplicadas',    3,    2,    'TODO',    false, NULL, CURRENT_DATE + 2, CURRENT_DATE + 6),
    (18, 'Publicar la beta en la tienda',           1,    2,    'DONE', false, NULL, CURRENT_DATE - 12, CURRENT_DATE - 8),
    (19, 'El botón de volver no responde',          NULL, 2,    'TODO',    false, NULL, CURRENT_DATE + 4, CURRENT_DATE + 7),
    -- Equipo Marketing
    (20, 'Preparar la campaña de lanzamiento',      4,    3,    'IN_PROGRESS', false, NULL, CURRENT_DATE - 14, CURRENT_DATE + 14),
    (21, 'Escribir la nota de prensa',              5,    3,    'TODO', false, NULL, CURRENT_DATE + 7, CURRENT_DATE + 10),
    (22, 'Diseñar los carteles',                    NULL, 3,    'TODO', false, NULL, CURRENT_DATE + 5, CURRENT_DATE + 12),
    -- Personales del administrador (no es miembro de ningún equipo)
    (23, 'Revisar los usuarios bloqueados',         2,    NULL, 'TODO', true,  NULL, CURRENT_DATE + 1, CURRENT_DATE + 2),
    (24, 'Preparar la copia de seguridad',          2,    NULL, 'IN_PROGRESS', false, 'Antes del viernes', CURRENT_DATE - 1, CURRENT_DATE + 3),
    (25, 'Actualizar la página Acerca de',          2,    NULL, 'DONE', false, NULL, CURRENT_DATE - 6, CURRENT_DATE - 4),
    -- Más tareas personales de user
    (26, 'Llamar al fontanero',                     1,    NULL, 'TODO',    false, NULL, CURRENT_DATE + 1, CURRENT_DATE + 1),
    (27, 'Hacer la declaración de la renta',        1,    NULL, 'IN_PROGRESS',    true,  E'Plazo hasta el 30 de junio\n\n- [x] Descargar el borrador\n- [ ] Revisar las deducciones\n- [ ] Presentarla', CURRENT_DATE - 15, CURRENT_DATE + 30),
    -- Más tareas personales del administrador
    (28, 'Revisar el registro de nuevos usuarios',  2,    NULL, 'TODO', false, NULL, CURRENT_DATE + 2, CURRENT_DATE + 4),
    (29, 'Eliminar los equipos sin miembros',       2,    NULL, 'DONE', false, NULL, CURRENT_DATE - 9, CURRENT_DATE - 9),
    -- Más tareas personales de Ana
    (30, 'Entregar la práctica de MADS',            3,    NULL, 'IN_PROGRESS',    false, 'Falta la memoria', CURRENT_DATE - 12, CURRENT_DATE + 4),
    (31, 'Comprar los billetes de tren',            3,    NULL, 'TODO', true,  NULL, CURRENT_DATE + 3, CURRENT_DATE + 6),
    (32, 'Renovar el carné de la biblioteca',       3,    NULL, 'DONE',    false, NULL, CURRENT_DATE - 4, CURRENT_DATE - 3),
    -- Más tareas personales de Luis
    (33, 'Preparar la presentación del TFG',        4,    NULL, 'IN_PROGRESS', true,  NULL, CURRENT_DATE - 20, CURRENT_DATE + 25),
    (34, 'Apuntarse a pádel',                       4,    NULL, 'TODO',    false, NULL, CURRENT_DATE + 7, CURRENT_DATE + 14),
    (35, 'Pagar el alquiler',                       4,    NULL, 'DONE', false, NULL, CURRENT_DATE - 6, CURRENT_DATE - 6),
    -- Tareas personales de Marta
    (36, 'Organizar la cena del equipo',            5,    NULL, 'TODO', true,  NULL, CURRENT_DATE + 10, CURRENT_DATE + 18),
    (37, 'Pedir las vacaciones',                    5,    NULL, 'IN_PROGRESS', false, 'Del 1 al 15 de agosto', CURRENT_DATE - 2, CURRENT_DATE + 5),
    (38, 'Revisar el contrato de la luz',           5,    NULL, 'TODO',    false, NULL, CURRENT_DATE + 4, CURRENT_DATE + 11),
    (39, 'Enviar el currículum',                    5,    NULL, 'DONE', false, NULL, CURRENT_DATE - 3, CURRENT_DATE - 2),
    -- Tarea personal de Pepe (bloqueado): la ve si el administrador lo desbloquea
    (40, 'Recuperar la contraseña',                 6,    NULL, 'TODO', false, NULL, CURRENT_DATE + 1, CURRENT_DATE + 3),
    -- Más tareas de equipo
    (41, 'Escribir los tests de la API',            4,    1,    'TODO',    false, NULL, CURRENT_DATE + 9, CURRENT_DATE + 16),
    (42, 'Añadir el modo oscuro',                   5,    2,    'IN_PROGRESS', false, NULL, CURRENT_DATE - 4, CURRENT_DATE + 10),
    (43, 'Publicar el anuncio en redes sociales',   4,    3,    'DONE', false, NULL, CURRENT_DATE - 10, CURRENT_DATE - 7),
    -- Tareas con subtareas (casillas en la descripción): a medias, sin empezar y todas hechas
    (44, 'Preparar la mudanza',                     1,    NULL, 'IN_PROGRESS', false, E'Al piso nuevo a final de mes\n\n- [x] Pedir presupuesto a dos empresas\n- [x] Comprar cajas\n- [ ] Dar de baja la luz y el agua\n- [ ] Empaquetar la cocina\n- [ ] Cambiar la dirección en el banco', CURRENT_DATE - 6, CURRENT_DATE + 9),
    (45, 'Organizar el viaje a Lisboa',             1,    NULL, 'TODO',    true,  E'- [ ] Reservar el vuelo\n- [ ] Buscar alojamiento\n- [ ] Mirar qué visitar', CURRENT_DATE + 8, CURRENT_DATE + 12),
    (46, 'Hacer la compra de la semana',            1,    NULL, 'DONE',    false, E'- [x] Fruta\n- [x] Leche\n- [x] Pan\n- [x] Detergente', CURRENT_DATE - 3, CURRENT_DATE - 2),
    (47, 'Estudiar para el examen de inglés',       3,    NULL, 'IN_PROGRESS', false, E'Examen oral y escrito\n\n- [x] Repasar el vocabulario\n- [ ] Hacer dos exámenes de práctica\n- [ ] Preparar la presentación oral', CURRENT_DATE - 4, CURRENT_DATE + 6),
    (48, 'Preparar la versión 1.1',                 5,    2,    'TODO',    false, E'- [ ] Actualizar las dependencias\n- [ ] Probar en Android\n- [ ] Probar en iOS\n- [ ] Escribir las notas de la versión', CURRENT_DATE + 2, CURRENT_DATE + 9),
    (49, 'Preparar la demo para el cliente',        4,    1,    'TODO',    false, E'Reunión con el cliente al acabar la primera versión\n\n- [ ] Preparar los datos de ejemplo\n- [ ] Ensayar la demo\n- [ ] Grabar un vídeo por si falla la conexión', CURRENT_DATE + 11, CURRENT_DATE + 13),
    (50, 'Planificar las publicaciones de diciembre', 4,  3,    'IN_PROGRESS', false, E'- [x] Calendario de publicaciones\n- [x] Textos de la primera semana\n- [ ] Imágenes\n- [ ] Programar en las redes', CURRENT_DATE - 3, CURRENT_DATE + 6);

-- Categorías de las tareas. Algunas tienen dos: Renovar DNI (Trámites y Personal) y
-- Añadir validación a los formularios (Frontend y Backend)
INSERT INTO public.tarea_categoria (fk_tarea, fk_categoria) VALUES
    (1, 1),
    (2, 1),
    (2, 2),
    (3, 3),
    (4, 2),
    (5, 1),
    (10, 4),
    (11, 5),
    (12, 4),
    (13, 4),
    (13, 5),
    (14, 4),
    (15, 5),
    (16, 6),
    (17, 6),
    (19, 6),
    (26, 1),
    (27, 2),
    (30, 7),
    (32, 7),
    (34, 8),
    (38, 9),
    (41, 4),
    (44, 1),
    (47, 7),
    (49, 5);

-- Cada tarea la creó su usuario (las de equipo sin asignar quedan sin creador)
UPDATE public.tareas SET creada_por_id = usuario_id;

-- Responsables de las tareas de equipo: el usuario con el que se han cargado (las que no
-- tienen quedan sin asignar), y Ana también en Crear la API de usuarios, que es compartida.
-- Después, usuario_id queda solo en las tareas personales.
INSERT INTO public.tarea_responsable (fk_tarea, fk_usuario)
    SELECT id, usuario_id FROM public.tareas WHERE equipo_id IS NOT NULL AND usuario_id IS NOT NULL;
INSERT INTO public.tarea_responsable (fk_tarea, fk_usuario) VALUES (12, 3);

-- Hito de algunas tareas de equipo
UPDATE public.tareas SET hito_id = 1 WHERE id = 10;
UPDATE public.tareas SET hito_id = 2 WHERE id IN (11, 12, 13, 41, 49);
UPDATE public.tareas SET hito_id = 3 WHERE id IN (16, 17, 18);

-- Prioridades: tareas de las tres y sin prioridad (las demás), para ver las etiquetas de colores
UPDATE public.tareas SET prioridad = 'ALTA'  WHERE id IN (2, 3, 7, 12, 16, 20, 23, 27, 30, 33, 44, 48);
UPDATE public.tareas SET prioridad = 'MEDIA' WHERE id IN (5, 8, 11, 13, 14, 17, 21, 24, 26, 31, 37, 41, 45, 47, 49);
UPDATE public.tareas SET prioridad = 'BAJA'  WHERE id IN (1, 6, 9, 15, 22, 28, 34, 38, 50);

-- Proyecto Web tiene un límite de 2 tareas en progreso (y ya tiene 2)
UPDATE public.equipos SET limite_en_progreso = 2 WHERE id = 1;

-- Orden de las tareas de equipo en el tablero: por id dentro de cada equipo
UPDATE public.tareas t SET posicion = n.fila
    FROM (SELECT id, row_number() OVER (PARTITION BY equipo_id ORDER BY id) AS fila
          FROM public.tareas WHERE equipo_id IS NOT NULL) n
    WHERE t.id = n.id;
UPDATE public.tareas SET usuario_id = NULL WHERE equipo_id IS NOT NULL;

-- Las hechas se completaron al cargarlas, como en InitDbService
UPDATE public.tareas SET completada_en = actualizada_en WHERE estado = 'DONE';

-- Las secuencias siguen después del último id, para que la app pueda crear más filas
SELECT setval('public.usuarios_id_seq',   (SELECT max(id) FROM public.usuarios));
SELECT setval('public.equipos_id_seq',    (SELECT max(id) FROM public.equipos));
SELECT setval('public.categorias_id_seq', (SELECT max(id) FROM public.categorias));
SELECT setval('public.tareas_id_seq',     (SELECT max(id) FROM public.tareas));
SELECT setval('public.roles_equipo_id_seq', (SELECT max(id) FROM public.roles_equipo));
SELECT setval('public.hitos_id_seq',      (SELECT max(id) FROM public.hitos));
