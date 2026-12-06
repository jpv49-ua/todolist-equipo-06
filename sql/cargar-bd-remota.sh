#!/usr/bin/env bash
#
# Carga el esquema de la base de datos (y los datos de prueba con --datos) en una
# base de datos PostgreSQL remota, como la de Supabase, aplicando las migraciones
# en orden. Para los contenedores locales se sigue usando sql/cargar-bd.sh.
#
# Uso: BD_URL='postgresql://usuario:contraseña@host:5432/postgres?sslmode=require' \
#        sql/cargar-bd-remota.sh [--reset] [--datos] [--si]
#      o sql/cargar-bd-remota.sh --migracion schema-1.4.0-1.5.0.sql
#   --reset      borra antes las tablas de la app (se pierden sus datos); pide confirmación
#   --datos      carga al final los datos de prueba (datos-prueba-1.4.0.sql, válidos
#                también para el esquema 1.5.0)
#   --si         con --reset, no pide confirmación
#   --migracion  aplica solo esa migración a una base de datos ya cargada, sin borrar
#                nada (p.ej. al sacar una versión nueva con cambios en el esquema)
#
# Necesita Docker: psql se ejecuta en un contenedor temporal, así no hace falta
# tenerlo instalado. La contraseña va dentro de BD_URL y no se muestra.
#
# Diferencias con cargar-bd.sh:
#  - Quita al vuelo las líneas «ALTER ... OWNER TO ...» de las migraciones, porque el
#    rol mads no existe en la base de datos remota. Los ficheros de sql/ no se tocan.
#  - --reset solo borra las tablas de la app, no el esquema public (en Supabase tiene
#    permisos propios que no hay que perder).
#  - Al terminar activa Row Level Security en las tablas de la app. Supabase publica el
#    esquema public por su API REST: con RLS y sin políticas, esa API no devuelve nada.
#    La app se conecta como dueña de las tablas, así que a ella no le afecta.
#
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"

# Las mismas migraciones y en el mismo orden que en cargar-bd.sh: si se añade una
# allí, hay que añadirla también aquí (y su tabla en TABLAS si crea alguna).
MIGRACIONES=(
    schema-1.2.0.sql
    schema-1.2.0-1.3.0.sql
    schema-1.3.0-1.4.0.sql
    schema-1.4.0-1.5.0.sql
)
DATOS=datos-prueba-1.4.0.sql
TABLAS=(equipo_usuario tareas categorias equipos usuarios)
IMAGEN_PSQL=postgres:17

RESET=false
CARGAR_DATOS=false
SI=false
MIGRACION=""
while [[ $# -gt 0 ]]; do
    opcion="$1"
    shift
    case "$opcion" in
        --reset) RESET=true ;;
        --datos) CARGAR_DATOS=true ;;
        --si) SI=true ;;
        --migracion)
            [[ $# -gt 0 ]] || { echo "Error: --migracion necesita el nombre del fichero, p.ej. --migracion schema-1.4.0-1.5.0.sql" >&2; exit 2; }
            MIGRACION="$(basename "$1")"
            shift ;;
        -h|--help) sed -n '3,27p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) echo "Opción desconocida: $opcion (usa --reset, --datos, --si, --migracion o --help)" >&2; exit 2 ;;
    esac
done

if [[ -n "$MIGRACION" ]]; then
    { $RESET || $CARGAR_DATOS; } && { echo "Error: --migracion no se combina con --reset ni --datos." >&2; exit 2; }
    [[ " ${MIGRACIONES[*]} " == *" $MIGRACION "* ]] || { echo "Error: $MIGRACION no está en la lista de migraciones: ${MIGRACIONES[*]}" >&2; exit 2; }
fi

[[ -n "${BD_URL:-}" ]] || { echo "Error: falta la variable BD_URL con la URL de conexión (ver --help)." >&2; exit 2; }
docker info > /dev/null 2>&1 || { echo "Error: Docker no está en marcha. Arráncalo y vuelve a probar." >&2; exit 1; }

# Host de BD_URL, para los mensajes (sin usuario ni contraseña)
HOST="$(echo "$BD_URL" | sed -E 's#^[a-z]+://([^@]*@)?([^:/?]+).*#\2#')"

# psql en un contenedor temporal. La URL se pasa por variable de entorno para que no
# aparezca en la línea de comandos.
psql_remoto() {
    docker run --rm -i -e BD_URL -e PGOPTIONS="-c client_min_messages=warning" "$IMAGEN_PSQL" \
        sh -c 'exec psql "$BD_URL" "$@"' psql "$@"
}

# Ejecuta un script SQL leído de la entrada estándar en una sola transacción:
# si falla, se deshace entero y el script se para.
ejecutar() {
    psql_remoto -q -1 -v ON_ERROR_STOP=1 -f - > /dev/null
}

docker image inspect "$IMAGEN_PSQL" > /dev/null 2>&1 || { echo "Descargando la imagen $IMAGEN_PSQL (solo la primera vez)..."; docker pull -q "$IMAGEN_PSQL" > /dev/null; }

echo "Conectando con $HOST..."
HAY_TABLAS="$(echo "SELECT to_regclass('public.usuarios') IS NOT NULL;" | psql_remoto -tA)"

# Solo una migración, sobre una base de datos que ya tiene las tablas de la app
if [[ -n "$MIGRACION" ]]; then
    [[ "$HAY_TABLAS" == "t" ]] || { echo "Error: la base de datos está vacía; cárgala entera sin --migracion." >&2; exit 1; }
    echo "Aplicando $MIGRACION"
    sed -E '/^ALTER .* OWNER TO /d' "$DIR/$MIGRACION" | ejecutar
    echo "Activando Row Level Security en las tablas de la app"
    for tabla in "${TABLAS[@]}"; do
        echo "ALTER TABLE public.$tabla ENABLE ROW LEVEL SECURITY;"
    done | ejecutar
    echo "Listo: $MIGRACION aplicada en $HOST."
    exit 0
fi

if $RESET; then
    if ! $SI; then
        read -r -p "Se van a BORRAR las tablas de la app en $HOST. Escribe «si» para continuar: " respuesta
        [[ "$respuesta" == "si" ]] || { echo "Cancelado."; exit 1; }
    fi
    echo "Borrando las tablas de la app..."
    echo "DROP TABLE IF EXISTS $(printf 'public.%s, ' "${TABLAS[@]}" | sed 's/, $//') CASCADE;" | ejecutar
elif [[ "$HAY_TABLAS" == "t" ]]; then
    echo "Error: la base de datos ya tiene las tablas de la app. Usa --reset para borrarlas y cargarlas de nuevo." >&2
    exit 1
fi

for fichero in "${MIGRACIONES[@]}"; do
    echo "Aplicando $fichero"
    sed -E '/^ALTER .* OWNER TO /d' "$DIR/$fichero" | ejecutar
done

if $CARGAR_DATOS; then
    echo "Cargando $DATOS"
    ejecutar < "$DIR/$DATOS"
fi

echo "Activando Row Level Security en las tablas de la app"
for tabla in "${TABLAS[@]}"; do
    echo "ALTER TABLE public.$tabla ENABLE ROW LEVEL SECURITY;"
done | ejecutar

echo "Listo: base de datos de $HOST en la versión 1.5.0$($CARGAR_DATOS && echo ' con datos de prueba')."
