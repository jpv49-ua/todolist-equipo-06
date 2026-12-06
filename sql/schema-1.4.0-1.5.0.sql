--
-- Migración del esquema de la versión 1.4.0 a la 1.5.0
--
-- Cambios:
--   1. Usuario de GitHub (opcional) de cada usuario, para entrar con GitHub.
--      No puede haber dos usuarios con el mismo. Los usuarios existentes quedan sin él.
--   2. Prioridad de cada tarea (BAJA, MEDIA o ALTA, guardada como texto).
--      Es obligatoria: las tareas existentes quedan con MEDIA.
--
-- La contraseña ya admitía nulos desde la 1.2.0: los usuarios que se crean al entrar
-- con GitHub o Google no tienen contraseña.
--

-- 1. Usuario de GitHub (39 caracteres es el máximo que permite GitHub)
ALTER TABLE public.usuarios ADD COLUMN github_login character varying(39);
ALTER TABLE public.usuarios ADD CONSTRAINT usuarios_github_login_key UNIQUE (github_login);

-- 2. Prioridad de la tarea (el DEFAULT rellena las filas que ya existen)
ALTER TABLE public.tareas ADD COLUMN prioridad character varying(255) NOT NULL DEFAULT 'MEDIA';
