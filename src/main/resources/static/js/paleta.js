// Paleta para buscar en toda la app (#modalPaleta, en fragments :: menu). Se abre con Ctrl+K / ⌘+K
// (también escribiendo en un campo) o con el botón «Buscar…» del menú. Mientras se escribe pide los
// resultados a /buscar.json (150 ms después de la última tecla) y los pinta como opciones de un
// listbox: ↑/↓ mueven la activa (aria-activedescendant), Enter la abre y Esc cierra. Con el ratón o
// el dedo, un clic. Sin sesión no hay paleta y no hace nada.
(function () {
    var modal = document.getElementById('modalPaleta');
    if (!modal || !window.bootstrap) {
        return;
    }
    // Viene dentro del menú: al final del body, para que la ventana no quede dentro de él
    document.body.appendChild(modal);

    var campo = document.getElementById('paletaCampo');
    var lista = document.getElementById('paletaResultados');
    var vacio = modal.querySelector('.paleta-vacio');
    var ventana = bootstrap.Modal.getOrCreateInstance(modal);
    var activa = -1;
    var espera = null;
    var peticion = 0;

    var ICONOS = {
        pagina: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4"/>',
        equipo: '<circle cx="9" cy="8.5" r="3"/><path d="M3.5 19c.6-3.2 2.8-5 5.5-5s4.9 1.8 5.5 5"/><circle cx="16.5" cy="9.5" r="2.4"/><path d="M16 14.2c2.4-.2 4 1.4 4.5 4"/>',
        tarea: '<rect x="4" y="4" width="16" height="16" rx="3"/><path d="M8.5 12l2.5 2.5 4.5-5"/>'
    };

    function opciones() {
        return lista.querySelectorAll('[role="option"]');
    }

    function marca(indice) {
        var todas = opciones();
        if (todas.length === 0) {
            activa = -1;
            campo.removeAttribute('aria-activedescendant');
            return;
        }
        activa = (indice + todas.length) % todas.length;
        todas.forEach(function (opcion, i) {
            opcion.setAttribute('aria-selected', i === activa ? 'true' : 'false');
        });
        campo.setAttribute('aria-activedescendant', todas[activa].id);
        todas[activa].scrollIntoView({block: 'nearest'});
    }

    function pinta(resultados) {
        lista.textContent = '';
        resultados.forEach(function (r, i) {
            var opcion = document.createElement('li');
            opcion.id = 'paleta-opcion-' + i;
            opcion.className = 'paleta-opcion';
            opcion.setAttribute('role', 'option');
            opcion.dataset.url = r.url;
            var icono = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            icono.setAttribute('viewBox', '0 0 24 24');
            icono.setAttribute('aria-hidden', 'true');
            icono.setAttribute('class', 'paleta-icono');
            icono.innerHTML = ICONOS[r.tipo] || ICONOS.pagina;
            var titulo = document.createElement('span');
            titulo.className = 'paleta-titulo';
            titulo.textContent = r.titulo;
            var detalle = document.createElement('span');
            detalle.className = 'paleta-detalle';
            detalle.textContent = r.detalle;
            opcion.append(icono, titulo, detalle);
            lista.appendChild(opcion);
        });
        vacio.hidden = resultados.length > 0;
        marca(0);
    }

    function busca() {
        var numero = ++peticion;
        fetch('/buscar.json?q=' + encodeURIComponent(campo.value), {headers: {'Accept': 'application/json'}})
            .then(function (respuesta) {
                if (!respuesta.ok) {
                    throw new Error(respuesta.status);
                }
                return respuesta.json();
            })
            .then(function (resultados) {
                // Si se ha seguido escribiendo, esta respuesta ya no vale
                if (numero === peticion) {
                    pinta(resultados);
                }
            })
            .catch(function () {
                if (numero === peticion) {
                    pinta([]);
                }
            });
    }

    function abre(opcion) {
        if (opcion) {
            ventana.hide();
            window.location.assign(opcion.dataset.url);
        }
    }

    campo.addEventListener('input', function () {
        clearTimeout(espera);
        espera = setTimeout(busca, 150);
    });

    campo.addEventListener('keydown', function (evento) {
        if (evento.key === 'ArrowDown') {
            evento.preventDefault();
            marca(activa + 1);
        } else if (evento.key === 'ArrowUp') {
            evento.preventDefault();
            marca(activa - 1);
        } else if (evento.key === 'Enter') {
            evento.preventDefault();
            abre(opciones()[activa]);
        }
    });

    lista.addEventListener('click', function (evento) {
        abre(evento.target.closest('[role="option"]'));
    });

    lista.addEventListener('mousemove', function (evento) {
        var opcion = evento.target.closest('[role="option"]');
        if (opcion) {
            marca(Array.prototype.indexOf.call(opciones(), opcion));
        }
    });

    // Al abrirla, el cursor en el campo y, sin texto, las páginas
    modal.addEventListener('shown.bs.modal', function () {
        campo.focus();
        campo.select();
        busca();
    });

    // Ctrl+K / ⌘+K, aunque se esté escribiendo en un campo; con la paleta abierta, la cierra
    document.addEventListener('keydown', function (evento) {
        if ((evento.ctrlKey || evento.metaKey) && !evento.altKey && !evento.shiftKey
                && (evento.key === 'k' || evento.key === 'K')) {
            evento.preventDefault();
            if (modal.classList.contains('show')) {
                ventana.hide();
                return;
            }
            var abierta = document.querySelector('.modal.show');
            if (abierta) {
                bootstrap.Modal.getOrCreateInstance(abierta).hide();
            }
            ventana.show();
        }
    });
})();
