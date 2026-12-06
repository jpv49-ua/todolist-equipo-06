// Deshacer el borrado de tareas en el listado personal y en el detalle del equipo.
// - Ctrl+Z (⌘+Z en Mac) envía el formulario #formDeshacerBorrado, que solo está en la página
//   cuando hay tareas borradas que recuperar. Si el foco está en un campo de texto, el atajo
//   se deja al navegador para deshacer lo escrito.
// - El aviso con Deshacer se cierra con la X o solo a los 10 segundos; el atajo sigue funcionando.
(function () {
    var esMac = /Mac|iPhone|iPad/.test(navigator.platform || navigator.userAgent);

    document.querySelectorAll('.atajo-deshacer').forEach(function (tecla) {
        tecla.textContent = esMac ? '⌘Z' : 'Ctrl+Z';
    });

    function escribiendo(elemento) {
        if (!elemento) {
            return false;
        }
        var etiqueta = elemento.tagName;
        return etiqueta === 'INPUT' || etiqueta === 'TEXTAREA' || etiqueta === 'SELECT' || elemento.isContentEditable;
    }

    var enviado = false;
    document.addEventListener('keydown', function (evento) {
        var modificador = esMac ? evento.metaKey : evento.ctrlKey;
        if (!modificador || evento.shiftKey || evento.altKey || evento.key.toLowerCase() !== 'z') {
            return;
        }
        var formulario = document.getElementById('formDeshacerBorrado');
        if (!formulario || escribiendo(document.activeElement)) {
            return;
        }
        evento.preventDefault();
        // Evita enviar dos veces si se mantiene pulsado el atajo mientras carga la página
        if (!enviado) {
            enviado = true;
            formulario.submit();
        }
    });

    var aviso = document.querySelector('.aviso-deshacer');
    if (aviso) {
        aviso.querySelector('.btn-close').addEventListener('click', function () {
            aviso.remove();
        });
        setTimeout(function () {
            aviso.classList.add('oculto');
        }, 10000);
    }
})();
