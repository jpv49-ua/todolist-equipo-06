// Cambiar el título de una tarea en la propia lista (Mis tareas, Estados y Reparto), sin el
// formulario Editar. Cada fila o tarjeta lleva data-url-titulo con la ruta que lo guarda.
// - Se empieza con el lápiz de la fila (Mis tareas), con «Cambiar título» del menú «…» de la
//   tarjeta (Estados y Reparto) o con F2 teniendo el foco en el título.
// - Enter o salir del campo guarda; Esc lo deja como estaba. Si no se puede guardar (vacío,
//   demasiado largo), el campo sigue abierto con el motivo debajo.
// - Al guardar sale un aviso con Deshacer, que vuelve a poner el título de antes.
(function () {
    var SELECTOR_ENLACE = '.tarea-titulo, .tarjeta-reparto-titulo';

    function contenedor(elemento) {
        return elemento.closest('[data-url-titulo]');
    }

    function enviar(url, titulo) {
        var datos = new URLSearchParams();
        datos.append('titulo', titulo);
        return fetch(url, {
            method: 'POST',
            headers: {'X-Requested-With': 'fetch'},
            body: datos
        }).then(function (respuesta) {
            return respuesta.text().then(function (texto) {
                if (!respuesta.ok) {
                    throw new Error(texto || window.texto('js.titulo.error'));
                }
                return texto;
            });
        });
    }

    // Pone el título en el enlace y en las etiquetas para lector de pantalla que lo citan: entre
    // «…» en español y entre “…” en inglés
    var COMILLAS = [['«', '»'], ['“', '”']];
    function ponerTitulo(caja, enlace, anterior, nuevo) {
        enlace.textContent = nuevo;
        caja.querySelectorAll('[aria-label]').forEach(function (el) {
            var etiqueta = el.getAttribute('aria-label');
            COMILLAS.forEach(function (par) {
                etiqueta = etiqueta.split(par[0] + anterior + par[1]).join(par[0] + nuevo + par[1]);
            });
            el.setAttribute('aria-label', etiqueta);
        });
    }

    function avisoDeshacer(caja, enlace, anterior, nuevo) {
        document.querySelectorAll('.aviso-reparto').forEach(function (a) {
            a.remove();
        });
        var aviso = document.createElement('div');
        aviso.className = 'aviso-reparto aviso-titulo';
        aviso.setAttribute('role', 'status');
        var texto = document.createElement('span');
        texto.textContent = window.texto('js.titulo.cambiado', nuevo);
        var deshacer = document.createElement('button');
        deshacer.type = 'button';
        deshacer.className = 'aviso-reparto-deshacer';
        deshacer.textContent = window.texto('js.deshacer');
        var cerrar = document.createElement('button');
        cerrar.type = 'button';
        cerrar.className = 'btn-close btn-close-white';
        cerrar.setAttribute('aria-label', window.texto('js.cerrarAviso'));
        aviso.append(texto, deshacer, cerrar);
        document.body.appendChild(aviso);

        // Se cierra solo a los 5 s, pero no mientras el ratón o el foco están en él
        var temporizador;
        function programarCierre(ms) {
            clearTimeout(temporizador);
            temporizador = setTimeout(function () {
                aviso.remove();
            }, ms);
        }
        programarCierre(5000);
        ['mouseenter', 'focusin'].forEach(function (tipo) {
            aviso.addEventListener(tipo, function () {
                clearTimeout(temporizador);
            });
        });
        ['mouseleave', 'focusout'].forEach(function (tipo) {
            aviso.addEventListener(tipo, function () {
                if (!aviso.matches(':hover') && !aviso.contains(document.activeElement)) {
                    programarCierre(3000);
                }
            });
        });
        cerrar.addEventListener('click', function () {
            clearTimeout(temporizador);
            aviso.remove();
        });
        deshacer.addEventListener('click', function () {
            clearTimeout(temporizador);
            deshacer.disabled = true;
            enviar(caja.dataset.urlTitulo, anterior).then(function (guardado) {
                ponerTitulo(caja, enlace, nuevo, guardado);
                texto.textContent = window.texto('js.titulo.comoAntes');
                deshacer.remove();
                programarCierre(3000);
            }).catch(function (error) {
                texto.textContent = error.message;
                deshacer.disabled = false;
            });
        });
    }

    function editar(caja) {
        var enlace = caja.querySelector(SELECTOR_ENLACE);
        if (!enlace || caja.querySelector('.campo-titulo')) {
            return;
        }
        var anterior = enlace.textContent.trim();
        var arrastrable = caja.getAttribute('draggable');

        var campo = document.createElement('input');
        campo.type = 'text';
        campo.className = 'form-control form-control-sm campo-titulo';
        campo.maxLength = 255;
        campo.value = anterior;
        campo.setAttribute('aria-label', window.texto('js.titulo.campo'));
        var error = document.createElement('div');
        error.className = 'error-titulo';
        error.setAttribute('role', 'alert');
        error.id = 'errorTitulo' + Date.now();
        campo.setAttribute('aria-describedby', error.id);

        // Mientras se escribe, la tarjeta no se arrastra (así se puede seleccionar el texto)
        if (arrastrable !== null) {
            caja.setAttribute('draggable', 'false');
        }
        enlace.hidden = true;
        enlace.after(campo, error);
        campo.focus();
        campo.select();

        var terminado = false;
        var guardando = false;

        function cerrar() {
            terminado = true;
            campo.remove();
            error.remove();
            enlace.hidden = false;
            if (arrastrable !== null) {
                caja.setAttribute('draggable', arrastrable);
            }
        }

        function guardar() {
            if (terminado || guardando) {
                return;
            }
            var nuevo = campo.value.trim();
            if (nuevo === anterior) {
                cerrar();
                return;
            }
            guardando = true;
            campo.readOnly = true;
            enviar(caja.dataset.urlTitulo, nuevo).then(function (guardado) {
                cerrar();
                ponerTitulo(caja, enlace, anterior, guardado);
                avisoDeshacer(caja, enlace, anterior, guardado);
            }).catch(function (e) {
                guardando = false;
                campo.readOnly = false;
                campo.classList.add('is-invalid');
                error.textContent = e.message;
                campo.focus();
            });
        }

        campo.addEventListener('keydown', function (evento) {
            if (evento.key === 'Enter') {
                evento.preventDefault();
                guardar();
            } else if (evento.key === 'Escape') {
                // Que no cierre también el menú o el modal en el que esté
                evento.preventDefault();
                evento.stopPropagation();
                cerrar();
                enlace.focus();
            }
        });
        campo.addEventListener('input', function () {
            campo.classList.remove('is-invalid');
            error.textContent = '';
        });
        campo.addEventListener('blur', function () {
            // Si hay un error a la vista, salir del campo no lo cierra ni lo vuelve a enviar
            if (!campo.classList.contains('is-invalid')) {
                guardar();
            }
        });
        // Que el clic dentro del campo no lo tome la tarjeta (arrastrar, abrir)
        campo.addEventListener('click', function (evento) {
            evento.stopPropagation();
        });
    }

    document.addEventListener('click', function (evento) {
        var boton = evento.target.closest('.boton-cambiar-titulo');
        if (!boton) {
            return;
        }
        var caja = contenedor(boton);
        if (caja) {
            evento.preventDefault();
            // El menú «…» se cierra solo al hacer clic en una opción; se edita cuando ya lo ha hecho
            setTimeout(function () {
                editar(caja);
            }, 0);
        }
    });

    document.addEventListener('keydown', function (evento) {
        if (evento.key !== 'F2' || evento.ctrlKey || evento.metaKey || evento.altKey) {
            return;
        }
        var enlace = document.activeElement && document.activeElement.closest
            ? document.activeElement.closest(SELECTOR_ENLACE) : null;
        var caja = enlace && contenedor(enlace);
        if (caja) {
            evento.preventDefault();
            editar(caja);
        }
    });
})();
