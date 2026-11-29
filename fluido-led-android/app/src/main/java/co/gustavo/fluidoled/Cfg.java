package co.gustavo.fluidoled;

/** Ajustes del fondo. Mismos nombres y valores por defecto que la página (DEF en index.html). */
public final class Cfg {
    public String fluid = "agua", color = "cian", color2 = "ambar", led = "redondo";
    public String shape = "ninguna", mode = "flota", scolor = "blanco", ccolor = "blanco", hg = "off";
    public String holes = "ultimo";
    public String estetica = "fija";
    public int noche = 1, gotas = 1, liso = 0;   // liso: sin puntos, el fluido se ve continuo   // más tenue de noche; gota que cae con cada notificación   // fija, aleatoria (cambia al encender la pantalla) o favoritas   // dificultad: ultimo (difícil), minutos (media), todos (fácil)
    public int mix = 0, off = 1, glow = 45, cols = 34, rows = 0, fill = 55, grav = 100;
    public int nshapes = 1, size = 30, clock = 0, c24 = 1, csize = 70, flow = 8, fast = 0, tsens = 100;

    /** Copia independiente (el dibujo se comparte: no se modifica). */
    public Cfg copy() {
        Cfg c = new Cfg();
        c.fluid = fluid; c.color = color; c.color2 = color2; c.led = led; c.shape = shape; c.mode = mode; c.scolor = scolor; c.ccolor = ccolor; c.hg = hg;
        c.holes = holes; c.estetica = estetica;
        c.mix = mix; c.off = off; c.glow = glow; c.cols = cols; c.rows = rows; c.fill = fill; c.grav = grav; c.liso = liso;
        c.nshapes = nshapes; c.size = size; c.clock = clock; c.c24 = c24; c.csize = csize; c.flow = flow; c.fast = fast; c.tsens = tsens;
        c.draw = draw; c.drawC = drawC; c.drawR = drawR;
        return c;
    }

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
