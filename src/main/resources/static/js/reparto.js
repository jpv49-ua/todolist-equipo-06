// Tablero de reparto de un equipo (repartoEquipo.html).
// - Arrastrar una tarjeta a una columna o a un avatar de la tira la reasigna: se envía
//   #formReasignar a la URL de la tarjeta con el usuario de destino.
// - Mientras se arrastra cerca del borde derecho (o junto a «Sin asignar»), el tablero se desplaza solo.
// - Pulsar un avatar desplaza el tablero hasta la columna de ese miembro.
// - Tras reasignar se recupera la posición del tablero y el aviso con Deshacer se oculta solo.
// Sin JavaScript sigue funcionando el menú «Mover a…» de cada tarjeta (son formularios normales).
(function () {
    'use strict';

    var tablero = document.getElementById('tableroReparto');
    if (!tablero) {
        return;
    }
    var contenedor = tablero.parentElement;
    var form = document.getElementById('formReasignar');
    var CLAVE = 'reparto-desplazamiento:' + location.pathname;
    var arrastrada = null;

    // Ancho de la columna fija «Sin asignar» (solo es fija en escritorio)
    function anchoFija() {
        var fija = tablero.querySelector('.columna-sin-asignar');
        return fija && getComputedStyle(fija).position === 'sticky' ? fija.offsetWidth : 0;
    }

    function guardarDesplazamiento() {
        try {
            sessionStorage.setItem(CLAVE, String(tablero.scrollLeft));
        } catch (e) { /* sin sessionStorage no se recuerda la posición */ }
    }

    function actualizarBordes() {
        contenedor.classList.toggle('puede-izquierda', tablero.scrollLeft > 0);
        contenedor.classList.toggle('puede-derecha',
            tablero.scrollLeft + tablero.clientWidth < tablero.scrollWidth - 1);
    }

    // Recupera la posición del tablero tras reasignar (la página se recarga)
    try {
        var guardado = sessionStorage.getItem(CLAVE);
        if (guardado !== null) {
            tablero.scrollLeft = Number(guardado);
            sessionStorage.removeItem(CLAVE);
        }
    } catch (e) { /* nada */ }
    actualizarBordes();
    tablero.addEventListener('scroll', actualizarBordes, { passive: true });
    window.addEventListener('resize', actualizarBordes);

    // Los formularios del menú «Mover a…» y de Deshacer también recargan la página
    document.addEventListener('submit', function (e) {
        if (e.target.method === 'post') {
            guardarDesplazamiento();
        }
    });

    function reasignar(tarjeta, usuarioId) {
        var columna = tarjeta.closest('.columna-reparto');
        var origen = columna.dataset.usuarioId || '';
        // Desde la columna de un @usuario de GitHub que no es del equipo: se le quita a él
        var origenGitHub = columna.dataset.githubLogin || '';
        if (origen === usuarioId && !origenGitHub) {
            return;
        }
        form.elements.desdeGitHub.value = origenGitHub;
        form.action = tarjeta.dataset.url;
        form.elements.usuarioId.value = usuarioId;
        // Desde qué columna: solo cambia ese responsable, los demás se quedan
        form.elements.desde.value = origen;
        guardarDesplazamiento();
        form.submit();
    }

    // --- Desplazamiento automático al arrastrar cerca de los bordes ---
    var velocidad = 0;
    var animacion = null;
    var MARGEN = 80;
    var MAXIMA = 18;

    function paso() {
        if (!velocidad || !arrastrada) {
            animacion = null;
            return;
        }
        tablero.scrollLeft += velocidad;
        animacion = requestAnimationFrame(paso);
    }

    tablero.addEventListener('dragover', function (e) {
        if (!arrastrada) {
            return;
        }
        var r = tablero.getBoundingClientRect();
        var izquierda = r.left + anchoFija();
        if (e.clientX > r.right - MARGEN) {
            velocidad = Math.ceil((e.clientX - (r.right - MARGEN)) / MARGEN * MAXIMA);
        } else if (e.clientX > izquierda && e.clientX < izquierda + MARGEN) {
            velocidad = -Math.ceil((izquierda + MARGEN - e.clientX) / MARGEN * MAXIMA);
        } else {
            velocidad = 0;
        }
        if (velocidad && !animacion) {
            animacion = requestAnimationFrame(paso);
        }
    });

    document.addEventListener('dragover', function (e) {
        if (!tablero.contains(e.target)) {
            velocidad = 0;
        }
    });

    // --- Arrastrar y soltar ---
    function limpiar() {
        if (arrastrada) {
            arrastrada.classList.remove('arrastrando');
        }
        arrastrada = null;
        velocidad = 0;
        contenedor.classList.remove('arrastrando');
        document.querySelectorAll('.sobre').forEach(function (el) {
            el.classList.remove('sobre');
        });
    }

    tablero.querySelectorAll('.tarjeta-reparto').forEach(function (tarjeta) {
        tarjeta.addEventListener('dragstart', function (e) {
            arrastrada = tarjeta;
            e.dataTransfer.effectAllowed = 'move';
            e.dataTransfer.setData('text/plain', tarjeta.dataset.url);
            // Después de que el navegador haga la imagen que se arrastra
            setTimeout(function () {
                if (arrastrada === tarjeta) {
                    tarjeta.classList.add('arrastrando');
                    contenedor.classList.add('arrastrando');
                }
            }, 0);
        });
        tarjeta.addEventListener('dragend', limpiar);
    });

    // Las columnas de los @usuario de GitHub que no son del equipo no reciben tareas
    document.querySelectorAll('.columna-reparto:not(.columna-ajena), .avatar-destino').forEach(function (destino) {
        destino.addEventListener('dragover', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault();
            e.dataTransfer.dropEffect = 'move';
            destino.classList.add('sobre');
        });
        destino.addEventListener('dragleave', function (e) {
            if (!destino.contains(e.relatedTarget)) {
                destino.classList.remove('sobre');
            }
        });
        destino.addEventListener('drop', function (e) {
            e.preventDefault();
            var tarjeta = arrastrada;
            limpiar();
            if (tarjeta) {
                reasignar(tarjeta, destino.dataset.usuarioId || '');
            }
        });
    });

    // --- Pulsar un avatar lleva a la columna de ese miembro ---
    document.querySelectorAll('.avatar-destino').forEach(function (avatar) {
        avatar.addEventListener('click', function () {
            var columna = tablero.querySelector('.columna-reparto[data-usuario-id="' + avatar.dataset.usuarioId + '"]');
            if (!columna) {
                return;
            }
            var hueco = anchoFija() ? anchoFija() + 12 : 12;
            tablero.scrollTo({ left: columna.offsetLeft - hueco, behavior: 'smooth' });
            columna.classList.add('resaltada');
            setTimeout(function () {
                columna.classList.remove('resaltada');
            }, 1200);
        });
    });

    // --- Aviso con Deshacer: se cierra con la X o solo a los 10 segundos ---
    var aviso = document.querySelector('.aviso-reparto');
    if (aviso) {
        aviso.querySelector('.btn-close').addEventListener('click', function () {
            aviso.remove();
        });
        setTimeout(function () {
            aviso.classList.add('oculto');
        }, 10000);
    }
})();
