// Subtareas: en el detalle de una tarea, al marcar una casilla «- [ ]» de la descripción la guarda
// (POST {data-url-subtareas}/{n}, con X-Requested-With para que responda 204) y actualiza la barra
// de progreso. Si no se puede guardar, la casilla vuelve a como estaba y sale un aviso. Si el
// servidor redirige (p. ej. un equipo conectado a GitHub sin la cuenta vinculada), se va a esa
// página, que muestra el motivo.
(function () {
    function actualiza(contenedor) {
        var casillas = contenedor.querySelectorAll('.casilla-subtarea');
        var hechas = contenedor.querySelectorAll('.casilla-subtarea:checked').length;
        var progreso = document.querySelector('.progreso-subtareas');
        if (!progreso) {
            return;
        }
        progreso.classList.toggle('completo', hechas === casillas.length);
        progreso.querySelector('.progress').setAttribute('aria-valuenow', hechas);
        progreso.querySelector('.progress-bar').style.width = Math.floor(100 * hechas / casillas.length) + '%';
        progreso.querySelector('.progreso-subtareas-texto').textContent = hechas + ' de ' + casillas.length;
    }

    function avisa(contenedor, texto) {
        var aviso = contenedor.parentNode.querySelector('.error-subtareas');
        if (!aviso) {
            aviso = document.createElement('p');
            aviso.className = 'error-subtareas text-danger small mt-1';
            aviso.setAttribute('role', 'alert');
            contenedor.insertAdjacentElement('afterend', aviso);
        }
        aviso.textContent = texto;
    }

    document.querySelectorAll('[data-url-subtareas]').forEach(function (contenedor) {
        contenedor.addEventListener('change', function (evento) {
            var casilla = evento.target;
            if (!casilla.classList.contains('casilla-subtarea')) {
                return;
            }
            casilla.disabled = true;
            fetch(contenedor.dataset.urlSubtareas + '/' + casilla.dataset.indice, {
                method: 'POST',
                headers: {'X-Requested-With': 'fetch'},
                body: new URLSearchParams({hecha: casilla.checked})
            }).then(function (respuesta) {
                if (respuesta.redirected) {
                    window.location.assign(respuesta.url);
                    return;
                }
                if (!respuesta.ok) {
                    throw new Error(respuesta.status);
                }
                actualiza(contenedor);
            }).catch(function () {
                casilla.checked = !casilla.checked;
                avisa(contenedor, 'No se ha podido guardar la subtarea. Vuelve a intentarlo.');
            }).finally(function () {
                casilla.disabled = false;
            });
        });
    });
})();
