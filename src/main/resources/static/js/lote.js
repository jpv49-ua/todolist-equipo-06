// Acciones en lote de Mis tareas.
// - Al marcar la casilla de alguna tarea aparece abajo la barra de acciones con cuántas hay
//   marcadas; sin ninguna marcada, desaparece.
// - La casilla de la cabecera (en escritorio) y «Seleccionar todas» del menú Más marcan todas;
//   la de la cabecera se ve a medias si solo hay algunas.
// - La X de la barra o Esc quitan la selección.
(function () {
    var barra = document.querySelector('.barra-lote');
    if (!barra) {
        return;
    }
    var contador = barra.querySelector('.barra-lote-contador');
    var todas = document.getElementById('loteTodas');
    var casillas = Array.prototype.slice.call(document.querySelectorAll('.casilla-lote'));

    function actualiza() {
        var marcadas = casillas.filter(function (c) { return c.checked; }).length;
        barra.hidden = marcadas === 0;
        document.body.classList.toggle('con-barra-lote', marcadas > 0);
        contador.textContent = marcadas === 1 ? window.texto('js.lote.una') : window.texto('js.lote.varias', marcadas);
        if (todas) {
            todas.checked = marcadas > 0 && marcadas === casillas.length;
            todas.indeterminate = marcadas > 0 && marcadas < casillas.length;
        }
        casillas.forEach(function (c) {
            c.closest('tr').classList.toggle('fila-seleccionada', c.checked);
        });
    }

    function marcaTodas(valor) {
        casillas.forEach(function (c) { c.checked = valor; });
        actualiza();
    }

    casillas.forEach(function (c) { c.addEventListener('change', actualiza); });
    if (todas) {
        todas.addEventListener('change', function () { marcaTodas(todas.checked); });
    }
    barra.querySelector('[data-lote-todas]').addEventListener('click', function () { marcaTodas(true); });
    barra.querySelector('[data-lote-cancelar]').addEventListener('click', function () { marcaTodas(false); });

    document.addEventListener('keydown', function (evento) {
        // Con un desplegable o una ventana abiertos, Esc los cierra a ellos
        if (evento.key !== 'Escape' || barra.hidden || document.querySelector('.modal.show, .barra-lote .dropdown-menu.show')) {
            return;
        }
        marcaTodas(false);
    });

    // Al volver con el botón Atrás el navegador puede recordar las casillas marcadas
    window.addEventListener('pageshow', actualiza);
    actualiza();
})();
