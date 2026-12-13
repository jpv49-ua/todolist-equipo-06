--
-- Mueve todas las fechas de los datos un número de días (variable dias), para que un backup
-- con fechas fijas se vea como el día en que se hizo: las tareas vencidas, las de hoy y
-- mañana, los hitos con retraso, el calendario y las estadísticas.
--
-- sql/backup13122026.sql está preparado para verse el 16/12/2026. Para verlo otro día, dias
-- es la diferencia entre ese día y el 16/12/2026. Por ejemplo, para hoy:
--   dias=$(( ($(date -d today +%s) - $(date -d 2026-12-16 +%s)) / 86400 ))
--   docker exec -i postgres-prod psql -U mads mads -1 -v ON_ERROR_STOP=1 -v dias=$dias -f - < sql/mover-fechas.sql
--
-- Conviene lanzarlo el mismo día en que se va a usar: las fechas de creación, modificación y
-- finalización no pasan de ahora, para que ninguna quede en el futuro.
--
-- Solo mueve una vez: si se lanza dos veces, mueve las fechas el doble.
--

\if :{?dias}
\else
\echo 'Falta la variable dias: -v dias=N (ver la cabecera del script)'
\quit
\endif

UPDATE public.tareas SET
    fecha_inicio   = fecha_inicio + :dias,
    fecha_fin      = fecha_fin + :dias,
    creada_en      = LEAST(creada_en + make_interval(days => :dias), now()),
    actualizada_en = LEAST(actualizada_en + make_interval(days => :dias), now()),
    completada_en  = LEAST(completada_en + make_interval(days => :dias), now());

UPDATE public.hitos SET
    fecha_limite   = fecha_limite + :dias,
    actualizado_en = LEAST(actualizado_en + make_interval(days => :dias), now());
