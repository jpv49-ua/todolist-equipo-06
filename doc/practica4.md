# Práctica 4 - ToDoList

## Release 1.3.0

Esta versión (18-11-2026) añade comentarios en las tareas, tareas de equipo, edición del perfil de usuario y estado de las tareas. Además prepara el despliegue en producción con dos contenedores Docker (aplicación y PostgreSQL), un perfil de producción y una migración manual del esquema de datos.

El equipo ha trabajado con GitFlow: cada funcionalidad en una rama de *feature* integrada en `develop` mediante *pull request*, y una rama `release-1.3.0` integrada en `main`.

## 1. Cambios en la aplicación

### Comentario en las tareas

Cada tarea puede tener un comentario opcional (atributo `comentario` de `Tarea`). `TareaService` ofrece `guardaComentario`, que añade o sustituye el comentario y rechaza los vacíos, y `borraComentario`. El listado de tareas lo muestra en una columna propia y la plantilla `detalleTarea.html` permite escribirlo.

También se ha unificado el estilo de los botones de la aplicación (botones de contorno e iconos para editar y borrar).

### Tareas de equipo

Una tarea puede pertenecer a un equipo (relación muchos-a-uno de `Tarea` con `Equipo`) y su responsable pasa a ser opcional. Los miembros del equipo ven el listado común en la ficha del equipo y pueden crear, editar, borrar y asignarse tareas. Las tareas de equipo no aparecen en el listado personal.

- Servicio: `nuevaTareaEquipo`, `modificaTareaEquipo` y `allTareasEquipo` en `TareaService`; `esMiembroDeEquipo` en `EquipoService`.
- Acceso: quien no es miembro del equipo recibe un 401 (`UsuarioNoMiembroEquipoException`).
- Plantillas: `formNuevaTareaEquipo.html`, `formEditarTareaEquipo.html` y cambios en `descripcionEquipo.html`.

### Edición del perfil de usuario

El usuario puede modificar su email, nombre y fecha de nacimiento. `UsuarioService.modificaUsuario` comprueba que el email no esté vacío ni pertenezca a otro usuario. El formulario usa el DTO `PerfilData` y la plantilla `formEditarPerfil.html`.

### Estado de las tareas

Las tareas personales tienen un estado (`TODO`, `IN_PROGRESS` o `DONE`, enum `EstadoTareaEnum`), con valor `TODO` por defecto y guardado como texto en la base de datos. Se cambia con un selector en el listado de tareas, a través de `TareaService.cambiaEstadoTarea`.

### Rutas nuevas

| Método | Ruta | Descripción |
| :--- | :--- | :--- |
| `GET` | `/tareas/{id}` | Formulario del comentario de una tarea |
| `POST` / `DELETE` | `/tareas/{id}/comentario` | Guardar o borrar el comentario |
| `POST` | `/tareas/{id}/estado` | Cambiar el estado de la tarea |
| `GET` / `POST` | `/equipos/{id}/tareas/nueva` | Crear una tarea de equipo |
| `GET` / `POST` | `/equipos/{id}/tareas/{idTarea}/editar` | Modificar una tarea de equipo |
| `POST` | `/equipos/{id}/tareas/{idTarea}/borrar` | Borrar una tarea de equipo |
| `POST` | `/equipos/{id}/tareas/{idTarea}/asignarme` | Asignarse una tarea de equipo |
| `GET` / `POST` | `/cuenta/editar` | Editar el perfil |

### Código destacado

Al crear una tarea de equipo, el responsable es opcional, pero si se indica debe ser miembro del equipo (`TareaService.nuevaTareaEquipo`):

```java
Tarea tarea = new Tarea(equipo, tituloTarea.trim());
if (idResponsable != null) {
    Usuario responsable = usuarioRepository.findById(idResponsable).orElse(null);
    if (responsable == null) {
        throw new TareaServiceException("Usuario " + idResponsable + " no existe al crear tarea " + tituloTarea);
    }
    if (!equipo.getUsuarios().contains(responsable)) {
        throw new TareaServiceException("Usuario " + idResponsable + " no pertenece al equipo " + idEquipo);
    }
    tarea.setUsuario(responsable);
}
tareaRepository.save(tarea);
```

### Cambios posteriores a la release

Después de publicar la 1.3.0 se han integrado en `develop`, y no forman parte de la release:

- Los estados de las tareas se muestran en español en el selector.
- El listado de usuarios separa las columnas de rol y estado.
- El usuario puede cambiar su contraseña (`/cuenta/contrasena`).

## 2. Despliegue en producción

### Perfiles

| Perfil | `ddl-auto` | Uso |
| :--- | :--- | :--- |
| `postgres` | `update` en la aplicación | Desarrollo: Hibernate crea y actualiza las tablas |
| `postgres-prod` | `validate` | Producción: solo comprueba que el esquema coincide con las entidades |

Ambos se conectan a la base de datos `mads` y permiten cambiar `POSTGRES_HOST`, `POSTGRES_PORT`, `DB_USER` y `DB_PASSWD`.

### Contenedores

La aplicación y PostgreSQL 13 se ejecutan en dos contenedores unidos por la red `network-equipo`. La aplicación llega a la base de datos por el alias `postgres`. El `Dockerfile` pasa a `java -jar` los argumentos de `docker run`, lo que permite elegir el perfil al arrancar.

Desde la raíz del proyecto:

```bash
docker network create network-equipo
docker run -d --network network-equipo --network-alias postgres -v ${PWD}:/mi-host --name db-equipo -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13
```

### Actualización de la versión 1.2.0 a la 1.3.0

Con la base de datos 1.2.0 en marcha:

```bash
# 1. Copia de seguridad previa
docker exec db-equipo pg_dump -U mads --clean mads > sql/backup.sql

# 2. Migración del esquema
docker exec -i db-equipo psql -U mads -v ON_ERROR_STOP=1 mads < sql/schema-1.2.0-1.3.0.sql

# 3. Arranque de la nueva versión
docker run --rm --network network-equipo -p 8080:8080 jpv49/mads-todolist-equipo06:1.3.0 --spring.profiles.active=postgres-prod --POSTGRES_HOST=postgres
```

La migración se ha probado sobre una base de datos vacía, restaurando la copia `sql/backup11112026.sql` (versión 1.2.0), aplicando el script y arrancando la aplicación con `postgres-prod`. La copia `sql/backup03122026.sql`, generada después de la release, contiene datos de prueba con el esquema 1.3.0.

## 3. Esquemas de datos

### Versión 1.2.0

Fichero completo: [`sql/schema-1.2.0.sql`](../sql/schema-1.2.0.sql). Tablas (las claves primarias y ajenas se definen en el fichero):

```sql
CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    admin boolean NOT NULL,
    bloqueado boolean NOT NULL,
    email character varying(255) NOT NULL,
    fecha_nacimiento date,
    nombre character varying(255),
    password character varying(255)
);

CREATE TABLE public.equipos (
    id bigint NOT NULL,
    nombre character varying(255) NOT NULL
);

CREATE TABLE public.equipo_usuario (
    fk_equipo bigint NOT NULL,
    fk_usuario bigint NOT NULL
);

CREATE TABLE public.tareas (
    id bigint NOT NULL,
    titulo character varying(255) NOT NULL,
    usuario_id bigint NOT NULL
);
```

### Versión 1.3.0

Fichero completo: [`sql/schema-1.3.0.sql`](../sql/schema-1.3.0.sql). Solo cambia la tabla `tareas`:

```sql
CREATE TABLE public.tareas (
    id bigint NOT NULL,
    comentario character varying(255),
    estado character varying(255),
    titulo character varying(255) NOT NULL,
    equipo_id bigint,
    usuario_id bigint
);
```

Se añade además una clave ajena de `tareas.equipo_id` a `equipos.id`.

### Script de migración

Fichero: [`sql/schema-1.2.0-1.3.0.sql`](../sql/schema-1.2.0-1.3.0.sql).

```sql
-- 1. Comentario de la tarea
ALTER TABLE public.tareas ADD COLUMN comentario character varying(255);

-- 2. Tareas de equipo: columna equipo_id y su clave ajena a equipos
ALTER TABLE public.tareas ADD COLUMN equipo_id bigint;

ALTER TABLE public.tareas
    ADD CONSTRAINT fk_tareas_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);

-- 3. El responsable de una tarea de equipo es opcional
ALTER TABLE public.tareas ALTER COLUMN usuario_id DROP NOT NULL;

-- 4. Estado de la tarea, guardado como texto. Las tareas existentes quedan en TODO
ALTER TABLE public.tareas ADD COLUMN estado character varying(255) NOT NULL DEFAULT 'TODO';
```

El esquema 1.3.0 es el que genera Hibernate, por lo que difiere en detalles de una base de datos migrada: en la migrada `estado` es `NOT NULL DEFAULT 'TODO'` (necesario para las tareas ya existentes), la clave ajena se llama `fk_tareas_equipo` y las columnas nuevas quedan al final. La validación de `postgres-prod` acepta ambos.

## 4. Imagen Docker

Repositorio en Docker Hub: <https://hub.docker.com/repository/docker/jpv49/mads-todolist-equipo06/tags/1.3.0/sha256-895bd695ef4f36c9f8b8b90028536ad2f00ea361366b03633e83e744a4631922>

Imagen de esta versión: `jpv49/mads-todolist-equipo06:1.3.0`
