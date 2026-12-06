#!/usr/bin/env bash
#
# Carga el esquema de la base de datos PostgreSQL aplicando las migraciones
# en orden, dentro del contenedor de Docker.
#
# Uso: sql/cargar-bd.sh [--reset] [--datos]
#   --reset  borra antes todo el esquema public (se pierden los datos)
#   --datos  carga al final los datos de prueba (datos-prueba-1.4.0.sql)
#
# El contenedor es postgres-develop; se puede cambiar con la variable
# CONTENEDOR, p.ej. CONTENEDOR=postgres-prod sql/cargar-bd.sh --reset
#
# Sin --reset solo sirve para una base de datos vacía: siempre aplica
# todas las migraciones desde la primera.
#
set -euo pipefail

CONTENEDOR=${CONTENEDOR:-postgres-develop}
DIR="$(cd "$(dirname "$0")" && pwd)"

# Migraciones en el orden en que se aplican. No se usa un comodín porque el
# orden alfabético pone schema-1.2.0-1.3.0.sql antes que schema-1.2.0.sql.
# Al sacar una versión con cambios en el esquema, añadir aquí su script.
MIGRACIONES=(
    schema-1.2.0.sql
    schema-1.2.0-1.3.0.sql
    schema-1.3.0-1.4.0.sql
    schema-1.4.0-1.5.0.sql
)
DATOS=datos-prueba-1.4.0.sql

RESET=false
CARGAR_DATOS=false
for opcion in "$@"; do
    case "$opcion" in
        --reset) RESET=true ;;
        --datos) CARGAR_DATOS=true ;;
        -h|--help) sed -n '3,14p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) echo "Opción desconocida: $opcion (usa --reset, --datos o --help)" >&2; exit 2 ;;
    esac
done

ESTADO="$(docker inspect -f '{{.State.Running}}' "$CONTENEDOR" 2>/dev/null || true)"
if [[ "$ESTADO" == "false" ]]; then
    echo "Error: el contenedor '$CONTENEDOR' está parado. Arráncalo con: docker start $CONTENEDOR" >&2
    exit 1
elif [[ "$ESTADO" != "true" ]]; then
    echo "Error: no existe el contenedor '$CONTENEDOR'. Créalo con, por ejemplo:" >&2
    echo "  docker run -d --name $CONTENEDOR -p 5432:5432 -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13" >&2
    exit 1
fi

# Espera a que PostgreSQL acepte conexiones (recién arrancado tarda unos segundos)
for _ in $(seq 1 30); do
    docker exec "$CONTENEDOR" pg_isready -h localhost -U mads -d mads -q && break
    sleep 1
done

# Ejecuta un script SQL leído de la entrada estándar en una sola transacción:
# si falla, se deshace entero y el script se para.
ejecutar() {
    docker exec -i -e PGOPTIONS="-c client_min_messages=warning" "$CONTENEDOR" psql -U mads -d mads -q -1 -v ON_ERROR_STOP=1 -f - > /dev/null
}

if $RESET; then
    echo "Borrando el esquema public..."
    echo 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;' | ejecutar
elif [[ "$(echo "SELECT to_regclass('public.usuarios') IS NOT NULL;" \
          | docker exec -i "$CONTENEDOR" psql -U mads -d mads -tA)" == "t" ]]; then
    echo "Error: la base de datos ya tiene tablas. Usa --reset para borrarla y cargarla de nuevo." >&2
    exit 1
fi

for fichero in "${MIGRACIONES[@]}"; do
    echo "Aplicando $fichero"
    ejecutar < "$DIR/$fichero"
done

if $CARGAR_DATOS; then
    echo "Cargando $DATOS"
    ejecutar < "$DIR/$DATOS"
fi

echo "Listo: base de datos de '$CONTENEDOR' en la versión 1.5.0$($CARGAR_DATOS && echo ' con datos de prueba')."
