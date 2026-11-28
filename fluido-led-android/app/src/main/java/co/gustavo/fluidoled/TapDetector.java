package co.gustavo.fluidoled;

/**
 * Detecta toques en la parte trasera del celular con el acelerómetro crudo.
 * Un filtro pasa-altos quita la gravedad y los movimientos lentos; un toque atrás queda como un golpe
 * corto y seco en el eje Z (perpendicular a la pantalla), con poco movimiento lateral.
 */
final class TapDetector {
    private float lx, ly, lz; private boolean init;
    private float noise = 0;
    private long lastTap = -10_000;
    float sens = 1f;                  // 0.5 = menos sensible, 2 = más sensible
    // diagnóstico
    float peak; long peakT; int samples; long rateT0; float rate;
    float threshold() { return 1.6f / Math.max(.3f, sens); }

    /** Muestra cruda del acelerómetro (m/s²). @return true si es un toque. */
    boolean feed(float x, float y, float z, long tMs) {
        if (!init) { lx = x; ly = y; lz = z; init = true; return false; }
        lx += (x - lx) * .12f; ly += (y - ly) * .12f; lz += (z - lz) * .12f;   // promedio lento (gravedad + postura)
        float hx = x - lx, hy = y - ly, hz = z - lz;                           // lo rápido: golpes
        if (Math.abs(hz) > peak || tMs - peakT > 5000) { peak = Math.abs(hz); peakT = tMs; }
        samples++; if (tMs - rateT0 >= 1000) { rate = samples * 1000f / (tMs - rateT0); samples = 0; rateT0 = tMs; }
        float th = 1.6f / Math.max(.3f, sens);
        float lat = (float) Math.hypot(hx, hy), mag = (float) Math.hypot(lat, hz);
        boolean hit = Math.abs(hz) > th && Math.abs(hz) > 1.3f * lat && noise < th * .5f && tMs - lastTap > 140;
        noise = noise * .9f + mag * .1f;
        if (hit) lastTap = tMs;
        return hit;
    }
}
