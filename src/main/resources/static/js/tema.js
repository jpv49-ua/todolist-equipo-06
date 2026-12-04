// Botón de modo claro/oscuro: alterna el atributo data-bs-theme de <html>
// (Bootstrap 5.3 cambia sus colores con él) y guarda la elección en el navegador.
(function () {
    var boton = document.getElementById('boton-tema');
    if (!boton) {
        return;
    }
    var html = document.documentElement;

    function actualizarEtiqueta() {
        var texto = html.getAttribute('data-bs-theme') === 'dark' ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro';
        boton.setAttribute('aria-label', texto);
        boton.setAttribute('title', texto);
    }

    boton.addEventListener('click', function () {
        var oscuro = html.getAttribute('data-bs-theme') !== 'dark';
        html.setAttribute('data-bs-theme', oscuro ? 'dark' : 'light');
        try {
            localStorage.setItem('tema', oscuro ? 'oscuro' : 'claro');
        } catch (e) {
            // Sin localStorage el cambio solo dura hasta recargar la página
        }
        actualizarEtiqueta();
    });

    actualizarEtiqueta();
})();
