// Deshacer el borrado de tareas en el listado personal y en el detalle del equipo, y las demás
// acciones en lote de Mis tareas (destacar, marcar hechas, prioridad, categoría).
// - Ctrl+Z (⌘+Z en Mac) envía el formulario #formDeshacerBorrado, que solo está en la página
//   cuando hay tareas borradas que recuperar. Si el foco está en un campo de texto, el atajo
//   se deja al navegador para deshacer lo escrito.
// - El aviso con Deshacer se cierra con la X o solo a los 10 segundos; el atajo sigue funcionando.
(function () {
    var esMac = /Mac|iPhone|iPad/.test(navigator.platform || navigator.userAgent);

    document.querySelectorAll('.atajo-deshacer').forEach(function (tecla) {
        tecla.textContent = esMac ? '⌘Z' : 'Ctrl+Z';
    });

    // Solo los campos donde se escribe: en una casilla (las de la selección en lote), un botón o
    // un desplegable no hay texto que deshacer, así que ahí el atajo sí deshace la acción
    var TIPOS_TEXTO = ['text', 'search', 'email', 'password', 'url', 'tel', 'number', 'date'];
    function escribiendo(elemento) {
        if (!elemento) {
            return false;
        }
        var etiqueta = elemento.tagName;
        if (etiqueta === 'INPUT') {
            return TIPOS_TEXTO.indexOf((elemento.type || 'text').toLowerCase()) !== -1;
        }
        return etiqueta === 'TEXTAREA' || elemento.isContentEditable;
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
