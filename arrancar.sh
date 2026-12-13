#!/usr/bin/env bash
#
# Arranca la aplicación con cada perfil, preparando antes lo que necesite.
#
# Uso:
#   ./arrancar.sh dev                                H2 en memoria con los datos de prueba de InitDbService
#   ./arrancar.sh postgres [--datos] [--reset]       app en local + PostgreSQL en el contenedor postgres-develop
#   ./arrancar.sh prod     [--datos] [--reset] [--si]  app y PostgreSQL en contenedores en la misma red (postgres-prod)
#   ./arrancar.sh parar                              para la app de prod y los contenedores de PostgreSQL (no borra datos)
#
# Opciones:
#   --datos  si la base de datos está vacía (o con --reset), carga también los datos de prueba
#   --reset  borra la base de datos y la carga de nuevo (se pierden los datos)
#   --si     con prod --reset, no pide confirmación
#
# Si la base de datos está vacía se carga su esquema con sql/cargar-bd.sh; si ya tiene
# tablas no se toca, salvo con --reset. Los nombres se pueden cambiar con variables de
# entorno: CONTENEDOR_DEV, PUERTO_DB, CONTENEDOR_PROD, RED, IMAGEN, CONTENEDOR_APP, PUERTO_APP.
#
# Si existe el fichero .env.local, se cargan antes sus variables: las claves para
# entrar con GitHub y Google (copiar .env.local.example). Sin él, todo funciona igual.
#
set -euo pipefail

CONTENEDOR_DEV=${CONTENEDOR_DEV:-postgres-develop}
PUERTO_DB=${PUERTO_DB:-5432}
CONTENEDOR_PROD=${CONTENEDOR_PROD:-postgres-prod}
RED=${RED:-network-equipo}
IMAGEN=${IMAGEN:-mads-todolist}
CONTENEDOR_APP=${CONTENEDOR_APP:-todolist-app}
PUERTO_APP=${PUERTO_APP:-8080}

DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"

# Claves de GitHub y Google para el login (ver .env.local.example). El fichero no se
# sube a GitHub (.gitignore). Sin él no se carga nada y los botones no salen.
if [[ -f .env.local ]]; then
    echo "==> Cargando claves de .env.local"
    set -a
    # shellcheck disable=SC1091
    source .env.local
    set +a
fi
# URL de la app, para la dirección de vuelta de GitHub y Google: sigue al puerto
export APP_URL=${APP_URL:-http://localhost:${PUERTO_APP:-8080}}

ayuda() { sed -n '3,22p' "$0" | sed 's/^# \{0,1\}//'; }
error() { echo "Error: $*" >&2; exit 1; }
paso() { echo "==> $*"; }

# ---------- Opciones ----------

[[ $# -ge 1 ]] || { ayuda; exit 2; }
COMANDO=$1; shift
DATOS=false; RESET=false; SI=false
for opcion in "$@"; do
    case "$opcion" in
        --datos) DATOS=true ;;
        --reset) RESET=true ;;
        --si) SI=true ;;
        *) echo "Opción desconocida: $opcion" >&2; echo >&2; ayuda >&2; exit 2 ;;
    esac
done

# ---------- Funciones auxiliares ----------

comprobar_docker() {
    docker info > /dev/null 2>&1 || error "Docker no está en marcha. Arranca Docker Desktop (o el servicio docker) y vuelve a probar."
}

# Falla si el puerto ya está en uso (p.ej. otra instancia de la app)
puerto_libre() {
    if command -v lsof > /dev/null && lsof -nP -iTCP:"$1" -sTCP:LISTEN > /dev/null 2>&1; then
        error "el puerto $1 ya está en uso. Para la otra aplicación (o usa ./arrancar.sh parar) y vuelve a probar."
    fi
}

estado_contenedor() {
    docker inspect -f '{{.State.Running}}' "$1" 2>/dev/null || echo "no-existe"
}

# Crea el contenedor de PostgreSQL si no existe o lo arranca si está parado, y espera a
# que acepte conexiones. Los argumentos que siguen al nombre (red, puerto) solo se usan al crearlo.
asegurar_contenedor_bd() {
    local nombre=$1; shift
    case "$(estado_contenedor "$nombre")" in
        true) paso "PostgreSQL ya está en marcha en el contenedor $nombre" ;;
        false) paso "Arrancando el contenedor $nombre"; docker start "$nombre" > /dev/null ;;
        *) paso "Creando el contenedor $nombre (postgres:13)"
           docker run -d --name "$nombre" "$@" \
               -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13 > /dev/null ;;
    esac
    # Por TCP (-h localhost): mientras se inicializa un contenedor nuevo, PostgreSQL
    # arranca un servidor temporal que solo escucha en el socket y luego se reinicia
    for _ in $(seq 1 30); do
        docker exec "$nombre" pg_isready -h localhost -U mads -d mads -q && return 0
        sleep 1
    done
    error "PostgreSQL no responde en el contenedor $nombre. Mira los logs con: docker logs $nombre"
}

bd_vacia() {
    [[ "$(echo "SELECT to_regclass('public.usuarios') IS NULL;" \
          | docker exec -i "$1" psql -U mads -d mads -tA)" == "t" ]]
}

# Carga el esquema (y los datos de prueba con --datos) si la base de datos está vacía o
# se ha pedido --reset. Si ya tiene tablas, no la toca.
preparar_bd() {
    local nombre=$1 args=()
    $DATOS && args+=(--datos)
    if $RESET; then
        CONTENEDOR=$nombre sql/cargar-bd.sh --reset ${args[@]+"${args[@]}"}
    elif bd_vacia "$nombre"; then
        paso "La base de datos está vacía: cargando el esquema$($DATOS && echo ' y los datos de prueba')"
        CONTENEDOR=$nombre sql/cargar-bd.sh ${args[@]+"${args[@]}"}
    else
        paso "La base de datos ya tiene tablas: se usa tal como está"
        if $DATOS; then
            echo "    Aviso: no se cargan los datos de prueba porque ya hay datos. Para borrarlos y cargarlos, añade --reset." >&2
        fi
    fi
}

# Espera a que la app responda en /login
esperar_app() {
    for _ in $(seq 1 60); do
        curl -s -o /dev/null "http://localhost:$PUERTO_APP/login" && return 0
        sleep 1
    done
    return 1
}

# ---------- Subcomandos ----------

case "$COMANDO" in
    dev)
        if $DATOS || $RESET; then
            echo "Aviso: en dev se ignoran --datos y --reset: H2 empieza vacío en cada arranque e InitDbService carga los datos de prueba." >&2
        fi
        puerto_libre "$PUERTO_APP"
        paso "Arrancando la app con el perfil dev (H2 en memoria) en http://localhost:$PUERTO_APP (Ctrl+C para parar)"
        exec ./mvnw spring-boot:run -D spring-boot.run.arguments="--server.port=$PUERTO_APP"
        ;;

    postgres)
        comprobar_docker
        puerto_libre "$PUERTO_APP"
        asegurar_contenedor_bd "$CONTENEDOR_DEV" -p "$PUERTO_DB:5432"
        preparar_bd "$CONTENEDOR_DEV"
        paso "Arrancando la app con el perfil postgres en http://localhost:$PUERTO_APP (Ctrl+C para parar)"
        exec ./mvnw spring-boot:run -D spring-boot.run.profiles=postgres \
            -D spring-boot.run.arguments="--POSTGRES_PORT=$PUERTO_DB --server.port=$PUERTO_APP"
        ;;

    prod)
        comprobar_docker
        if $RESET && ! $SI; then
            read -r -p "Se va a BORRAR la base de datos del contenedor $CONTENEDOR_PROD. Escribe «si» para continuar: " respuesta
            [[ "$respuesta" == "si" ]] || { echo "Cancelado."; exit 1; }
        fi
        if ! docker network inspect "$RED" > /dev/null 2>&1; then
            paso "Creando la red $RED"
            docker network create "$RED" > /dev/null
        fi
        asegurar_contenedor_bd "$CONTENEDOR_PROD" --network "$RED"
        # Un contenedor creado antes a mano puede no estar en la red de la app
        if ! docker inspect -f '{{range $red, $_ := .NetworkSettings.Networks}}{{$red}} {{end}}' "$CONTENEDOR_PROD" | grep -qw -- "$RED"; then
            paso "Conectando $CONTENEDOR_PROD a la red $RED"
            docker network connect "$RED" "$CONTENEDOR_PROD"
        fi
        preparar_bd "$CONTENEDOR_PROD"

        paso "Compilando la app"
        ./mvnw -q clean package -DskipTests
        paso "Construyendo la imagen $IMAGEN"
        docker build -q -t "$IMAGEN" . > /dev/null

        docker rm -f "$CONTENEDOR_APP" > /dev/null 2>&1 || true
        puerto_libre "$PUERTO_APP"
        paso "Arrancando la app (contenedor $CONTENEDOR_APP) con el perfil postgres-prod"
        # El contenedor no hereda las variables: se le pasan las del login con GitHub y Google
        # y la clave con la que se cifran los tokens de la sincronización con GitHub
        variables_oauth=()
        for variable in GITHUB_CLIENT_ID GITHUB_CLIENT_SECRET GOOGLE_CLIENT_ID GOOGLE_CLIENT_SECRET; do
            [[ -n "${!variable:-}" ]] && variables_oauth+=(-e "$variable")
        done
        [[ ${#variables_oauth[@]} -gt 0 ]] && variables_oauth+=(-e APP_URL)
        [[ -n "${APP_CLAVE_CIFRADO:-}" ]] && variables_oauth+=(-e APP_CLAVE_CIFRADO)
        docker run -d --name "$CONTENEDOR_APP" --network "$RED" -p "$PUERTO_APP:8080" \
            ${variables_oauth[@]+"${variables_oauth[@]}"} "$IMAGEN" \
            --spring.profiles.active=postgres-prod --POSTGRES_HOST="$CONTENEDOR_PROD" > /dev/null
        if ! esperar_app; then
            docker logs --tail 30 "$CONTENEDOR_APP" >&2
            error "la app no responde. Arriba están las últimas líneas de su log."
        fi
        echo
        echo "Listo: http://localhost:$PUERTO_APP"
        echo "  Logs:  docker logs -f $CONTENEDOR_APP"
        echo "  Parar: ./arrancar.sh parar"
        ;;

    parar)
        comprobar_docker
        if [[ "$(estado_contenedor "$CONTENEDOR_APP")" != "no-existe" ]]; then
            paso "Parando y quitando el contenedor de la app $CONTENEDOR_APP"
            docker rm -f "$CONTENEDOR_APP" > /dev/null
        fi
        for nombre in "$CONTENEDOR_DEV" "$CONTENEDOR_PROD"; do
            if [[ "$(estado_contenedor "$nombre")" == "true" ]]; then
                paso "Parando $nombre (sus datos se conservan)"
                docker stop "$nombre" > /dev/null
            fi
        done
        echo "Todo parado. La app de dev o postgres, si sigue abierta, se para con Ctrl+C en su terminal."
        ;;

    -h|--help|ayuda) ayuda ;;

    *) echo "Comando desconocido: $COMANDO" >&2; echo >&2; ayuda >&2; exit 2 ;;
esac
