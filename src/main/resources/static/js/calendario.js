// Calendario (calendario.html): arrastrar una tarea a otro día mueve sus fechas.
// - Cada tarea lleva data-url (adónde enviar) y data-dia (el día de la celda de la que sale; una
//   tarea de varios días sale en todos ellos) y cada celda, data-fecha.
// - Al soltarla, se envía #formMoverFechas con los días de diferencia: el servidor mueve inicio y
//   fin a la vez, así que la tarea sigue durando lo mismo.
// Sin JavaScript (o en el móvil, con la Agenda) cada tarea sigue siendo un enlace a su detalle.
(function () {
    'use strict';

    // En el móvil (Agenda) el mes actual se abre en hoy, sin tener que bajar desde el día 1. Si hoy
    // no tiene tareas, en el siguiente día que las tenga.
    var agenda = document.querySelector('.agenda');
    if (agenda && agenda.offsetParent !== null) {
        var dias = agenda.querySelectorAll('.agenda-dia[data-fecha]');
        var hoy = document.querySelector('.calendario td.hoy');
        var desde = hoy ? hoy.dataset.fecha : null;
        for (var i = 0; desde && i < dias.length; i++) {
            if (dias[i].dataset.fecha >= desde) {
                if (i > 0) {
                    dias[i].scrollIntoView({block: 'start'});
                }
                break;
            }
        }
    }

    var tabla = document.querySelector('.calendario');
    var form = document.getElementById('formMoverFechas');
    if (!tabla || !form) {
        return;
    }
    var arrastrada = null;

    // Días entre dos fechas aaaa-mm-dd, en UTC para que el cambio de hora no reste una
    function diasEntre(desde, hasta) {
        return Math.round((Date.parse(hasta + 'T00:00:00Z') - Date.parse(desde + 'T00:00:00Z')) / 86400000);
    }

    function quitarMarcas() {
        tabla.querySelectorAll('td.sobre').forEach(function (td) {
            td.classList.remove('sobre');
        });
    }

    tabla.querySelectorAll('.calendario-tarea[draggable]').forEach(function (tarea) {
        tarea.addEventListener('dragstart', function (e) {
            arrastrada = tarea;
            tarea.classList.add('arrastrando');
            e.dataTransfer.effectAllowed = 'move';
            e.dataTransfer.setData('text/plain', tarea.dataset.url);
        });
        tarea.addEventListener('dragend', function () {
            tarea.classList.remove('arrastrando');
            quitarMarcas();
            arrastrada = null;
        });
    });

    tabla.querySelectorAll('td[data-fecha]').forEach(function (td) {
        td.addEventListener('dragover', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault();
            e.dataTransfer.dropEffect = 'move';
            if (!td.classList.contains('sobre')) {
                quitarMarcas();
                td.classList.add('sobre');
            }
        });
        td.addEventListener('dragleave', function (e) {
            if (!td.contains(e.relatedTarget)) {
                td.classList.remove('sobre');
            }
        });
        td.addEventListener('drop', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault();
            var dias = diasEntre(arrastrada.dataset.dia, td.dataset.fecha);
            quitarMarcas();
            if (dias === 0) {
                return;
            }
            form.action = arrastrada.dataset.url;
            form.elements.dias.value = dias;
            form.submit();
        });
    });
})();
