// Vista de estados del equipo: kanban por estado (estadosEquipo.html).
// - Arrastrar una tarjeta a otra columna, o a otro sitio de la suya, cambia su estado y su orden:
//   se envía #formMover a la URL de la tarjeta con el estado de la columna de destino y la tarjeta
//   que queda justo delante (vacío si va la primera). Una línea marca dónde caerá.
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
            quitarMarca();
            tablero.querySelectorAll('.sobre').forEach(function (el) {
                el.classList.remove('sobre');
            });
            arrastrada = null;
        });
    });

    var marca = document.createElement('div');
    marca.className = 'marca-soltar';

    // La tarjeta de la columna que queda justo delante del puntero (null: al principio)
    function anteriorA(columna, y) {
        var anterior = null;
        columna.querySelectorAll('.tarjeta-reparto').forEach(function (t) {
            if (t === arrastrada) {
                return;
            }
            var caja = t.getBoundingClientRect();
            if (y > caja.top + caja.height / 2) {
                anterior = t;
            }
        });
        return anterior;
    }

    function quitarMarca() {
        if (marca.parentNode) {
            marca.parentNode.removeChild(marca);
        }
    }

    tablero.querySelectorAll('.columna-estado').forEach(function (columna) {
        columna.addEventListener('dragover', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault();
            e.dataTransfer.dropEffect = 'move';
            columna.classList.add('sobre');
            var anterior = anteriorA(columna, e.clientY);
            var siguiente = anterior ? anterior.nextElementSibling
                : columna.querySelector('.tarjeta-reparto, .columna-reparto-vacia');
            if (siguiente === marca) {
                return;
            }
            columna.insertBefore(marca, siguiente);
        });
        columna.addEventListener('dragleave', function (e) {
            if (!columna.contains(e.relatedTarget)) {
                columna.classList.remove('sobre');
                quitarMarca();
            }
        });
        columna.addEventListener('drop', function (e) {
            e.preventDefault();
            columna.classList.remove('sobre');
            if (!arrastrada) {
                return;
            }
            quitarMarca();
            var anterior = anteriorA(columna, e.clientY);
            var origen = arrastrada.closest('.columna-estado');
            // Soltada donde ya estaba: no cambia nada
            var previa = arrastrada.previousElementSibling;
            if (origen === columna && (anterior ? previa === anterior : !previa || !previa.classList.contains('tarjeta-reparto'))) {
                return;
            }
            form.action = arrastrada.dataset.url;
            form.elements.estado.value = columna.dataset.estado;
            form.elements.despuesDe.value = anterior ? anterior.dataset.id : '';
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
