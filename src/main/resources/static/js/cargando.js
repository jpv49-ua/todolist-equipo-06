// Indicador de carga en los botones: al enviar un formulario, el botón pulsado muestra un spinner
// y se deshabilita hasta que llega la página nueva. Así se ve qué acción está en marcha y no se
// envía dos veces.
// - Se escucha en fase de burbuja para ir después de la confirmación (data-confirmar, en
//   interfaz.js): si el envío se ha cancelado, no se toca el botón.
// - Los formularios con data-sin-cargando se dejan como están.
// - Los envíos con form.submit() (selector de estado, atajo de deshacer) no lanzan el evento
//   submit, así que no muestran spinner.
// - marcarCargando(boton, true|false) sirve para las acciones con fetch, que no envían formulario.
(function () {
    var SPINNER = '<span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>';

    function marcarCargando(boton, cargando) {
        if (!boton) {
            return;
        }
        if (cargando) {
            if (boton.dataset.cargando) {
                return;
            }
            boton.dataset.cargando = 'true';
            boton.dataset.htmlOriginal = boton.innerHTML;
            if (boton.textContent.trim()) {
                boton.insertAdjacentHTML('afterbegin', SPINNER);
            } else {
                // Botón con solo un icono: el spinner ocupa su lugar
                boton.innerHTML = SPINNER.replace(' me-1', '');
            }
            boton.setAttribute('aria-busy', 'true');
            boton.disabled = true;
        } else {
            if (!boton.dataset.cargando) {
                return;
            }
            boton.innerHTML = boton.dataset.htmlOriginal;
            delete boton.dataset.htmlOriginal;
            delete boton.dataset.cargando;
            boton.removeAttribute('aria-busy');
            boton.disabled = false;
        }
    }

    window.marcarCargando = marcarCargando;

    document.addEventListener('submit', function (evento) {
        var formulario = evento.target;
        if (evento.defaultPrevented || formulario.hasAttribute('data-sin-cargando')) {
            return;
        }
        var boton = evento.submitter || formulario.querySelector('[type=submit]');
        if (!boton || boton.tagName !== 'BUTTON') {
            return;
        }
        // Un botón deshabilitado no envía su name/value: se copia a un campo oculto
        if (boton.name) {
            var campo = document.createElement('input');
            campo.type = 'hidden';
            campo.name = boton.name;
            campo.value = boton.value;
            campo.dataset.copiaBoton = 'true';
            formulario.appendChild(campo);
        }
        marcarCargando(boton, true);
    });

    // Al volver con «atrás», el navegador puede mostrar la página tal y como se dejó:
    // se devuelven los botones a su estado normal
    window.addEventListener('pageshow', function (evento) {
        if (!evento.persisted) {
            return;
        }
        document.querySelectorAll('[data-cargando]').forEach(function (boton) {
            marcarCargando(boton, false);
        });
        document.querySelectorAll('input[data-copia-boton]').forEach(function (campo) {
            campo.remove();
        });
    });
})();
