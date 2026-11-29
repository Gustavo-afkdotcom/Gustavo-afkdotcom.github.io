package co.gustavo.fluidoled;

import java.util.Random;

/** Variaciones aleatorias de la estética y su etiqueta. Java puro. */
public final class Aesthetics {
    private Aesthetics() {}

    static String hex(int r, int g, int b) { return String.format("#%02x%02x%02x", clamp(r), clamp(g), clamp(b)); }
    static int clamp(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }
    /** HSV (h en grados, s y v entre 0 y 1) a #rrggbb. */
    static String hsv(float h, float s, float v) {
        h = ((h % 360) + 360) % 360;
        float c = v * s, x = c * (1 - Math.abs((h / 60f) % 2 - 1)), m = v - c, r, g, b;
        if (h < 60) { r = c; g = x; b = 0; } else if (h < 120) { r = x; g = c; b = 0; } else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; } else if (h < 300) { r = x; g = 0; b = c; } else { r = c; g = 0; b = x; }
        return hex(Math.round((r + m) * 255), Math.round((g + m) * 255), Math.round((b + m) * 255));
    }
    static float hueOf(int[] c) {
        float r = c[0] / 255f, g = c[1] / 255f, b = c[2] / 255f, mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn;
        if (d < 1e-4) return -1;   // gris
        float h = mx == r ? ((g - b) / d) % 6 : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
        h *= 60; return h < 0 ? h + 360 : h;
    }

    /** Nueva combinación a partir de la actual: conserva la figura, el reloj, el juego y el dibujo; varía lo visual. */
    public static Cfg random(Cfg base, Random r) {
        Cfg c = base.copy();
        String[] fluids = {"agua", "gas", "miel"};                   // agua, humo y lava
        c.fluid = fluids[r.nextInt(fluids.length)];
        float h = r.nextFloat() * 360;
        float[] schemes = {180, 150, 120, 30, -30, 210};               // complementario, dividido, tríada, análogos
        float h2 = h + schemes[r.nextInt(schemes.length)];
        float s1 = .7f + r.nextFloat() * .3f;
        if ("miel".equals(c.fluid) && r.nextFloat() < .6f) h = r.nextFloat() * 45;   // la lava suele ir en rojos y naranjas
        c.color = hsv(h, s1, 1);
        c.mix = r.nextFloat() < .4f ? 0 : 20 + r.nextInt(5) * 10;
        c.color2 = hsv(h2, .6f + r.nextFloat() * .4f, 1);
        c.ccolor = "auto";                                           // la hora: un tono saturado lejos del fluido (nunca blanca: se confunde con la espuma)
        c.scolor = "auto";                                            // la figura y la bola siempre en contraste
        String[] leds = {"redondo", "redondo", "cuadrado", "pixel"};
        c.led = leds[r.nextInt(leds.length)];
        lockClock(base, c, r);                                     // densidad de LEDs que deja la hora del mismo tamaño
        c.glow = r.nextInt(8) * 10;
        c.off = r.nextFloat() < .6f ? 1 : 0;
        c.fill = 30 + r.nextInt(41);
        c.grav = 60 + r.nextInt(13) * 10;
        return c;
    }

    /** Lo que no quieres que salga en las combinaciones aleatorias: fluidos, estilos de LED, colores y combinaciones exactas. */
    public static final class Ban {
        public final java.util.Set<String> fluid = new java.util.HashSet<>(), led = new java.util.HashSet<>(), hue = new java.util.HashSet<>(), combo = new java.util.HashSet<>();
        boolean empty() { return fluid.isEmpty() && led.isEmpty() && hue.isEmpty() && combo.isEmpty(); }
        public boolean allows(Cfg c) {
            if (fluid.contains(c.fluid) || led.contains(c.led) || hue.contains(colorName(c.color))) return false;
            if (c.mix > 0 && hue.contains(colorName(c.color2))) return false;
            return !combo.contains(label(c));
        }
    }
    /** Combinación aleatoria que respeta lo restringido (si todo está restringido, se rinde tras muchos intentos). */
    public static Cfg random(Cfg base, Random r, Ban ban) {
        Cfg c = random(base, r);
        if (ban == null || ban.empty()) return c;
        for (int i = 0; i < 120 && !ban.allows(c); i++) c = random(base, r);
        return c;
    }

    /** LEDs por píxel de la fuente de la hora con estos ajustes (misma regla que Sim.buildClock, ancho 300). */
    static int clockNl(Cfg c) {
        float WW = 300, lw = WW / Math.max(4, c.cols), fw = 25;
        float fpWant = Math.min(WW * (c.csize / 100f) * .92f / fw, WW * 2.2f * .16f / 7);
        int nl = Math.max(1, Math.round(fpWant / lw));
        while (nl > 1 && fw * nl * lw > WW * .97f) nl--;
        return nl;
    }
    /**
     * Ajusta la cantidad de LEDs de una variación para que la hora tenga el mismo tamaño que con los ajustes base:
     * el tamaño de la hora es (LEDs por píxel de la fuente) × (ancho de un LED), así que solo sirven densidades
     * proporcionales a la base. Si r es null, elige la más cercana a la que ya tenía (para favoritas guardadas).
     */
    public static void lockClock(Cfg base, Cfg v, Random r) {
        if (base.clock == 0) { if (r != null) { v.cols = 28 + r.nextInt(37); v.rows = 0; } return; }
        int nlB = clockNl(base);
        java.util.List<Integer> opts = new java.util.ArrayList<>();
        for (int nl = 1; nl <= 4; nl++) {
            int c = Math.round(nl * base.cols / (float) nlB);
            if (c >= 16 && c <= 80 && Math.abs(nl * base.cols / (float) nlB - c) < .5f) opts.add(c);
        }
        if (opts.isEmpty()) opts.add(base.cols);
        if (r != null) v.cols = opts.get(r.nextInt(opts.size()));
        else { int best = opts.get(0); for (int c : opts) if (Math.abs(c - v.cols) < Math.abs(best - v.cols)) best = c; v.cols = best; }
        v.csize = base.csize;
        v.rows = base.rows > 0 ? Math.round(base.rows * v.cols / (float) base.cols) : 0;
    }

    static final String[] HUES = {"rojo", "naranja", "ámbar", "amarillo", "lima", "verde", "esmeralda", "turquesa", "cian", "azul", "índigo", "violeta", "magenta", "rosa"};
    static final float[] HUE_AT = {0, 25, 40, 55, 80, 115, 145, 170, 190, 220, 245, 275, 305, 335};
    static String colorName(String k) {
        switch (k) {
            case "cian": case "verde": case "magenta": case "lava": case "plata": case "arena": case "blanco": return k;
            case "ambar": return "ámbar";
            case "arcoiris": return "arcoíris";
        }
        if (!Sim.isHex(k)) return k;
        int[] c = Sim.hexRgb(k);
        float h = hueOf(c);
        if (h < 0) return Math.max(c[0], Math.max(c[1], c[2])) > 200 ? "blanco" : "gris";
        int best = 0; float bd = 999;
        for (int i = 0; i < HUE_AT.length; i++) { float d = Math.abs(h - HUE_AT[i]); d = Math.min(d, 360 - d); if (d < bd) { bd = d; best = i; } }
        return HUES[best];
    }
    /** Etiqueta descriptiva, p. ej. "Humo violeta y ámbar". */
    public static String label(Cfg c) {
        String f = "gas".equals(c.fluid) ? "Humo" : "miel".equals(c.fluid) ? "Lava" : "agua".equals(c.fluid) ? "Agua"
                : Character.toUpperCase(c.fluid.charAt(0)) + c.fluid.substring(1);
        String a = colorName(c.color);
        if (c.mix > 0) { String b = colorName(c.color2); if (!b.equals(a)) return f + " " + a + " y " + b; }
        return f + " " + a;
    }
}
