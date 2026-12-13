// Gráfica de la evolución semanal de las estadísticas (personales y del equipo), con Chart.js.
// Los datos vienen del servidor en el JSON de data-evolucion y los textos en los data-texto-*.
// Los colores se leen de las variables CSS de Bootstrap al pintar, y se repinta al cambiar de tema
// (tema.js lanza el evento tema:cambiado). Sin este script se ven el resumen y la tabla «Ver datos».
(function () {
    var lienzo = document.getElementById('lienzo-evolucion');
    if (!lienzo || typeof Chart === 'undefined') {
        return;
    }
    var datos;
    try {
        datos = JSON.parse(lienzo.getAttribute('data-evolucion'));
    } catch (e) {
        return;
    }
    var grafica = null;
    var sinAnimacion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    function variable(nombre) {
        return getComputedStyle(document.documentElement).getPropertyValue(nombre).trim();
    }

    function pinta() {
        if (grafica) {
            grafica.destroy();
        }
        // Hechas en el verde de «hechas» de la barra apilada (en modo oscuro, el tono «emphasis», que contrasta
        // mejor con el fondo); creadas en el color del texto, neutro y distinto del verde en los dos temas.
        // (--bs-primary no sirve: es el acento de la app, también verdoso)
        var oscuro = document.documentElement.getAttribute('data-bs-theme') === 'dark';
        var texto = variable('--bs-body-color');
        var colorCreadas = texto;
        var colorHechas = variable(oscuro ? '--bs-success-text-emphasis' : '--bs-success');
        var rejilla = variable('--bs-border-color');
        Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;

        // El color no es lo único que distingue las series: creadas va a trazos y con cuadrados,
        // hechas en línea continua y con triángulos (también en la leyenda)
        grafica = new Chart(lienzo, {
            type: 'line',
            data: {
                labels: datos.semanas,
                datasets: [{
                    label: lienzo.getAttribute('data-texto-creadas'),
                    data: datos.creadas,
                    borderColor: colorCreadas,
                    backgroundColor: colorCreadas,
                    borderDash: [6, 4],
                    pointStyle: 'rect',
                    pointRadius: 5
                }, {
                    label: lienzo.getAttribute('data-texto-hechas'),
                    data: datos.hechas,
                    borderColor: colorHechas,
                    backgroundColor: colorHechas,
                    pointStyle: 'triangle',
                    pointRadius: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: sinAnimacion ? false : undefined,
                interaction: {mode: 'index', intersect: false},
                plugins: {
                    legend: {labels: {color: texto, usePointStyle: true}}
                },
                scales: {
                    x: {
                        title: {display: true, text: lienzo.getAttribute('data-texto-eje'), color: texto},
                        ticks: {color: texto},
                        grid: {color: rejilla}
                    },
                    y: {
                        beginAtZero: true,
                        ticks: {color: texto, precision: 0},
                        grid: {color: rejilla}
                    }
                }
            }
        });
    }

    lienzo.parentNode.hidden = false;
    pinta();
    document.addEventListener('tema:cambiado', pinta);
})();
