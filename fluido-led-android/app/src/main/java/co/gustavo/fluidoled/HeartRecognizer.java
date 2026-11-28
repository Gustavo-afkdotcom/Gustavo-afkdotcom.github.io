package co.gustavo.fluidoled;

import java.util.ArrayList;
import java.util.List;

/**
 * Reconoce un corazón dibujado con el dedo (comparación con plantillas, al estilo del reconocedor "$1").
 * Acepta el corazón empezando arriba en el centro o en la punta de abajo, en cualquiera de los dos sentidos.
 */
public final class HeartRecognizer {
    static final int N = 64;
    private static final List<float[]> TEMPLATES = new ArrayList<>();
    static {
        for (int start = 0; start < 2; start++) for (int dir = -1; dir <= 1; dir += 2) {
            float[] pts = new float[200 * 2];
            for (int i = 0; i < 200; i++) {
                double t = start * Math.PI + dir * 2 * Math.PI * i / 199.0;
                double x = 16 * Math.pow(Math.sin(t), 3);
                double y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t));
                pts[i * 2] = (float) x; pts[i * 2 + 1] = (float) y;
            }
            TEMPLATES.add(normalize(resample(pts, 200)));
        }
    }

    /** @param xy trazo como x0,y0,x1,y1... en píxeles. @return parecido de 0 a 1. */
    public static float score(float[] xy, int n) {
        if (n < 12) return 0;
        float len = 0; for (int i = 1; i < n; i++) len += Math.hypot(xy[i * 2] - xy[i * 2 - 2], xy[i * 2 + 1] - xy[i * 2 - 1]);
        float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f;
        for (int i = 0; i < n; i++) { minX = Math.min(minX, xy[i * 2]); maxX = Math.max(maxX, xy[i * 2]); minY = Math.min(minY, xy[i * 2 + 1]); maxY = Math.max(maxY, xy[i * 2 + 1]); }
        float size = Math.max(maxX - minX, maxY - minY);
        if (size < 1) return 0;
        float gap = (float) Math.hypot(xy[0] - xy[(n - 1) * 2], xy[1] - xy[(n - 1) * 2 + 1]);
        if (gap > size * .45f || len < size * 2.2f) return 0;       // tiene que ser una figura cerrada, no una raya
        float[] p = normalize(resample(xy, n));
        float best = 1e9f;
        for (float[] t : TEMPLATES) best = Math.min(best, Math.min(dist(p, t), dist(reverse(p), t)));
        return Math.max(0, 1 - best / (float) (.5 * Math.sqrt(2)));
    }
    public static boolean isHeart(float[] xy, int n) { return score(xy, n) > .80f; }

    static float[] resample(float[] xy, int n) {
        float len = 0; for (int i = 1; i < n; i++) len += Math.hypot(xy[i * 2] - xy[i * 2 - 2], xy[i * 2 + 1] - xy[i * 2 - 1]);
        float step = len / (N - 1), acc = 0;
        float[] out = new float[N * 2]; int k = 0;
        out[k++] = xy[0]; out[k++] = xy[1];
        float px = xy[0], py = xy[1];
        for (int i = 1; i < n && k < N * 2; i++) {
            float qx = xy[i * 2], qy = xy[i * 2 + 1];
            float d = (float) Math.hypot(qx - px, qy - py);
            while (acc + d >= step && k < N * 2) {
                float t = (step - acc) / d;
                px = px + t * (qx - px); py = py + t * (qy - py);
                out[k++] = px; out[k++] = py;
                d = (float) Math.hypot(qx - px, qy - py); acc = 0;
            }
            acc += d; px = qx; py = qy;
        }
        while (k < N * 2) { out[k] = out[k - 2]; out[k + 1] = out[k - 1]; k += 2; }
        return out;
    }
    static float[] normalize(float[] p) {     // a un cuadrado de lado 1 centrado (sin rotar: un corazón al revés no cuenta)
        float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f, cx = 0, cy = 0;
        for (int i = 0; i < N; i++) { minX = Math.min(minX, p[i * 2]); maxX = Math.max(maxX, p[i * 2]); minY = Math.min(minY, p[i * 2 + 1]); maxY = Math.max(maxY, p[i * 2 + 1]); }
        float s = Math.max(maxX - minX, maxY - minY); if (s == 0) s = 1;
        float[] q = new float[N * 2];
        for (int i = 0; i < N; i++) { q[i * 2] = p[i * 2] / s; q[i * 2 + 1] = p[i * 2 + 1] / s; cx += q[i * 2]; cy += q[i * 2 + 1]; }
        cx /= N; cy /= N;
        for (int i = 0; i < N; i++) { q[i * 2] -= cx; q[i * 2 + 1] -= cy; }
        return q;
    }
    static float[] reverse(float[] p) { float[] r = new float[p.length]; for (int i = 0; i < N; i++) { r[i * 2] = p[(N - 1 - i) * 2]; r[i * 2 + 1] = p[(N - 1 - i) * 2 + 1]; } return r; }
    static float dist(float[] a, float[] b) { float d = 0; for (int i = 0; i < N; i++) d += Math.hypot(a[i * 2] - b[i * 2], a[i * 2 + 1] - b[i * 2 + 1]); return d / N; }
}
