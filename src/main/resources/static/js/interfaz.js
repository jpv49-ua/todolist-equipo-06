// Ayudas de la interfaz, en todas las páginas (se carga desde fragments :: javascript)
(function () {

    // ---------- Ver la contraseña ----------
    // Junto a cada campo de contraseña, un botón con un ojo que la muestra u oculta mientras se
    // escribe. Se añade aquí y no en cada plantilla, así vale para el login, el registro,
    // Cambiar contraseña y las contraseñas de equipo. Iconos de Bootstrap Icons (licencia MIT).
    var OJO = '<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" fill="currentColor" viewBox="0 0 16 16" aria-hidden="true">'
        + '<path d="M16 8s-3-5.5-8-5.5S0 8 0 8s3 5.5 8 5.5S16 8 16 8M1.173 8a13 13 0 0 1 1.66-2.043C4.12 4.668 5.88 3.5 8 3.5s3.879 1.168 5.168 2.457A13 13 0 0 1 14.828 8q-.086.13-.195.288c-.335.48-.83 1.12-1.465 1.755C11.879 11.332 10.119 12.5 8 12.5s-3.879-1.168-5.168-2.457A13 13 0 0 1 1.172 8z"/>'
        + '<path d="M8 5.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5M4.5 8a3.5 3.5 0 1 1 7 0 3.5 3.5 0 0 1-7 0"/></svg>';
    var OJO_TACHADO = '<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" fill="currentColor" viewBox="0 0 16 16" aria-hidden="true">'
        + '<path d="M13.359 11.238C15.06 9.72 16 8 16 8s-3-5.5-8-5.5a7 7 0 0 0-2.79.588l.77.771A6 6 0 0 1 8 3.5c2.12 0 3.879 1.168 5.168 2.457A13 13 0 0 1 14.828 8q-.086.13-.195.288c-.335.48-.83 1.12-1.465 1.755q-.247.248-.517.486z"/>'
        + '<path d="M11.297 9.176a3.5 3.5 0 0 0-4.474-4.474l.823.823a2.5 2.5 0 0 1 2.829 2.829zm-2.943 1.299.822.822a3.5 3.5 0 0 1-4.474-4.474l.823.823a2.5 2.5 0 0 0 2.829 2.829"/>'
        + '<path d="M3.35 5.47q-.27.24-.518.487A13 13 0 0 0 1.172 8l.195.288c.335.48.83 1.12 1.465 1.755C4.121 11.332 5.881 12.5 8 12.5c.716 0 1.39-.133 2.02-.36l.77.772A7 7 0 0 1 8 13.5C3 13.5 0 8 0 8s.939-1.721 2.641-3.238l.708.709zm10.296 8.884-12-12 .708-.708 12 12z"/></svg>';

    function botonVerContrasena(campo) {
        var grupo = document.createElement('div');
        grupo.className = 'input-group';
        campo.parentNode.insertBefore(grupo, campo);
        grupo.appendChild(campo);

        var boton = document.createElement('button');
        boton.type = 'button';
        boton.className = 'btn btn-outline-secondary';
        grupo.appendChild(boton);

        function pinta(visible) {
            campo.type = visible ? 'text' : 'password';
            boton.innerHTML = visible ? OJO_TACHADO : OJO;
            var texto = visible ? window.texto('js.password.ocultar') : window.texto('js.password.mostrar');
            boton.setAttribute('aria-label', texto);
            boton.title = texto;
            boton.setAttribute('aria-pressed', visible ? 'true' : 'false');
        }
        pinta(false);
        boton.addEventListener('click', function () {
            pinta(campo.type === 'password');
            campo.focus();
        });
        // Al enviar, vuelve a ocultarla (el navegador no la guarda como texto visible)
        if (campo.form) {
            campo.form.addEventListener('submit', function () {
                campo.type = 'password';
            });
        }
    }

    document.querySelectorAll('input[type="password"]').forEach(botonVerContrasena);

    // ---------- Fecha de fin no antes de la de inicio ----------
    // En los formularios de tareas (fragments :: camposFechas), el selector de la fecha de fin no
    // deja elegir días anteriores a la de inicio (min). Si al cambiar el inicio la fecha de fin
    // queda antes, el navegador lo avisa al enviar (setCustomValidity). El servidor lo comprueba
    // igualmente.
    var inicio = document.getElementById('fechaInicio');
    var fin = document.getElementById('fechaFin');
    if (inicio && fin && fin.type === 'date') {
        var compruebaFechas = function () {
            fin.min = inicio.value || '';
            var mal = inicio.value && fin.value && fin.value < inicio.value;
            fin.setCustomValidity(mal ? window.texto('js.fechas.finAntes') : '');
        };
        inicio.addEventListener('change', compruebaFechas);
        fin.addEventListener('change', compruebaFechas);
        compruebaFechas();
    }

    // ---------- Aviso de cambios sin guardar ----------
    // Si en un formulario POST se ha escrito algo (un campo de texto, fecha, número o un textarea
    // con un valor distinto del inicial) y se sale de la página sin enviarlo, el navegador pregunta
    // antes («¿Salir del sitio?»). Al enviar el formulario no pregunta. Los desplegables, casillas y
    // botones no cuentan: muchos formularios de una sola acción se envían solos al cambiarlos.
    // Se excluye un formulario con data-sin-aviso (el login: no se pierde nada).
    var CAMPOS_ESCRITOS = 'textarea, input:not([type]), input[type="text"], input[type="email"], '
        + 'input[type="password"], input[type="date"], input[type="number"], input[type="url"]';
    var enviando = false;
    document.addEventListener('submit', function () {
        enviando = true;
    });
    function hayCambiosSinGuardar() {
        var formularios = document.querySelectorAll('form[method="post"]:not([data-sin-aviso])');
        for (var i = 0; i < formularios.length; i++) {
            var campos = formularios[i].querySelectorAll(CAMPOS_ESCRITOS);
            for (var j = 0; j < campos.length; j++) {
                if (!campos[j].disabled && !campos[j].readOnly && campos[j].value !== campos[j].defaultValue) {
                    return true;
                }
            }
        }
        return false;
    }
    window.addEventListener('beforeunload', function (evento) {
        if (!enviando && hayCambiosSinGuardar()) {
            evento.preventDefault();
            evento.returnValue = '';
        }
    });

    // ---------- Avisos flotantes que se cierran solos ----------
    // El aviso flotante de éxito («Tarea guardada»…, fragments :: javascript) se cierra a los
    // 5 segundos. Si el ratón o el foco están encima, se espera a que salgan, para dar tiempo a
    // leerlo. Los errores son alertas fijas en la página y no se cierran solos; el aviso de
    // Deshacer tiene su propio tiempo (deshacer.js).
    // La X lo cierra. Si el aviso aparece justo debajo del ratón (por ejemplo, donde estaba la barra
    // de acciones en lote al pulsar uno de sus botones), eso no cuenta como «ratón encima»: solo se
    // espera si el ratón sale y vuelve a entrar.
    var ESPERA_AVISO = 5000;
    // Si el ratón ya se ha movido por la página. El navegador lanza mouseenter antes que mousemove,
    // así que si el primer mouseenter de un aviso llega sin movimiento previo, el aviso apareció
    // debajo del ratón.
    var ratonMovido = false;
    document.addEventListener('mousemove', function () { ratonMovido = true; }, {passive: true});
    document.querySelectorAll('.aviso-flotante').forEach(function (aviso) {
        var encima = false;
        var debajoAlAparecer = null;
        var temporizador;
        function cierra() {
            clearTimeout(temporizador);
            if (window.bootstrap) {
                bootstrap.Alert.getOrCreateInstance(aviso).close();
            } else {
                aviso.remove();
            }
        }
        function programa() {
            clearTimeout(temporizador);
            temporizador = setTimeout(function () {
                if (!encima) {
                    cierra();
                }
            }, ESPERA_AVISO);
        }
        var boton = aviso.querySelector('[data-cerrar-aviso]');
        if (boton) {
            boton.addEventListener('click', cierra);
        }
        aviso.addEventListener('mouseenter', function () {
            if (debajoAlAparecer === null) {
                debajoAlAparecer = !ratonMovido;
            }
            if (debajoAlAparecer) {
                return;
            }
            encima = true;
            clearTimeout(temporizador);
        });
        aviso.addEventListener('mouseleave', function () {
            debajoAlAparecer = false;
            if (encima) {
                encima = false;
                programa();
            }
        });
        aviso.addEventListener('focusin', function () { encima = true; clearTimeout(temporizador); });
        aviso.addEventListener('focusout', function () { encima = false; programa(); });
        programa();
    });

    // ---------- Contador de caracteres ----------
    // Debajo de cada textarea con data-contador (las descripciones) se ve «123 / 10000», según su
    // maxlength. Pasado el 90 % se pinta de color de aviso. aria-live lo lee sin interrumpir.
    document.querySelectorAll('textarea[data-contador][maxlength]').forEach(function (campo) {
        var maximo = parseInt(campo.getAttribute('maxlength'), 10);
        var contador = document.createElement('div');
        contador.className = 'form-text contador-caracteres';
        contador.setAttribute('aria-live', 'polite');
        campo.insertAdjacentElement('afterend', contador);
        function actualiza() {
            var usados = campo.value.length;
            contador.textContent = usados + ' / ' + maximo;
            contador.classList.toggle('casi-lleno', usados >= maximo * 0.9);
        }
        campo.addEventListener('input', actualiza);
        actualiza();
    });

    // ---------- Vista previa del Markdown ----------
    // Encima de cada textarea con data-vista-previa (las descripciones) van las pestañas «Escribir»
    // y «Vista previa», como en GitHub. La vista previa pide al servidor el HTML del texto
    // (MarkdownController) y lo pinta con el mismo estilo que la descripción guardada.
    var siguienteVistaPrevia = 0;
    document.querySelectorAll('textarea[data-vista-previa]').forEach(function (campo) {
        siguienteVistaPrevia++;
        if (!campo.id) {
            campo.id = 'campoMarkdown' + siguienteVistaPrevia;
        }
        var pestanas = document.createElement('div');
        pestanas.className = 'pestanas-markdown';
        pestanas.setAttribute('role', 'tablist');
        pestanas.setAttribute('aria-label', window.texto('js.markdown.modo'));
        var escribir = crearPestana(window.texto('js.markdown.escribir'), campo.id, true);
        var vistaPrevia = document.createElement('div');
        vistaPrevia.id = campo.id + 'VistaPrevia';
        vistaPrevia.className = 'descripcion-tarea vista-previa-markdown';
        vistaPrevia.setAttribute('role', 'tabpanel');
        vistaPrevia.setAttribute('tabindex', '0');
        vistaPrevia.hidden = true;
        var ver = crearPestana(window.texto('js.markdown.vistaPrevia'), vistaPrevia.id, false);
        pestanas.append(escribir, ver);
        campo.insertAdjacentElement('beforebegin', pestanas);
        campo.insertAdjacentElement('afterend', vistaPrevia);
        vistaPrevia.setAttribute('aria-labelledby', ver.id);

        function crearPestana(texto, controla, activa) {
            var boton = document.createElement('button');
            boton.type = 'button';
            boton.id = controla + 'Pestana';
            boton.className = 'pestana-markdown';
            boton.textContent = texto;
            boton.setAttribute('role', 'tab');
            boton.setAttribute('aria-controls', controla);
            boton.setAttribute('aria-selected', activa ? 'true' : 'false');
            boton.tabIndex = activa ? 0 : -1;
            return boton;
        }

        function muestra(previa) {
            escribir.setAttribute('aria-selected', previa ? 'false' : 'true');
            ver.setAttribute('aria-selected', previa ? 'true' : 'false');
            escribir.tabIndex = previa ? -1 : 0;
            ver.tabIndex = previa ? 0 : -1;
            if (previa) {
                vistaPrevia.style.minHeight = campo.offsetHeight + 'px';
                campo.hidden = true;
                vistaPrevia.hidden = false;
                pinta();
            } else {
                vistaPrevia.hidden = true;
                campo.hidden = false;
            }
        }

        // Un párrafo con un aviso en lugar de la vista previa (con textContent: el texto no es HTML)
        function avisoVistaPrevia(clase, mensaje) {
            var parrafo = document.createElement('p');
            parrafo.className = clase;
            parrafo.textContent = mensaje;
            vistaPrevia.replaceChildren(parrafo);
        }

        function pinta() {
            if (!campo.value.trim()) {
                avisoVistaPrevia('text-body-secondary', window.texto('js.markdown.nada'));
                return;
            }
            avisoVistaPrevia('text-body-secondary', window.texto('js.markdown.cargando'));
            fetch('/markdown/vista-previa', {
                method: 'POST',
                headers: {'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'},
                body: new URLSearchParams({texto: campo.value})
            }).then(function (respuesta) {
                if (!respuesta.ok) {
                    throw new Error(respuesta.status);
                }
                return respuesta.text();
            }).then(function (html) {
                // El servidor escapa el HTML que traiga el texto (ver Markdown.java)
                vistaPrevia.innerHTML = html;
            }).catch(function () {
                avisoVistaPrevia('text-danger', window.texto('js.markdown.error'));
            });
        }

        escribir.addEventListener('click', function () {
            muestra(false);
            campo.focus();
        });
        ver.addEventListener('click', function () { muestra(true); });
        // Flechas izquierda y derecha entre las dos pestañas, como en cualquier lista de pestañas
        pestanas.addEventListener('keydown', function (evento) {
            if (evento.key !== 'ArrowLeft' && evento.key !== 'ArrowRight') {
                return;
            }
            evento.preventDefault();
            var aVistaPrevia = campo.hidden === false;
            muestra(aVistaPrevia);
            (aVistaPrevia ? ver : escribir).focus();
        });
    });

    // ---------- Confirmaciones ----------
    // confirmar(texto, boton) abre la ventana #modalConfirmar (fragments :: javascript) y devuelve una
    // promesa con true si se acepta. El foco empieza en Cancelar y Esc cancela. Sin la ventana (o sin
    // Bootstrap) se usa el confirm() del navegador.
    window.confirmar = function (texto, boton) {
        var modal = document.getElementById('modalConfirmar');
        if (!modal || !window.bootstrap) {
            return Promise.resolve(window.confirm(texto));
        }
        return new Promise(function (resolver) {
            var aceptado = false;
            var aceptar = document.getElementById('botonConfirmar');
            document.getElementById('textoConfirmar').textContent = texto;
            aceptar.textContent = boton || window.texto('js.confirmar.aceptar');
            function alAceptar() {
                aceptado = true;
                bootstrap.Modal.getOrCreateInstance(modal).hide();
            }
            aceptar.addEventListener('click', alAceptar);
            modal.addEventListener('shown.bs.modal', function () {
                modal.querySelector('[data-bs-dismiss="modal"]').focus();
            }, {once: true});
            modal.addEventListener('hidden.bs.modal', function () {
                aceptar.removeEventListener('click', alAceptar);
                resolver(aceptado);
            }, {once: true});
            bootstrap.Modal.getOrCreateInstance(modal).show();
        });
    };

    // Los formularios con data-confirmar piden confirmación antes de enviarse. Se escucha en captura
    // para cortar el envío antes que cargando.js; al aceptar se vuelve a enviar con el mismo botón,
    // ya marcado, y entonces sí sale el spinner.
    document.addEventListener('submit', function (evento) {
        var formulario = evento.target;
        if (!formulario.hasAttribute('data-confirmar')) {
            return;
        }
        if (formulario.dataset.confirmado) {
            delete formulario.dataset.confirmado;
            return;
        }
        evento.preventDefault();
        evento.stopPropagation();
        var boton = evento.submitter;
        confirmar(formulario.getAttribute('data-confirmar'), formulario.getAttribute('data-confirmar-boton'))
            .then(function (acepta) {
                if (!acepta) {
                    return;
                }
                formulario.dataset.confirmado = 'si';
                if (formulario.requestSubmit) {
                    formulario.requestSubmit(boton || undefined);
                } else {
                    formulario.submit();
                }
            });
    }, true);

    // ---------- Atajos de teclado ----------
    // «n»: nueva tarea (o nuevo equipo), el primer [data-atajo="nueva"] visible; «/»: al buscador
    // ([data-atajo="buscar"]); «?»: la ayuda con todos (#modalAtajos). No actúan con Ctrl, ⌘ o Alt,
    // mientras se escribe en un campo ni con una ventana abierta. Ctrl/⌘+Z (deshacer) está en deshacer.js.
    // La ayuda viene dentro del menú: se pasa al final del body para que la ventana no quede dentro de él
    var modalAtajos = document.getElementById('modalAtajos');
    if (modalAtajos) {
        document.body.appendChild(modalAtajos);
    }
    function visible(elemento) {
        return elemento && elemento.getClientRects().length > 0;
    }
    function primeroVisible(selector) {
        return Array.prototype.find.call(document.querySelectorAll(selector), visible);
    }
    document.addEventListener('keydown', function (evento) {
        if (evento.defaultPrevented || evento.ctrlKey || evento.metaKey || evento.altKey) {
            return;
        }
        var destino = evento.target;
        if (destino && (destino.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(destino.tagName))) {
            return;
        }
        if (document.querySelector('.modal.show')) {
            return;
        }
        if (evento.key === 'n') {
            var nueva = primeroVisible('[data-atajo="nueva"]');
            if (nueva) {
                evento.preventDefault();
                nueva.click();
            }
        } else if (evento.key === '/') {
            var buscar = primeroVisible('[data-atajo="buscar"]');
            if (buscar) {
                evento.preventDefault();
                buscar.focus();
                buscar.select();
            }
        } else if (evento.key === '?') {
            var ayuda = document.getElementById('modalAtajos');
            if (ayuda && window.bootstrap) {
                evento.preventDefault();
                bootstrap.Modal.getOrCreateInstance(ayuda).show();
            }
        }
    });
})();
