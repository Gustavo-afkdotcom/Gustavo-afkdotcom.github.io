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

    /** Muestra cruda del acelerómetro (m/s²). @return true si es un toque. */
    boolean feed(float x, float y, float z, long tMs) {
        if (!init) { lx = x; ly = y; lz = z; init = true; return false; }
        lx += (x - lx) * .12f; ly += (y - ly) * .12f; lz += (z - lz) * .12f;   // promedio lento (gravedad + postura)
        float hx = x - lx, hy = y - ly, hz = z - lz;                           // lo rápido: golpes
        float th = 1.6f / Math.max(.3f, sens);
        float lat = (float) Math.hypot(hx, hy), mag = (float) Math.hypot(lat, hz);
        boolean hit = Math.abs(hz) > th && Math.abs(hz) > 1.3f * lat && noise < th * .5f && tMs - lastTap > 140;
        noise = noise * .9f + mag * .1f;
        if (hit) lastTap = tMs;
        return hit;
    }
}
