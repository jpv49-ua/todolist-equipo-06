--
-- Migración del esquema de la versión 1.3.0 a la 1.4.0
--
-- Cambios:
--   1. Tabla de categorías. Cada categoría pertenece a un usuario o a un equipo
--      y tiene un color (por defecto, GRIS)
--   2. Categoría (opcional) de cada tarea
--   3. Tareas destacadas (estrella). Las tareas existentes quedan sin destacar
--   4. Usuario de GitHub (opcional) de cada usuario, para entrar con GitHub.
--      No puede haber dos usuarios con el mismo. Los usuarios existentes quedan sin él.
--      La contraseña ya admitía nulos desde la 1.2.0: los usuarios que se crean al
--      entrar con GitHub o Google no tienen contraseña.
--   5. Líder del equipo (opcional). Los equipos que ya existen reciben como
--      líder a su miembro más antiguo
--   6. Roles de equipo: el líder define roles y los reparte entre los miembros.
--      Un rol pertenece a un equipo y puede estar en varios miembros
--   9. Prioridad de cada tarea (BAJA, MEDIA o ALTA, guardada como texto).
--      Es opcional (NULL = sin prioridad, como una issue de GitHub sin ella).
--      Las tareas existentes quedan con MEDIA
--  10. Fechas (opcionales) de inicio y de fin de cada tarea, solo el día.
--      Las tareas existentes quedan sin fechas
--  11. El comentario de la tarea pasa a ser su descripción, en Markdown y sin límite
--      de longitud (como el cuerpo de una issue de GitHub). Se renombra la columna,
--      así que las tareas conservan el texto que tenían
--  12. Quién creó cada tarea (opcional), su usuario de GitHub si viene de una issue cuyo
--      autor no tiene cuenta en la app, y cuándo se creó y se cambió por última vez.
--      Las tareas existentes quedan sin creador y con la fecha de la migración
--  13. Una tarea puede tener varias categorías (como una issue de GitHub, varias labels):
--      la categoría de cada tarea (cambio 2) pasa a la tabla tarea_categoria y se quita
--      la columna tareas.categoria_id
--  14. Una tarea de equipo puede tener varios responsables (como una issue de GitHub, varios
--      assignees): el responsable de cada tarea de equipo pasa a la tabla tarea_responsable,
--      y tareas.usuario_id queda solo para el dueño de las tareas personales
--  15. Hitos del equipo (como los milestones de GitHub), con fecha límite opcional, y el
--      hito de cada tarea de equipo (como máximo uno)
--  16. Orden de las tareas de equipo en el tablero (posicion); las que ya había se numeran
--      por id dentro de su equipo
--  17. Límite opcional de tareas en progreso de cada equipo (solo avisa al superarlo)
--  18. Token de GitHub de cada usuario para sincronizar (cifrado) y cuándo caduca
--  19. Equipos conectados a un repositorio de GitHub y tareas sincronizadas con sus issues
--  20. Tablero de GitHub Projects de cada equipo conectado y tarjeta de cada tarea
--  21. Labels de GitHub de las categorías y sincronización de los hitos con los milestones
--  22. Pull request que cerró la issue de cada tarea
--  23. Assignees de la issue de cada tarea que no son miembros del equipo
--  24. Recurrencia (opcional) de cada tarea: DIARIA, SEMANAL o MENSUAL, guardada como texto.
--      Las tareas existentes quedan sin repetirse
--  25. Cuándo se completó cada tarea (completada_en, null si no está hecha), para las
--      estadísticas. Las tareas que ya estaban hechas toman la fecha de su última
--      modificación, así que en ellas es aproximada
--

-- 1. Categorías de tareas
CREATE TABLE public.categorias (
    id bigserial NOT NULL,
    nombre character varying(255) NOT NULL,
    color character varying(255) NOT NULL DEFAULT 'GRIS',
    usuario_id bigint,
    equipo_id bigint,
    CONSTRAINT categorias_pkey PRIMARY KEY (id),
    CONSTRAINT fk_categorias_usuario FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id),
    CONSTRAINT fk_categorias_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id)
);

-- 2. Categoría de la tarea. Las tareas existentes quedan sin categoría
ALTER TABLE public.tareas ADD COLUMN categoria_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT fk_tareas_categoria FOREIGN KEY (categoria_id) REFERENCES public.categorias(id);

-- 3. Tarea destacada. Las tareas existentes quedan sin destacar
ALTER TABLE public.tareas ADD COLUMN destacada boolean NOT NULL DEFAULT false;

-- 4. Usuario de GitHub (39 caracteres es el máximo que permite GitHub)
ALTER TABLE public.usuarios ADD COLUMN github_login character varying(39);
ALTER TABLE public.usuarios ADD CONSTRAINT usuarios_github_login_key UNIQUE (github_login);

-- 5. Líder del equipo
ALTER TABLE public.equipos ADD COLUMN administrador_id bigint;

ALTER TABLE public.equipos
    ADD CONSTRAINT fk_equipos_administrador FOREIGN KEY (administrador_id) REFERENCES public.usuarios(id);

-- Los equipos que ya existían no tenían líder: se asigna el miembro más antiguo
UPDATE public.equipos e
SET administrador_id = (SELECT MIN(eu.fk_usuario)
                        FROM public.equipo_usuario eu
                        WHERE eu.fk_equipo = e.id);

-- 6. Roles que el líder define dentro de su equipo
CREATE TABLE public.roles_equipo (
                                     id bigserial NOT NULL,
                                     nombre character varying(255) NOT NULL,
                                     equipo_id bigint NOT NULL,
                                     PRIMARY KEY (id),
                                     CONSTRAINT fk_roles_equipo_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id)
);

-- Asignación de roles a los miembros
CREATE TABLE public.rol_usuario (
                                    fk_rol bigint NOT NULL,
                                    fk_usuario bigint NOT NULL,
                                    PRIMARY KEY (fk_rol, fk_usuario),
                                    CONSTRAINT fk_rol_usuario_rol FOREIGN KEY (fk_rol) REFERENCES public.roles_equipo(id),
                                    CONSTRAINT fk_rol_usuario_usuario FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id)
);
-- 7. Contraseña de equipo
-- Los equipos que ya existen se quedan con password NULL, es decir, públicos.
ALTER TABLE public.equipos ADD COLUMN password character varying(255);
-- 8. Solicitudes de acceso a equipos privados (issue #35)
CREATE TABLE public.solicitudes_equipo (
                                           id bigserial NOT NULL,
                                           equipo_id bigint NOT NULL,
                                           usuario_id bigint NOT NULL,
                                           estado character varying(255) NOT NULL,
                                           PRIMARY KEY (id),
                                           CONSTRAINT fk_solicitudes_equipo_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id),
                                           CONSTRAINT fk_solicitudes_equipo_usuario FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id)
);

-- 9. Prioridad de la tarea, opcional (el DEFAULT rellena las filas que ya existen)
ALTER TABLE public.tareas ADD COLUMN prioridad character varying(255) DEFAULT 'MEDIA';

-- 10. Fechas de inicio y de fin de la tarea (opcionales)
ALTER TABLE public.tareas ADD COLUMN fecha_inicio date;
ALTER TABLE public.tareas ADD COLUMN fecha_fin date;

-- 11. Descripción de la tarea: es el antiguo comentario, renombrado y sin límite de longitud
ALTER TABLE public.tareas RENAME COLUMN comentario TO descripcion;
ALTER TABLE public.tareas ALTER COLUMN descripcion TYPE text;

-- 12. Autoría y fechas de creación y de última modificación de la tarea
ALTER TABLE public.tareas ADD COLUMN creada_por_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT fk_tareas_creada_por FOREIGN KEY (creada_por_id) REFERENCES public.usuarios(id);
ALTER TABLE public.tareas ADD COLUMN github_autor character varying(39);
ALTER TABLE public.tareas ADD COLUMN creada_en timestamp without time zone NOT NULL DEFAULT current_timestamp;
ALTER TABLE public.tareas ADD COLUMN actualizada_en timestamp without time zone NOT NULL DEFAULT current_timestamp;

-- 13. Varias categorías por tarea. Se copia la categoría que ya tenía cada tarea.
CREATE TABLE public.tarea_categoria (
    fk_tarea bigint NOT NULL,
    fk_categoria bigint NOT NULL,
    CONSTRAINT tarea_categoria_pkey PRIMARY KEY (fk_tarea, fk_categoria),
    CONSTRAINT fk_tarea_categoria_tarea FOREIGN KEY (fk_tarea) REFERENCES public.tareas(id),
    CONSTRAINT fk_tarea_categoria_categoria FOREIGN KEY (fk_categoria) REFERENCES public.categorias(id)
);
INSERT INTO public.tarea_categoria (fk_tarea, fk_categoria)
    SELECT id, categoria_id FROM public.tareas WHERE categoria_id IS NOT NULL;
ALTER TABLE public.tareas DROP COLUMN categoria_id;

-- 14. Varios responsables por tarea de equipo. Se copia el que ya tenía cada una, y
-- usuario_id se queda solo en las tareas personales.
CREATE TABLE public.tarea_responsable (
    fk_tarea bigint NOT NULL,
    fk_usuario bigint NOT NULL,
    CONSTRAINT tarea_responsable_pkey PRIMARY KEY (fk_tarea, fk_usuario),
    CONSTRAINT fk_tarea_responsable_tarea FOREIGN KEY (fk_tarea) REFERENCES public.tareas(id),
    CONSTRAINT fk_tarea_responsable_usuario FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id)
);
INSERT INTO public.tarea_responsable (fk_tarea, fk_usuario)
    SELECT id, usuario_id FROM public.tareas WHERE equipo_id IS NOT NULL AND usuario_id IS NOT NULL;
UPDATE public.tareas SET usuario_id = NULL WHERE equipo_id IS NOT NULL;

-- 15. Hitos del equipo y el hito de cada tarea. Las tareas existentes quedan sin hito.
CREATE TABLE public.hitos (
    id bigserial NOT NULL,
    nombre character varying(255) NOT NULL,
    descripcion text,
    fecha_limite date,
    cerrado boolean NOT NULL DEFAULT false,
    equipo_id bigint NOT NULL,
    github_milestone integer,
    CONSTRAINT hitos_pkey PRIMARY KEY (id),
    CONSTRAINT fk_hitos_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id),
    CONSTRAINT hitos_equipo_github_milestone_key UNIQUE (equipo_id, github_milestone)
);
ALTER TABLE public.tareas ADD COLUMN hito_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT fk_tareas_hito FOREIGN KEY (hito_id) REFERENCES public.hitos(id);

-- 16. Orden de las tareas de equipo en el tablero. Las que ya había, por id dentro de su equipo.
ALTER TABLE public.tareas ADD COLUMN posicion integer;
UPDATE public.tareas t SET posicion = n.fila
    FROM (SELECT id, row_number() OVER (PARTITION BY equipo_id ORDER BY id) AS fila
          FROM public.tareas WHERE equipo_id IS NOT NULL) n
    WHERE t.id = n.id;

-- 17. Límite de tareas en progreso del equipo (opcional; los equipos que ya había, sin límite)
ALTER TABLE public.equipos ADD COLUMN limite_en_progreso integer;

-- 18. Token de GitHub para sincronizar, cifrado con APP_CLAVE_CIFRADO, su refresh token y
-- cuándo caducan. Los usuarios que ya había quedan sin vincular.
ALTER TABLE public.usuarios ADD COLUMN github_token text;
ALTER TABLE public.usuarios ADD COLUMN github_refresh_token text;
ALTER TABLE public.usuarios ADD COLUMN github_token_caduca timestamp without time zone;
ALTER TABLE public.usuarios ADD COLUMN github_refresh_caduca timestamp without time zone;

-- 19. Repositorio de GitHub de cada equipo (opcional; cada repositorio, en un solo equipo) y,
-- en cada tarea, su issue y el estado de la sincronización. Ningún equipo queda conectado.
ALTER TABLE public.equipos ADD COLUMN github_repo character varying(140);
ALTER TABLE public.equipos ADD CONSTRAINT equipos_github_repo_unico UNIQUE (github_repo);
ALTER TABLE public.equipos ADD COLUMN github_sincronizado_en timestamp without time zone;
ALTER TABLE public.tareas ADD COLUMN github_issue integer;
ALTER TABLE public.tareas ADD COLUMN github_actualizada_en timestamp without time zone;
ALTER TABLE public.tareas ADD COLUMN github_huella character varying(64);
ALTER TABLE public.tareas ADD COLUMN github_pendiente boolean NOT NULL DEFAULT false;
ALTER TABLE public.tareas ADD COLUMN github_pendiente_usuario_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT tareas_github_pendiente_usuario_fk
    FOREIGN KEY (github_pendiente_usuario_id) REFERENCES public.usuarios(id);
ALTER TABLE public.tareas ADD CONSTRAINT tareas_equipo_issue_unica UNIQUE (equipo_id, github_issue);

-- 20. Tablero de GitHub Projects (opcional) de cada equipo conectado: su dirección, su id y qué
-- campo y qué opción corresponden al estado, las fechas y la prioridad; y la tarjeta de cada tarea.
ALTER TABLE public.equipos ADD COLUMN github_proyecto character varying(255);
ALTER TABLE public.equipos ADD COLUMN github_proyecto_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_estado_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_todo character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_progreso character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_hecha character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_inicio_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_fin_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_prioridad_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_alta character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_media character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_baja character varying(100);
ALTER TABLE public.tareas ADD COLUMN github_item_id character varying(100);
ALTER TABLE public.tareas ADD COLUMN github_tablero_actualizada_en timestamp without time zone;

-- 21. Label de GitHub de cada categoría de un equipo conectado (su id, y su nombre y su color la
-- última vez que se vio) y, en los hitos, la sincronización con su milestone y su último cambio.
ALTER TABLE public.categorias ADD COLUMN github_label_id character varying(100);
ALTER TABLE public.categorias ADD COLUMN github_label_nombre character varying(255);
ALTER TABLE public.categorias ADD COLUMN github_label_color character varying(20);
ALTER TABLE public.hitos ADD COLUMN github_actualizado_en timestamp without time zone;
ALTER TABLE public.hitos ADD COLUMN github_huella character varying(64);
ALTER TABLE public.hitos ADD COLUMN github_pendiente boolean NOT NULL DEFAULT false;
ALTER TABLE public.hitos ADD COLUMN actualizado_en timestamp without time zone NOT NULL DEFAULT now();
ALTER TABLE public.hitos ADD CONSTRAINT hitos_equipo_milestone_unico UNIQUE (equipo_id, github_milestone);

-- 22. Número de la pull request mergeada que cerró la issue de la tarea (null: no la cerró una PR)
ALTER TABLE public.tareas ADD COLUMN github_cerrada_por_pr integer;

-- 23. Assignees de la issue de la tarea que no son miembros del equipo (sus usuarios de GitHub,
-- separados por comas): en la app salen como @usuario
ALTER TABLE public.tareas ADD COLUMN github_ajenos character varying(500);

-- 24. Cada cuánto se repite la tarea (DIARIA, SEMANAL o MENSUAL; null: no se repite).
-- Al completarla se crea la siguiente repetición
ALTER TABLE public.tareas ADD COLUMN recurrencia character varying(255);

-- 25. Cuándo pasó la tarea a Hecha (null si no está hecha). Las que ya estaban hechas toman
-- la fecha de su última modificación: para ellas es aproximada
ALTER TABLE public.tareas ADD COLUMN completada_en timestamp;
UPDATE public.tareas SET completada_en = actualizada_en WHERE estado = 'DONE';
