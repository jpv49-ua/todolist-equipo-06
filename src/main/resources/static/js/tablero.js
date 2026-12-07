// Tablero del equipo por estado (tableroEquipo.html).
// - Arrastrar una tarjeta a otra columna cambia su estado: se envía #formMover a la URL de la
//   tarjeta con el estado de la columna de destino.
// - El aviso con Deshacer se cierra con su botón.
// Sin JavaScript sigue funcionando el menú «Mover a…» de cada tarjeta (son formularios normales).
(function () {
    'use strict';

    var tablero = document.getElementById('tableroEstados');
    if (!tablero) {
        return;
    }
    var form = document.getElementById('formMover');
    var arrastrada = null;

    tablero.querySelectorAll('.tarjeta-reparto').forEach(function (tarjeta) {
        tarjeta.addEventListener('dragstart', function (e) {
            arrastrada = tarjeta;
            tarjeta.classList.add('arrastrando');
            e.dataTransfer.effectAllowed = 'move';
            e.dataTransfer.setData('text/plain', tarjeta.dataset.url);
        });
        tarjeta.addEventListener('dragend', function () {
            tarjeta.classList.remove('arrastrando');
            tablero.querySelectorAll('.sobre').forEach(function (el) {
                el.classList.remove('sobre');
            });
            arrastrada = null;
        });
    });

    tablero.querySelectorAll('.columna-tablero').forEach(function (columna) {
        columna.addEventListener('dragover', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault();
            e.dataTransfer.dropEffect = 'move';
            columna.classList.add('sobre');
        });
        columna.addEventListener('dragleave', function (e) {
            if (!columna.contains(e.relatedTarget)) {
                columna.classList.remove('sobre');
            }
        });
        columna.addEventListener('drop', function (e) {
            e.preventDefault();
            columna.classList.remove('sobre');
            if (!arrastrada) {
                return;
            }
            var origen = arrastrada.closest('.columna-tablero').dataset.estado;
            if (origen === columna.dataset.estado) {
                return;
            }
            form.action = arrastrada.dataset.url;
            form.elements.estado.value = columna.dataset.estado;
            form.submit();
        });
    });

    var aviso = document.querySelector('.aviso-reparto');
    if (aviso) {
        aviso.querySelector('.btn-close').addEventListener('click', function () {
            aviso.remove();
        });
    }
})();
