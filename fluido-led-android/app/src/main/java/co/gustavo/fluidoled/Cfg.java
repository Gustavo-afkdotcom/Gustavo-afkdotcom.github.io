package co.gustavo.fluidoled;

/** Ajustes del fondo. Mismos nombres y valores por defecto que la página (DEF en index.html). */
public final class Cfg {
    public String fluid = "agua", color = "cian", color2 = "ambar", led = "redondo";
    public String shape = "ninguna", mode = "flota", scolor = "blanco", ccolor = "blanco", hg = "off";
    public String holes = "ultimo";   // dificultad: ultimo (difícil), minutos (media), todos (fácil)
    public int mix = 0, off = 1, glow = 45, cols = 34, rows = 0, fill = 55, grav = 100;
    public int nshapes = 1, size = 30, clock = 0, c24 = 1, csize = 70, flow = 8, fast = 0, tsens = 100;

    /** Dibujo del usuario: celdas por LED en una grilla drawC x drawR (null = sin dibujo). */
    public byte[] draw; public int drawC, drawR;

    /** Decodifica el formato de la página: {"c":34,"r":73,"d":"12,3,40,..."} (rachas alternas de 0 y 1). */
    public void setDrawingRle(int c, int r, String d) {
        draw = null; drawC = drawR = 0;
        if (c <= 0 || r <= 0 || d == null) return;
        byte[] g = new byte[c * r];
        int i = 0; byte v = 0;
        for (String run : d.split(",")) {
            int n;
            try { n = Integer.parseInt(run.trim()); } catch (NumberFormatException e) { n = 0; }
            for (int k = 0; k < n && i < g.length; k++) g[i++] = v;
            v ^= 1;
        }
        draw = g; drawC = c; drawR = r;
    }
}
