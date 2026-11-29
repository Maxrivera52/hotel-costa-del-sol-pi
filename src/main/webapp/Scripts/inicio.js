// ── 1. AUDIO AMBIENTE (volumen bajo, se activa al interactuar) ──────────────
const audioAmbiente = document.getElementById('audioAmbiente');

if (audioAmbiente) {
    audioAmbiente.volume = 0.15;   // volumen bajo (0.0 → 1.0)

    // Los navegadores bloquean autoplay con sonido: esperamos primer clic del usuario
    function iniciarAudio() {
        audioAmbiente.play().catch(() => { }); // silenciar error si sigue bloqueado
        document.removeEventListener('click', iniciarAudio);
        document.removeEventListener('keydown', iniciarAudio);
    }

    document.addEventListener('click', iniciarAudio);
    document.addEventListener('keydown', iniciarAudio);
}

// ── 2. SCROLL SUAVE HACIA CONTENIDO (botón "Explorar") ──────────────────────
const btnExplorar = document.getElementById('btn-explorar');
if (btnExplorar) {
    btnExplorar.addEventListener('click', function (e) {
        e.preventDefault();
        const destino = document.getElementById('contenido-principal');
        if (destino) {
            destino.scrollIntoView({ behavior: 'smooth' });
        }
    });
}

// ── 3. SCROLL REVEAL (aparición de secciones al bajar) ──────────────────────
const elementosReveal = document.querySelectorAll(
    '.seccion-servicios, .seccion-horarios, .seccion-conocenos, .seccion-redes, .card'
);

elementosReveal.forEach(function (el) {
    el.classList.add('reveal');
});

const observador = new IntersectionObserver(function (entradas) {
    entradas.forEach(function (entrada) {
        if (entrada.isIntersecting) {
            entrada.target.classList.add('visible');
            observador.unobserve(entrada.target); // dejar de observar una vez visible
        }
    });
}, { threshold: 0.12 });

elementosReveal.forEach(function (el) {
    observador.observe(el);
});
