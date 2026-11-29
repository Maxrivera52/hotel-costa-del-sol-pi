// ── AUDIO AMBIENTE ────────────────────────────────────────────────────────────
const audioAcerca = document.getElementById('audioAcerca');
if (audioAcerca) {
    audioAcerca.volume = 0.12;
    function iniciarAudio() {
        audioAcerca.play().catch(() => { });
        document.removeEventListener('click', iniciarAudio);
    }
    document.addEventListener('click', iniciarAudio);
}
