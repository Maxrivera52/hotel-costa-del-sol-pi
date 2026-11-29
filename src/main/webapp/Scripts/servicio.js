// ── AUDIO AMBIENTE ────────────────────────────────────────────────────────────
const audioServicio = document.getElementById('audioServicio');
if (audioServicio) {
    audioServicio.volume = 0.12;
    function iniciarAudio() {
        audioServicio.play().catch(() => { });
        document.removeEventListener('click', iniciarAudio);
    }
    document.addEventListener('click', iniciarAudio);
}
