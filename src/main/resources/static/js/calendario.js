// Calendario (calendario.html): arrastrar una tarea a otro día mueve sus fechas, y pulsar un día
// (o arrastrar sobre varios) abre la ventanita para crear una tarea con esas fechas.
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

    // Nueva tarea pulsando un día, como en Google Calendar:
    // - Al pulsar un día (o con Intro o Espacio, si tiene el foco) se abre la ventanita junto a él,
    //   con ese día de inicio y de fin. Arrastrando sobre varios, del primero al último.
    // - Es un <dialog> modal: se cierra con Esc o al pulsar fuera y el foco vuelve al calendario.
    // - Si la fecha de fin es anterior a la de inicio, se muestra el error y no se envía (el
    //   servidor también lo comprueba). Más opciones lleva lo escrito al formulario completo.
    var ventana = document.getElementById('nuevaTareaCalendario');
    if (!ventana || typeof ventana.showModal !== 'function') {
        return;
    }
    var formNueva = ventana.querySelector('form');
    var titulo = formNueva.elements.titulo;
    var inicio = formNueva.elements.fechaInicio;
    var fin = formNueva.elements.fechaFin;
    var error = ventana.querySelector('.nueva-tarea-error');
    var dias = Array.prototype.slice.call(tabla.querySelectorAll('.calendario-dia[role="button"]'));
    var seleccion = null;  // {desde, hasta}: los días que se están eligiendo al arrastrar

    function marcarSeleccion(desde, hasta) {
        var primero = desde < hasta ? desde : hasta;
        var ultimo = desde < hasta ? hasta : desde;
        dias.forEach(function (dia) {
            dia.classList.toggle('seleccionado', dia.dataset.fecha >= primero && dia.dataset.fecha <= ultimo);
        });
    }

    function quitarSeleccion() {
        dias.forEach(function (dia) {
            dia.classList.remove('seleccionado');
        });
    }

    // Junto al día: a su derecha si cabe; si no, a su izquierda, y sin salirse de la pantalla
    function colocarJuntoA(dia) {
        var caja = dia.getBoundingClientRect();
        var ancho = ventana.offsetWidth;
        var alto = ventana.offsetHeight;
        var izquierda = caja.right + 8;
        if (izquierda + ancho > window.innerWidth - 8) {
            izquierda = caja.left - ancho - 8;
        }
        izquierda = Math.max(8, Math.min(izquierda, window.innerWidth - ancho - 8));
        var arriba = Math.max(8, Math.min(caja.top, window.innerHeight - alto - 8));
        ventana.style.left = izquierda + 'px';
        ventana.style.top = arriba + 'px';
    }

    function comprobarFechas() {
        var mal = inicio.value && fin.value && fin.value < inicio.value;
        error.hidden = !mal;
        fin.setCustomValidity(mal ? error.textContent.trim() : '');
        return !mal;
    }

    function abrir(desde, hasta, junto) {
        formNueva.reset();
        inicio.value = desde < hasta ? desde : hasta;
        fin.value = desde < hasta ? hasta : desde;
        comprobarFechas();
        ventana.showModal();
        colocarJuntoA(junto);
        titulo.focus();
    }

    dias.forEach(function (dia) {
        dia.addEventListener('pointerdown', function (e) {
            // Solo el botón principal y en el hueco del día (las barras son enlaces a sus tareas)
            if (e.button !== 0 || e.target.closest('.calendario-barra')) {
                return;
            }
            e.preventDefault();
            seleccion = {desde: dia.dataset.fecha, hasta: dia.dataset.fecha, dia: dia};
            marcarSeleccion(seleccion.desde, seleccion.hasta);
            // Mientras se elige, el ratón pasa a través de las barras a los días de debajo
            tabla.classList.add('arrastrando-tarea');
        });
        dia.addEventListener('pointerenter', function () {
            if (seleccion) {
                seleccion.hasta = dia.dataset.fecha;
                seleccion.dia = dia;
                marcarSeleccion(seleccion.desde, seleccion.hasta);
            }
        });
        dia.addEventListener('keydown', function (e) {
            if (e.target === dia && (e.key === 'Enter' || e.key === ' ')) {
                e.preventDefault();
                marcarSeleccion(dia.dataset.fecha, dia.dataset.fecha);
                abrir(dia.dataset.fecha, dia.dataset.fecha, dia);
            }
        });
    });

    document.addEventListener('pointerup', function () {
        if (!seleccion) {
            return;
        }
        var elegida = seleccion;
        seleccion = null;
        tabla.classList.remove('arrastrando-tarea');
        abrir(elegida.desde, elegida.hasta, elegida.dia);
    });

    inicio.addEventListener('input', comprobarFechas);
    fin.addEventListener('input', comprobarFechas);
    formNueva.addEventListener('submit', function (e) {
        // Más opciones (formnovalidate) se envía siempre, para corregirlo en el formulario
        if (e.submitter && e.submitter.hasAttribute('formnovalidate')) {
            return;
        }
        if (!comprobarFechas()) {
            e.preventDefault();
            fin.focus();
        }
    });

    // Al pulsar fuera (en el fondo del diálogo, que es el propio <dialog>), se cierra
    ventana.addEventListener('click', function (e) {
        if (e.target === ventana) {
            ventana.close();
        }
    });
    ventana.addEventListener('close', quitarSeleccion);
})();
