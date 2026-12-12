// Calendario (calendario.html): arrastrar una tarea a otro día mueve sus fechas.
// - Cada tarea es una barra que lleva data-url (adónde enviar), data-dia (el primer día que ocupa en
//   su semana) y data-dias (cuántos ocupa), y cada día de la cuadrícula, data-fecha.
// - Se mueve desde el día de la barra por el que se coge: si se coge por el jueves y se suelta en el
//   sábado, se mueve dos días, aunque la tarea empiece el martes.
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
        var hoy = document.querySelector('.calendario .calendario-dia.hoy');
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

    var diaCogido = null;

    // Días entre dos fechas aaaa-mm-dd, en UTC para que el cambio de hora no reste una
    function diasEntre(desde, hasta) {
        return Math.round((Date.parse(hasta + 'T00:00:00Z') - Date.parse(desde + 'T00:00:00Z')) / 86400000);
    }

    // La fecha aaaa-mm-dd que hay unos días después de otra
    function sumarDias(fecha, dias) {
        return new Date(Date.parse(fecha + 'T00:00:00Z') + dias * 86400000).toISOString().slice(0, 10);
    }

    function quitarMarcas() {
        tabla.querySelectorAll('.calendario-dia.sobre').forEach(function (dia) {
            dia.classList.remove('sobre');
        });
    }

    tabla.querySelectorAll('.calendario-tarea[draggable]').forEach(function (tarea) {
        tarea.addEventListener('dragstart', function (e) {
            arrastrada = tarea;
            // El día de la barra por el que se ha cogido, según dónde está el ratón
            var dias = parseInt(tarea.dataset.dias, 10) || 1;
            var caja = tarea.getBoundingClientRect();
            var indice = Math.floor((e.clientX - caja.left) / (caja.width / dias));
            diaCogido = sumarDias(tarea.dataset.dia, Math.max(0, Math.min(dias - 1, indice)));
            tarea.classList.add('arrastrando');
            e.dataTransfer.effectAllowed = 'move';
            e.dataTransfer.setData('text/plain', tarea.dataset.url);
            // Mientras se arrastra, las barras dejan pasar el ratón a los días que tienen debajo.
            // Después de empezar, o el navegador cancelaría el arrastre.
            setTimeout(function () {
                tabla.classList.add('arrastrando-tarea');
            }, 0);
        });
        tarea.addEventListener('dragend', function () {
            tarea.classList.remove('arrastrando');
            tabla.classList.remove('arrastrando-tarea');
            quitarMarcas();
            arrastrada = null;
        });
    });

    tabla.querySelectorAll('.calendario-dia[data-fecha]').forEach(function (td) {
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
            var dias = diasEntre(diaCogido, td.dataset.fecha);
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
