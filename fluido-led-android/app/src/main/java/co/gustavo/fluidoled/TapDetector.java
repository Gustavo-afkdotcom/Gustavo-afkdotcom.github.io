package co.gustavo.fluidoled;

/**
 * Detecta toques en la parte trasera del celular con el acelerómetro (sin gravedad).
 * Un toque atrás es un golpe corto y seco a lo largo del eje Z (perpendicular a la pantalla),
 * con poco movimiento lateral, que llega cuando el teléfono estaba quieto.
 */
final class TapDetector {
    private float noise = 0;          // movimiento promedio reciente
    private long lastTap = -10_000;
    float sens = 1f;                  // 0.5 = menos sensible, 2 = más sensible

    /** @return true si esta muestra es un toque. */
    boolean feed(float x, float y, float z, long tMs) {
        float th = 2.4f / Math.max(.3f, sens);
        float lat = (float) Math.hypot(x, y), mag = (float) Math.hypot(lat, z);
        boolean hit = Math.abs(z) > th && Math.abs(z) > 1.6f * lat && noise < th * .45f && tMs - lastTap > 140;
        noise = noise * .9f + mag * .1f;
        if (hit) lastTap = tMs;
        return hit;
    }
}
