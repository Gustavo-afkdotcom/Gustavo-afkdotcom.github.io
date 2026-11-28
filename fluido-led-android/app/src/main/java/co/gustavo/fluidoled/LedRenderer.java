package co.gustavo.fluidoled;

import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;

/**
 * Dibuja la pantalla de LEDs: unas pocas imágenes fijas (LEDs apagados, rejilla y brillo)
 * más una imagen diminuta de cols x rows con el color de cada LED, escalada a pantalla.
 */
final class LedRenderer {
    private Bitmap offGrid, grille, shine, small;
    private int W, H, cols, rows;
    private String led;
    private final Paint nearest = new Paint();
    private final Paint glow = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect(), dstGlow = new Rect();
    private float[] verts; private int[] vcolors; private final Paint vpaint = new Paint();

    LedRenderer() {
        nearest.setFilterBitmap(false);
        if (Build.VERSION.SDK_INT >= 29) glow.setBlendMode(BlendMode.PLUS);
        else glow.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
    }

    void prepare(int w, int h, int cols, int rows, String led, boolean showOff, int offColor) {
        recycle();
        this.W = w; this.H = h; this.cols = cols; this.rows = rows; this.led = led;
        small = Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888);
        offGrid = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        grille = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas co = new Canvas(offGrid), cg = new Canvas(grille);
        co.drawColor(Color.BLACK);
        cg.drawColor(Color.BLACK);
        Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        Paint offP = new Paint(Paint.ANTI_ALIAS_FLAG);
        int or = Color.red(offColor), og = Color.green(offColor), ob = Color.blue(offColor);
        int light = Color.rgb(Math.min(255, (int) (or * 1.4f)), Math.min(255, (int) (og * 1.4f)), Math.min(255, (int) (ob * 1.4f)));
        int dark = Color.rgb((int) (or * .55f), (int) (og * .55f), (int) (ob * .55f));
        float cw = (float) w / cols, ch = (float) h / rows, m = Math.min(cw, ch);
        // Bordes de cada LED en píxeles enteros, con la misma regla con que la GPU escala la imagen de colores
        // (vecino más cercano: el píxel x toma la celda floor((x + 0.5) * cols / w)). Si la rejilla usara bordes
        // fraccionarios, cada cierto número de filas quedaría corrida 1 px y se verían líneas horizontales.
        int[] xb = new int[cols + 1], yb = new int[rows + 1];
        for (int i = 0; i <= cols; i++) xb[i] = Math.round(i * cw);
        for (int j = 0; j <= rows; j++) yb[j] = Math.round(j * ch);
        // Cada LED encendido se pinta como un cuadrado con bordes exactos en píxeles (dos triángulos),
        // los mismos bordes de la rejilla: nada se escala, así que no pueden aparecer líneas.
        verts = new float[cols * rows * 12];
        vcolors = new int[cols * rows * 12];
        for (int y = 0, k = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
            float L = xb[x], R = xb[x + 1], T = yb[y], B = yb[y + 1];
            float[] q = {L, T, R, T, R, B, L, T, R, B, L, B};
            System.arraycopy(q, 0, verts, k, 12); k += 12;
        }
        boolean round = "redondo".equals(led);
        if (round) {
            shine = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        Canvas cs = round ? new Canvas(shine) : null;
        Paint shineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF rf = new RectF();
        for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
            float L = xb[x], Rr = xb[x + 1], Tt = yb[y], B = yb[y + 1];
            float cx = (L + Rr) / 2f, cy = (Tt + B) / 2f, cm = Math.min(Rr - L, B - Tt);
            if ("pixel".equals(led)) {
                int gap = Math.max(1, Math.round(m * .06f));
                rf.set(L + 1, Tt + 1, Rr - Math.max(0, gap - 1), B - Math.max(0, gap - 1));
            } else if ("cuadrado".equals(led)) {
                float a = Math.min(cm - 2, m * .72f);
                rf.set(cx - a / 2, cy - a / 2, cx + a / 2, cy + a / 2);
            } else {
                float r = Math.min(cm / 2f - 1, m * .5f * .82f);
                rf.set(cx - r, cy - r, cx + r, cy + r);
            }
            if (showOff) {
                offP.setShader(new RadialGradient(cx - m * .12f, cy - m * .12f, m * .5f, light, dark, Shader.TileMode.CLAMP));
                drawShape(co, rf, offP, m);
            }
            drawShape(cg, rf, clear, m);
            if (round) {
                float r = m * .4f, sx = cx - r * .3f, sy = cy - r * .35f;
                shineP.setShader(new RadialGradient(sx, sy, r * .6f, 0x59FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                cs.drawCircle(sx, sy, r * .6f, shineP);
            }
        }
        dst.set(0, 0, w, h);
        int gx = Math.round(cw * .5f), gy = Math.round(ch * .5f);
        dstGlow.set(-gx, -gy, w + gx, h + gy);
    }

    private void drawShape(Canvas c, RectF rf, Paint p, float m) {
        if ("redondo".equals(led)) c.drawOval(rf, p);
        else if ("cuadrado".equals(led)) c.drawRoundRect(rf, m * .1f, m * .1f, p);
        else c.drawRect(rf, p);
    }

    void draw(Canvas c, int[] pixels, int glowPct) {
        if (small == null) return;
        small.setPixels(pixels, 0, cols, 0, 0, cols, rows);
        c.drawBitmap(offGrid, 0, 0, null);
        if (Build.VERSION.SDK_INT >= 29) {               // color de cada LED, en bloques exactos
            int n = cols * rows;
            for (int i = 0, k = 0; i < n; i++) { int col = pixels[i]; for (int v = 0; v < 6; v++) vcolors[k++] = col; }
            c.drawVertices(Canvas.VertexMode.TRIANGLES, verts.length, verts, 0, null, 0, vcolors, 0, null, 0, 0, vpaint);
        } else {
            c.drawBitmap(small, null, dst, nearest);
        }
        c.drawBitmap(grille, 0, 0, null);              // la rejilla negra recorta cada bloque a la forma del LED
        if (glowPct > 0) {                             // resplandor suave por encima
            glow.setAlpha(Math.min(255, glowPct * 255 / 100));
            c.drawBitmap(small, null, dstGlow, glow);
        }
        if (shine != null) c.drawBitmap(shine, 0, 0, null);
    }

    void recycle() {
        if (offGrid != null) offGrid.recycle();
        if (grille != null) grille.recycle();
        if (shine != null) shine.recycle();
        if (small != null) small.recycle();
        offGrid = grille = shine = small = null;
    }
}
