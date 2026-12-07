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
