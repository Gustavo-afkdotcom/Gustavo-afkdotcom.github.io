package co.gustavo.fluidoled;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Simulación del fluido y cálculo de los colores de cada LED.
 * Java puro (sin Android) para poder probarla fuera del teléfono. Es un port de index.html.
 */
public final class Sim {
    // ---------------- catálogos ----------------
    static final class Fluid {
        final float g, rest, k, kn, visc, minP, damp, foam;
        Fluid(float g, float rest, float k, float kn, float visc, float minP, float damp, float foam) {
            this.g = g; this.rest = rest; this.k = k; this.kn = kn; this.visc = visc; this.minP = minP; this.damp = damp; this.foam = foam;
        }
    }
    static final Map<String, Fluid> FLUIDS = new HashMap<>();
    static {
        FLUIDS.put("agua", new Fluid(1f, 1.6f, .06f, .12f, .03f, -1e9f, .999f, 1f));
        FLUIDS.put("miel", new Fluid(.9f, 1.8f, .05f, .10f, .45f, -1e9f, .995f, .3f));
        FLUIDS.put("mercurio", new Fluid(1.2f, 2.3f, .08f, .12f, .06f, -1e9f, .999f, .8f));
        FLUIDS.put("slime", new Fluid(.9f, 2.2f, .06f, .10f, .65f, -1e9f, .995f, .2f));
        FLUIDS.put("arena", new Fluid(1f, 1.4f, .08f, .16f, .55f, 0f, .98f, 0f));
        FLUIDS.put("gas", new Fluid(-.35f, 1.0f, .03f, .06f, .15f, 0f, .985f, .5f));
    }

    static final class Pal {
        final int[] deep, mid, hi, off; final boolean rainbow;
        Pal(int[] deep, int[] mid, int[] hi, int[] off, boolean rainbow) { this.deep = deep; this.mid = mid; this.hi = hi; this.off = off; this.rainbow = rainbow; }
    }
    static int[] rgb(int r, int g, int b) { return new int[]{r, g, b}; }
    static final Map<String, Pal> PALS = new HashMap<>();
    static {
        PALS.put("cian", new Pal(rgb(0, 60, 140), rgb(0, 190, 255), rgb(220, 255, 255), rgb(18, 26, 34), false));
        PALS.put("ambar", new Pal(rgb(120, 30, 0), rgb(255, 120, 0), rgb(255, 235, 170), rgb(30, 20, 14), false));
        PALS.put("verde", new Pal(rgb(0, 70, 20), rgb(40, 255, 90), rgb(220, 255, 220), rgb(14, 28, 18), false));
        PALS.put("magenta", new Pal(rgb(80, 0, 110), rgb(255, 40, 170), rgb(255, 220, 250), rgb(30, 16, 30), false));
        PALS.put("lava", new Pal(rgb(110, 0, 0), rgb(255, 60, 0), rgb(255, 240, 120), rgb(30, 14, 12), false));
        PALS.put("plata", new Pal(rgb(50, 58, 70), rgb(170, 182, 196), rgb(255, 255, 255), rgb(22, 24, 28), false));
        PALS.put("arena", new Pal(rgb(110, 60, 15), rgb(230, 175, 85), rgb(255, 240, 200), rgb(28, 22, 16), false));
        PALS.put("blanco", new Pal(rgb(90, 80, 60), rgb(255, 236, 200), rgb(255, 255, 255), rgb(24, 22, 20), false));
        PALS.put("arcoiris", new Pal(rgb(0, 0, 0), rgb(0, 0, 0), rgb(255, 255, 255), rgb(22, 22, 26), true));
    }
    static final Map<String, int[]> SCOLORS = new HashMap<>();
    static {
        SCOLORS.put("blanco", rgb(255, 255, 255)); SCOLORS.put("naranja", rgb(255, 122, 26)); SCOLORS.put("rojo", rgb(255, 40, 60));
    }
    static boolean isHex(String v) { return v != null && v.matches("#[0-9a-fA-F]{6}"); }
    static int[] hexRgb(String v) { return rgb(Integer.parseInt(v.substring(1, 3), 16), Integer.parseInt(v.substring(3, 5), 16), Integer.parseInt(v.substring(5, 7), 16)); }
    static Pal getPal(String k) {
        Pal p = PALS.get(k);
        if (p != null) return p;
        int[] c = isHex(k) ? hexRgb(k) : rgb(0, 190, 255);
        int[] deep = rgb(Math.round(c[0] * .32f), Math.round(c[1] * .32f), Math.round(c[2] * .32f));
        int[] hi = rgb(Math.round(c[0] + (255 - c[0]) * .72f), Math.round(c[1] + (255 - c[1]) * .72f), Math.round(c[2] + (255 - c[2]) * .72f));
        int[] off = rgb(Math.round(c[0] * .09f + 10), Math.round(c[1] * .09f + 10), Math.round(c[2] * .09f + 10));
        return new Pal(deep, c, hi, off, false);
    }

    // ---------------- estado ----------------
    static final float H = 13f, GMAG = .32f, PR = 2.2f, SPACING = 6.2f, LIGHT_G = .55f, LIGHT_M = .7f;
    static final int SUB = 2, CAP = 3600;
    final Random rnd = new Random();
    Cfg C = new Cfg();
    Fluid F;
    public int W = 1080, Hs = 2400;        // tamaño de la superficie en píxeles
    public int cols, rows;
    float WW = 300f, WH = 600f;
    int N;
    final float[] px = new float[CAP], py = new float[CAP], vx = new float[CAP], vy = new float[CAP];
    final float[] ox = new float[CAP], oy = new float[CAP], avx = new float[CAP], avy = new float[CAP];
    final byte[] T = new byte[CAP];
    float gx = 0, gy = GMAG, sgx = 0, sgy = GMAG;
    int gridCols, gridRows; int[] cellStart, cellCount; final int[] cellIdx = new int[CAP], pCell = new int[CAP];

    // figuras
    static final class Body { float x, y, vx, vy, a, w, tx, ty, dx, dy, da, hx0, hy0; boolean drag; }
    Body[] bodies = new Body[0];
    float BS = 40, BM = 1;

    // reloj
    boolean ckOn; float ckRes = 1.5f;   // detalle fino: las esquinas no estrechan los pasos de la bola
    int ckGw, ckGh; float[] ckD; String ckKey = "";
    boolean clockBottom = false;                          // en la pantalla de bloqueo la hora va abajo
    float[] holes = new float[0]; float holeHX, holeHY; // centros de los hoyos y medio tamaño de cada uno
    float colonX = -1, colonY = -1, colonH;              // punto de arriba de los dos puntos: ancla del hilo
    float goalT = 0;                                      // celebración al meter la bola
    public boolean allowFish = true;                      // el pez solo en el fondo de pantalla
    public boolean gameMode = false;                      // el juego solo en la app Juego (en el fondo, deslizar es del lanzador)
    float g0x, g0y;                                       // inclinación al lanzar: cuenta como "plano" para la bola
    public int hapticBounce; public boolean hapticGoal;   // eventos para vibrar (los lee la app)
    int throwsThisRound;                                  // lanzamientos desde que salió el anillo
    public final int[] bestDigit = new int[10];           // récord por último dígito de la hora
    public final String[] bestDigitTime = new String[10]; // a qué hora se hizo cada récord
    public boolean digitRecordChanged;
    public int score = 0, best = 0;                       // bolas metidas en este minuto y récord
    String scoreMinute = ""; boolean rehang;
    long fastStart = System.currentTimeMillis(), fastT0 = System.nanoTime();

    // dibujo
    byte[] drG; float[] drD; boolean drAny;

    // criatura: la primera figura se vuelve péndulo o pez con toques en la parte trasera
    static final int IDLE = 0, PENDULO = 1, PEZ = 2, BALA = 3, VUELTA = 4, TELA = 5, PAUSA = 6, CAMARA = 7;   // CAMARA: entrando o saliendo por la cámara
    boolean webFromBall; long lastBallTap = -10_000;      // telaraña lanzada desde la bola en el aire
    boolean armed; float armedT, ropeT;                  // telaraña: activado y animación del hilo al dispararse
    float shrink = 0, restT = 0;                       // shrink: 0 = tamaño normal, 1 = un solo píxel
    int creature = IDLE; float morph = 0;               // morph: 0 = figura original, 1 = pez
    float pivX, pivY, pLen, pDirX, pDirY, pAmp, pTime, pHalf = 1f, pPhase; boolean pAnchor;
    float heading, wag;
    final long[] taps = new long[6]; int nTaps = 0;
    public float flash = 0;                             // destello al detectar un toque (para el resplandor)

    // reloj de arena
    int nFull; float hgAdd, hgRem; boolean draining; float hgOcc; int hgOccCells, hgAvail = 1;

    // render
    public int[] pixels;           // ARGB de cada LED (cols x rows)
    float[] dens, dens2, spd, shp;
    float fullLevel = 0, tClock = 0;

    // ---------------- configuración ----------------
    public synchronized void configure(Cfg c, int w, int h) {
        C = c; W = Math.max(1, w); Hs = Math.max(1, h);
        cols = Math.max(4, C.cols);
        int rowsCfg = C.rows;
        if (gameMode && C.clock != 0) {                       // juego: cada píxel de la hora mide al menos 2 LEDs, para que la bola quepa por los pasos
            int c2 = cols;
            while (c2 < 96 && clockLedsPerPixel(c2) < 2) c2++;
            if (c2 < 96) { if (rowsCfg > 0) rowsCfg = Math.round(rowsCfg * c2 / (float) cols); cols = c2; }
        }
        rows = rowsCfg > 0 ? rowsCfg : Math.max(6, Math.round(Hs / ((float) W / cols)));
        int n = cols * rows;
        pixels = new int[n]; dens = new float[n]; dens2 = new float[n]; spd = new float[n]; shp = new float[n];
        // el pez sigue nadando aunque cambie la combinación (no se reinicia)
        float oWW = WW, oWH = WH;
        int fCre = creature; Body fb = bodies != null && (creature == PEZ || creature == BALA) ? creatureBody() : null;
        float fx = fb != null ? fb.x / WW : 0, fy = fb != null ? fb.y / WH : 0, fvx = fb != null ? fb.vx : 0, fvy = fb != null ? fb.vy : 0;
        float fHead = heading, fMorph = morph, fShrink = shrink, fWag = wag;
        drawFit();
        initSim();
        if (oWW > 0 && (oWW != WW || oWH != WH)) {              // el pez y la bola siguen donde estaban
            float kx = WW / oWW, ky = WH / oWH;
            bX *= kx; bY *= ky; fX *= kx; fY *= ky; hX *= kx; hY *= ky;
        }
        Body nb = fb != null && (allowFish || fCre == BALA) ? creatureBody() : null;
        if (nb != null) {
            creature = fCre; nb.x = fx * WW; nb.y = fy * WH; nb.vx = fvx; nb.vy = fvy;
            heading = fHead; nb.a = fHead; morph = fMorph; shrink = fShrink; wag = fWag;
        }
    }

    /** LEDs por píxel de la fuente que tendría la hora con tantas columnas (misma regla que buildClock, hora más ancha). */
    int clockLedsPerPixel(int cc) {
        float ww = !"off".equals(C.hg) ? 165f : 300f, wh = ww * Hs / W, lw = ww / cc, fw = 25;
        float fpWant = Math.min(ww * (C.csize / 100f) * .92f / fw, wh * .16f / 7);
        int nl = Math.max(1, Math.round(fpWant / lw));
        while (nl > 1 && fw * nl * lw > ww * .97f) nl--;
        return nl;
    }
    boolean hasShapes() { return !"ninguna".equals(C.shape); }
    boolean isContainer() { return hasShapes() && "recipiente".equals(C.mode); }
    boolean isDynamic() { return hasShapes() && ("flota".equals(C.mode) || "hunde".equals(C.mode)); }

    void initSim() {
        F = FLUIDS.containsKey(C.fluid) ? FLUIDS.get(C.fluid) : FLUIDS.get("agua");
        WW = !"off".equals(C.hg) ? 165f : 300f;
        WH = WW * Hs / W;
        if (drG != null) drawSDF();
        buildClock(true);
        int nb = hasShapes() ? Math.max(1, Math.min(4, C.nshapes)) : 0;
        BS = C.size / 100f * WW * .5f * (nb > 1 ? ("recipiente".equals(C.mode) ? .58f : .72f) : 1f);
        bodies = new Body[nb];
        for (int k = 0; k < nb; k++) {
            Body b = new Body();
            b.x = WW * (k + 1) / (nb + 1);
            b.y = isContainer() ? WH * (nb > 2 ? (k % 2 == 1 ? .62f : .42f) : .52f) : WH * (.36f - (k % 2) * .08f);
            b.hx0 = b.x; b.hy0 = b.y;
            bodies[k] = b;
        }
        float shapeArea = nb > 0 ? shapeAreaK() * BS * BS : 0;
        float per = SPACING * SPACING * 1.6f;
        float fillA = isContainer() ? shapeArea * nb * C.fill / 100f * 1.25f : WW * WH * C.fill / 100f;
        boolean hgOn = !"off".equals(C.hg);
        nFull = Math.min(CAP, Math.round(WW * WH * .9f / 21f));
        int want = hgOn ? Math.min(CAP, Math.round(nFull * hgFrac())) : Math.min(3200, Math.max(60, Math.round(fillA / per)));
        float n0 = want / Math.max(1f, fillA);
        BM = Math.max(5f, shapeArea * n0 * ("hunde".equals(C.mode) ? 2.2f : .45f));
        int n = 0;
        boolean up = F.g < 0;
        for (int r = 0; n < want && r < 2000; r++) {
            float y = up ? 4 + r * SPACING : WH - 4 - r * SPACING;
            if (y < 2 || y > WH - 2) break;
            for (float x = 4 + (r % 2) * SPACING / 2; x < WW - 3 && n < want; x += SPACING) {
                if (nb > 0) { float d = sdfShapes(x, y); if (isContainer() ? d > -PR * 2 : d < PR * 2) continue; }
                if (hasStatic() && sdfStatic(x, y) < PR * 2) continue;
                px[n] = x + (rnd.nextFloat() - .5f) * .5f; py[n] = y; vx[n] = vy[n] = 0; n++;
            }
        }
        N = n;
        int light = Math.round(N * C.mix / 100f);
        for (int i = 0; i < N; i++) T[i] = (byte) (i >= N - light ? 1 : 0);
        gridCols = (int) Math.ceil(WW / H) + 1; gridRows = (int) Math.ceil(WH / H) + 1;
        cellStart = new int[gridCols * gridRows + 1]; cellCount = new int[gridCols * gridRows];
        hgAdd = hgRem = 0; draining = false; fullLevel = 0;
        creature = IDLE; morph = 0; nTaps = 0; shrink = 0;
    }

    float shapeAreaK() {
        switch (C.shape) {
            case "circulo": return (float) Math.PI;
            case "cuadro": return 2.96f;
            case "anillo": return 2.14f;
            case "corazon": return 2.4f;
            case "estrella": return 1.15f;
            case "triangulo": return 1.25f;
        }
        return 0;
    }

    // ---------------- distancias con signo ----------------
    static float dot2(float x, float y) { return x * x + y * y; }
    static float hypot(float x, float y) { return (float) Math.sqrt(x * x + y * y); }
    static float sign(float v) { return v > 0 ? 1 : v < 0 ? -1 : 0; }

    float sdfLocal(float x, float y, float s) {
        switch (C.shape) {
            case "circulo": return hypot(x, y) - s;
            case "cuadro": {
                float b = s * .86f, dx = Math.abs(x) - b, dy = Math.abs(y) - b;
                return hypot(Math.max(dx, 0), Math.max(dy, 0)) + Math.min(Math.max(dx, dy), 0);
            }
            case "anillo": return Math.abs(hypot(x, y) - s * .78f) - s * .22f;
            case "corazon": {
                float sc = s * 1.75f, X = Math.abs(x / sc), Y = -y / sc + .55f, d;
                if (Y + X > 1) d = (float) Math.sqrt(dot2(X - .25f, Y - .75f)) - (float) (Math.sqrt(2) / 4);
                else { float m = .5f * Math.max(X + Y, 0); d = (float) Math.sqrt(Math.min(dot2(X, Y - 1), dot2(X - m, Y - m))) * sign(X - Y); }
                return d * sc;
            }
            case "estrella": {
                float r = s, rf = .45f, k1x = .809016994375f, k1y = -.587785252292f, k2x = -k1x, k2y = k1y;
                float X = Math.abs(x), Y = -y;
                float t = 2 * Math.max(k1x * X + k1y * Y, 0); X -= t * k1x; Y -= t * k1y;
                t = 2 * Math.max(k2x * X + k2y * Y, 0); X -= t * k2x; Y -= t * k2y;
                X = Math.abs(X); Y -= r;
                float bax = rf * -k1y * r, bay = rf * k1x * r - r;
                float hh = Math.min(Math.max((X * bax + Y * bay) / (bax * bax + bay * bay), 0), 1);
                return hypot(X - bax * hh, Y - bay * hh) * sign(Y * bax - X * bay);
            }
            case "triangulo": {
                float r = s * .95f, k = (float) Math.sqrt(3);
                float X = Math.abs(x) - r, Y = -y + r / k - r * .2f;
                if (X + k * Y > 0) { float nx = (X - k * Y) / 2, ny = (-k * X - Y) / 2; X = nx; Y = ny; }
                X -= Math.min(Math.max(X, -2 * r), 0);
                return -hypot(X, Y) * sign(Y);
            }
        }
        return 1e9f;
    }
    float baseShape(float lx, float ly, float s) { return ghost() ? hypot(lx, ly) - s * .6f : sdfLocal(lx, ly, s); }
    float sdfBody(Body b, float x, float y) {
        if (ghost() && (creature == IDLE || creature == VUELTA)) return 1e9f;
        float dx = x - b.x, dy = y - b.y, c = (float) Math.cos(-b.a), s = (float) Math.sin(-b.a);
        float lx = dx * c - dy * s, ly = dx * s + dy * c;
        if (shrink > 0 && b == creatureBody()) {                                          // encogida hasta ser un píxel
            float k = scaleOf(b);
            float ds = baseShape(lx / k, ly / k, BS);
            if (morph > 0) ds += (sdfFish(lx / k, ly / k, BS) - ds) * morph;           // el pez crece desde un píxel
            ds *= k; float dc = hypot(lx, ly) - BS * k;
            return ds + (dc - ds) * Math.min(1, shrink * 1.4f);
        }
        float d = baseShape(lx, ly, BS);
        if (morph > 0 && b == creatureBody()) d += (sdfFish(lx, ly, BS) - d) * morph;   // la figura se deforma en pez
        return d;
    }
    float pixelR() { return Math.max(WW / cols, WH / rows) * .55f; }
    /** Escala de la figura: 1 normal, ~1 píxel al volar; al volver crece con un pequeño rebote. */
    float scaleOf(Body b) {
        if (b != creatureBody() || shrink <= 0) return 1f;
        float kMin = Math.min(1f, pixelR() / BS), k = 1 - shrink * (1 - kMin);
        if (creature == VUELTA) k *= 1 + .22f * (float) Math.sin(Math.PI * (1 - shrink)) * (1 - shrink);
        return k;
    }
    Body creatureBody() { return bodies.length > 0 && !isContainer() ? bodies[0] : null; }
    /** Fondo sin figura: la bola y el pez aparecen igual, pero en reposo no se ve nada. */
    boolean ghost() { return !hasShapes() && bodies.length > 0; }
    boolean isCreature(Body b) { return creature != IDLE && b == creatureBody(); }

    /** Pez mirando hacia +x: cuerpo ovalado que ondula y una cola que se mueve de lado a lado. */
    float sdfFish(float x, float y, float s) {
        float yb = y - .12f * s * (float) Math.sin(wag - x / s * 1.3f) * (x < 0 ? 1f : .35f);
        float a = s, bb = .58f * s;
        float dBody = (hypot(x / a, yb / bb) - 1) * Math.min(a, bb);
        float jx = -.82f * s, phi = .6f * (float) Math.sin(wag);
        float tx0 = x - jx, c = (float) Math.cos(-phi), sn = (float) Math.sin(-phi);
        float tx = tx0 * c - yb * sn, ty = tx0 * sn + yb * c, lt = .85f * s;
        float dTail = Math.max(Math.max(Math.abs(ty) - (-tx) * (.6f * s / lt), tx), -tx - lt) * .8f;
        return Math.min(dBody, dTail);
    }
    float sdfShapes(float x, float y) { float d = 1e9f; for (Body b : bodies) { float v = sdfBody(b, x, y); if (v < d) d = v; } return d; }

    // ---------------- reloj ----------------
    static final Map<Character, String[]> FONT = new HashMap<>();
    static final Map<Character, String[]> FONT_CLOSED = new HashMap<>();
    static {
        // H = hoyo (vacío, es la meta de la bola). Los números cerrados tienen una abertura para que la bola entre.
        FONT.put('0', new String[]{"01010", "10001", "10001", "10001", "10001", "10H01", "01110"});   // abierto arriba
        FONT.put('1', new String[]{"00100", "01100", "0H100", "00100", "00100", "00100", "01110"});   // hoyo bajo la bandera
        FONT.put('2', new String[]{"01110", "10001", "0H001", "00010", "00100", "01000", "11111"});
        FONT.put('3', new String[]{"11110", "00001", "00H01", "01110", "00001", "00001", "11110"});
        FONT.put('4', new String[]{"00010", "00110", "00010", "1H010", "11111", "00010", "00010"});   // diagonal abierta
        FONT.put('5', new String[]{"11111", "10000", "11110", "00001", "0H001", "10001", "01110"});
        FONT.put('6', new String[]{"00110", "01000", "10000", "11010", "10001", "1H001", "01110"});   // lazo abierto arriba
        FONT.put('7', new String[]{"11111", "000H1", "00010", "00100", "01000", "01000", "01000"});   // hoyo bajo la barra
        FONT.put('8', new String[]{"01110", "10001", "10001", "01110", "00001", "10H01", "01110"});   // lazo de abajo abierto
        FONT.put('9', new String[]{"01110", "10001", "10H01", "00111", "00001", "00010", "01100"});   // el 9 no se cierra
        FONT.put(':', new String[]{"0", "0", "1", "0", "1", "0", "0"});
        // números cerrados, sin huecos (fondo de pantalla: el hoyo es la cámara)
        String[][] cl = {
            {"01110", "10001", "10001", "10001", "10001", "10001", "01110"}, {"00100", "01100", "00100", "00100", "00100", "00100", "01110"},
            {"01110", "10001", "00001", "00010", "00100", "01000", "11111"}, {"11110", "00001", "00001", "01110", "00001", "00001", "11110"},
            {"00010", "00110", "01010", "10010", "11111", "00010", "00010"}, {"11111", "10000", "11110", "00001", "00001", "10001", "01110"},
            {"00110", "01000", "10000", "11110", "10001", "10001", "01110"}, {"11111", "00001", "00010", "00100", "01000", "01000", "01000"},
            {"01110", "10001", "10001", "01110", "10001", "10001", "01110"}, {"01110", "10001", "10001", "01111", "00001", "00010", "01100"}};
        for (int i = 0; i < 10; i++) FONT_CLOSED.put((char) ('0' + i), cl[i]);
        FONT_CLOSED.put(':', FONT.get(':'));
    }
    Map<Character, String[]> font() { return gameMode ? FONT : FONT_CLOSED; }
    Calendar nowT() {
        Calendar c = Calendar.getInstance();
        if (C.fast != 0) c.setTimeInMillis(fastStart + (System.nanoTime() - fastT0) / 1_000_000L * 720L);
        return c;
    }
    float dayFrac() { Calendar d = nowT(); return (d.get(Calendar.HOUR_OF_DAY) * 3600 + d.get(Calendar.MINUTE) * 60 + d.get(Calendar.SECOND) + d.get(Calendar.MILLISECOND) / 1000f) / 86400f; }
    public volatile float battery = 1; public volatile boolean charging;   // nivel de batería (modo "bateria")
    float hgFrac() { if ("bateria".equals(C.hg)) return battery; float f = dayFrac(); return "llenar".equals(C.hg) ? f : 1 - f; }
    String clockText() {
        Calendar t = nowT(); int hh = t.get(Calendar.HOUR_OF_DAY), mm = t.get(Calendar.MINUTE);
        if (C.c24 == 0) { hh = hh % 12; if (hh == 0) hh = 12; }
        return (C.c24 != 0 ? String.format("%02d", hh) : String.valueOf(hh)) + ":" + String.format("%02d", mm);
    }
    // animación al desbloquear: los números de abajo se sueltan y flotan hasta arriba
    float[] ckBoxes = new float[0]; int[] ckBoxGlyph = new int[0]; float ckY0, ckFpx, ckFpy; int ckGlyphs;
    boolean clockAnim; float animT, animFromDY; float[] animJx, animJy, animDelay; byte[] animMask;
    static final float ANIM_DUR = 1.8f;
    public synchronized void setClockBottom(boolean b) {
        if (b == clockBottom) return;
        float fromY0 = ckY0; boolean had = ckOn && ckBoxes.length > 0;
        clockBottom = b; buildClock(true);
        if (!b && had && fromY0 > ckY0) {                       // se desbloqueó: de abajo hacia arriba
            animFromDY = fromY0 - ckY0; animT = 0; clockAnim = true;
            int nb = ckBoxes.length / 2;
            animJx = new float[nb]; animJy = new float[nb];
            for (int i = 0; i < nb; i++) { float a = rnd.nextFloat() * 6.283f, m = .4f + rnd.nextFloat() * .6f; animJx[i] = (float) Math.cos(a) * m; animJy[i] = (float) Math.sin(a) * m; }
            animDelay = new float[ckGlyphs];
            for (int g = 0; g < ckGlyphs; g++) animDelay[g] = g * .13f + rnd.nextFloat() * .1f;
        } else clockAnim = false;
    }
    /** 0 de día, 1 de noche (22:00–6:00), con una hora de transición a cada lado. */
    float nightFactor() {
        Calendar t = nowT(); float h = t.get(Calendar.HOUR_OF_DAY) + t.get(Calendar.MINUTE) / 60f;
        if (h >= 22 || h < 6) return 1;
        if (h >= 21) return h - 21;
        if (h < 7) return 7 - h;
        return 0;
    }
    /** Cuánto se está moviendo la escena (para bajar los cuadros por segundo en reposo y ahorrar batería). */
    public synchronized float activity() {
        float s = 0; int n = 0;
        for (int i = 0; i < N; i += 6) { s += Math.abs(vx[i]) + Math.abs(vy[i]); n++; }
        float a = n > 0 ? s / n : 0;
        if (ballSt != B_NONE || fishOn || fishDue > 0 || wpScreen > 0 || wpBack > 0 || creature != IDLE || clockAnim || touching || dropping || rippleT > 0 || heartT > 0 || goalT > 0) a += 10;
        if (!"off".equals(C.hg) && (C.flow > 0 || charging) ) a += 10;
        if (hypot(gx - sgx * C.grav / 100f, gy - sgy * C.grav / 100f) > .01f) a += 10;   // el cel se está inclinando
        return a;
    }
    static float easeInOut(float p) { return p < .5f ? 4 * p * p * p : 1 - (float) Math.pow(-2 * p + 2, 3) / 2; }
    /** Marca los LEDs de la hora en su posición animada (cada píxel de la fuente es una caja de fpx x fpy). */
    void markAnimatedClock() {
        int n = cols * rows;
        if (animMask == null || animMask.length != n) animMask = new byte[n];
        java.util.Arrays.fill(animMask, (byte) 0);
        float lw = WW / cols, lh = WH / rows, hbx = ckFpx * .5f, hby = ckFpy * .5f, fp = Math.max(ckFpx, ckFpy);
        if (animJx == null || animJx.length < ckBoxes.length / 2) { clockAnim = false; return; }   // cambió el minuto en plena animación
        for (int i = 0, k = 0; k < ckBoxes.length; i++, k += 2) {
            int g = Math.min(ckBoxGlyph[i], animDelay.length - 1);
            float p = Math.max(0, Math.min(1, (animT - animDelay[g]) / ANIM_DUR)), e = easeInOut(p), lift = (float) Math.sin(Math.PI * p);
            float sway = fp * .9f * lift * (float) Math.sin(p * Math.PI * 3 + g * 1.3f);          // ondula de lado mientras sube
            float bx = ckBoxes[k] + sway + animJx[i] * fp * .7f * lift;                              // los píxeles se sueltan un poco
            float by = ckBoxes[k + 1] + animFromDY * (1 - e) + animJy[i] * fp * .5f * lift;
            int x0 = (int) Math.ceil((bx - hbx) / lw - .5f), x1 = (int) Math.floor((bx + hbx) / lw - .5f);
            int y0 = (int) Math.ceil((by - hby) / lh - .5f), y1 = (int) Math.floor((by + hby) / lh - .5f);
            if (x1 < x0) x1 = x0; if (y1 < y0) y1 = y0;
            for (int y = Math.max(0, y0); y <= Math.min(rows - 1, y1); y++)
                for (int x = Math.max(0, x0); x <= Math.min(cols - 1, x1); x++) animMask[y * cols + x] = 1;
        }
    }
    public void buildClock(boolean force) {
        ckOn = C.clock != 0;
        if (!ckOn) { ckD = null; holes = new float[0]; colonX = -1; return; }
        String txt = clockText(), key = txt + "|" + C.holes + "|" + C.csize + "|" + WH + "|" + C.c24 + "|" + cols + "x" + rows + "|" + clockBottom;
        if (!force && key.equals(ckKey)) return;
        ckKey = key;
        int fw = 0; for (char ch : txt.toCharArray()) fw += font().get(ch)[0].length() + 1; fw -= 1;
        float lw = WW / cols, lh = WH / rows;
        float fpWant = Math.min(WW * (C.csize / 100f) * .92f / fw, WH * .16f / 7);
        int nl = Math.max(1, Math.round(fpWant / lw));
        while (nl > 1 && fw * nl * lw > WW * .97f) nl--;              // la hora nunca se sale de la pantalla
        float fpx = nl * lw, fpy = nl * lh;
        float x0 = Math.round((WW - fw * fpx) / 2 / lw) * lw;
        float y0 = Math.round((clockBottom ? WH * .86f - 7 * fpy : WH * .2f) / lh) * lh;
        float[] hl = new float[40]; int nh = 0;
        float[] boxes = new float[400]; int nbx = 0; float[] segs = new float[160]; int nsg = 0; float cx = x0; int[] bg = new int[200];
        int nTxt = txt.length();
        for (int ci = 0; ci < nTxt; ci++) {
            char ch = txt.charAt(ci);
            boolean holeHere = "todos".equals(C.holes) || ("minutos".equals(C.holes) ? ci >= nTxt - 2 : ci == nTxt - 1);
            String[] g = font().get(ch);
            for (int r = 0; r < 7; r++) for (int c = 0; c < g[r].length(); c++) {
                char k = g[r].charAt(c);
                if (k == '1' && nbx < boxes.length - 1) { bg[nbx / 2] = ci; boxes[nbx++] = cx + (c + .5f) * fpx; boxes[nbx++] = y0 + (r + .5f) * fpy; }
                if (k == 'H' && holeHere && nh < hl.length - 1) { hl[nh++] = cx + (c + .5f) * fpx; hl[nh++] = y0 + (r + .5f) * fpy; }
                // diagonal de LEDs que solo se tocan por la punta (7, cola del 9, esquinas del 3...): para la bola es una rampa lisa,
                // no una escalera con rendijas donde se encaja. Si la rendija es un hoyo, se deja tal cual.
                if (k == '1' && nl >= 2 && r < 6 && nsg < segs.length - 4) for (int dc = -1; dc <= 1; dc += 2) {
                    int c2 = c + dc; if (c2 < 0 || c2 >= g[r + 1].length() || g[r + 1].charAt(c2) != '1') continue;
                    char a1 = g[r].charAt(c2), a2 = g[r + 1].charAt(c);
                    if (a1 == '1' || a2 == '1' || a1 == 'H' || a2 == 'H') continue;
                    segs[nsg++] = cx + (c + .5f) * fpx; segs[nsg++] = y0 + (r + .5f) * fpy; segs[nsg++] = cx + (c2 + .5f) * fpx; segs[nsg++] = y0 + (r + 1.5f) * fpy;
                }
            }
            if (ch == ':') { colonX = cx + .5f * fpx; colonY = y0 + 4.5f * fpy; colonH = fpy * .5f; }   // punto de abajo de los dos puntos
            cx += (g[0].length() + 1) * fpx;
        }
        int gw = (int) Math.ceil(WW / ckRes) + 1, gh = (int) Math.ceil(WH / ckRes) + 1;
        float hbx = fpx * .5f, hby = fpy * .5f, rampR = Math.min(fpx, fpy) * .7f;
        float[] d = new float[gw * gh];
        float bx0 = x0 - fpx * 4, bx1 = x0 + fw * fpx + fpx * 4, by0 = y0 - fpy * 4, by1 = y0 + 7 * fpy + fpy * 4;
        for (int j = 0; j < gh; j++) for (int i = 0; i < gw; i++) {
            float x = i * ckRes, y = j * ckRes;
            if (x < bx0 || x > bx1 || y < by0 || y > by1) { d[j * gw + i] = 99; continue; }
            float m = 99;
            for (int k = 0; k < nbx; k += 2) {
                float qx = Math.abs(x - boxes[k]) - hbx, qy = Math.abs(y - boxes[k + 1]) - hby;
                float v = hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0);
                if (v < m) m = v;
            }
            for (int k = 0; k < nsg; k += 4) {                 // rampas de las diagonales
                float ax = segs[k], ay = segs[k + 1], ex = segs[k + 2] - ax, ey = segs[k + 3] - ay;
                float t = Math.max(0, Math.min(1, ((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey)));
                float v = hypot(x - ax - ex * t, y - ay - ey * t) - rampR;
                if (v < m) m = v;
            }
            d[j * gw + i] = m;
        }
        ckGw = gw; ckGh = gh; ckD = d;
        holes = java.util.Arrays.copyOf(hl, nh); holeHX = fpx * .5f; holeHY = fpy * .5f;
        ckBoxes = java.util.Arrays.copyOf(boxes, nbx); ckBoxGlyph = java.util.Arrays.copyOf(bg, nbx / 2); ckY0 = y0; ckFpx = fpx; ckFpy = fpy; ckGlyphs = nTxt;
    }
    float sdfClock(float x, float y) {
        if (ckD == null) return 99;
        float fx = x / ckRes, fy = y / ckRes;
        int i = (int) Math.floor(fx), j = (int) Math.floor(fy);
        if (i < 0) i = 0; else if (i > ckGw - 2) i = ckGw - 2;
        if (j < 0) j = 0; else if (j > ckGh - 2) j = ckGh - 2;
        float tx = Math.min(1, Math.max(0, fx - i)), ty = Math.min(1, Math.max(0, fy - j));
        int w = ckGw, o = j * w + i;
        return (ckD[o] * (1 - tx) + ckD[o + 1] * tx) * (1 - ty) + (ckD[o + w] * (1 - tx) + ckD[o + w + 1] * tx) * ty;
    }

    // ---------------- dibujo ----------------
    void drawFit() {
        drG = null; drD = null; drAny = false;
        if (C.draw == null) return;
        byte[] g = new byte[cols * rows];
        for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
            int sy = Math.min(C.drawR - 1, (int) Math.floor((y + .5f) * C.drawR / rows));
            int sx = Math.min(C.drawC - 1, (int) Math.floor((x + .5f) * C.drawC / cols));
            g[y * cols + x] = C.draw[sy * C.drawC + sx];
        }
        drG = g; drD = new float[cols * rows];
    }
    void drawSDF() {
        drAny = false;
        if (drG == null) return;
        int n = cols * rows;
        for (int i = 0; i < n; i++) if (drG[i] != 0) { drAny = true; break; }
        if (!drAny) return;
        float lw = WW / cols, lh = WH / rows, dg = hypot(lw, lh), half = Math.min(lw, lh) * .5f;
        float[] dOut = chamfer((byte) 1, lw, lh, dg), dIn = chamfer((byte) 0, lw, lh, dg);
        for (int i = 0; i < n; i++) drD[i] = drG[i] != 0 ? -(Math.min(dIn[i], 60) - half) : Math.min(dOut[i], 60) - half;
    }
    float[] chamfer(byte want, float lw, float lh, float dg) {
        int n = cols * rows; float[] d = new float[n];
        for (int i = 0; i < n; i++) d[i] = drG[i] == want ? 0 : 1e6f;
        for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
            int i = y * cols + x; float v = d[i];
            if (x > 0) v = Math.min(v, d[i - 1] + lw);
            if (y > 0) { v = Math.min(v, d[i - cols] + lh); if (x > 0) v = Math.min(v, d[i - cols - 1] + dg); if (x < cols - 1) v = Math.min(v, d[i - cols + 1] + dg); }
            d[i] = v;
        }
        for (int y = rows - 1; y >= 0; y--) for (int x = cols - 1; x >= 0; x--) {
            int i = y * cols + x; float v = d[i];
            if (x < cols - 1) v = Math.min(v, d[i + 1] + lw);
            if (y < rows - 1) { v = Math.min(v, d[i + cols] + lh); if (x < cols - 1) v = Math.min(v, d[i + cols + 1] + dg); if (x > 0) v = Math.min(v, d[i + cols - 1] + dg); }
            d[i] = v;
        }
        return d;
    }
    float sdfDraw(float x, float y) {
        if (!drAny) return 99;
        float fx = x / (WW / cols) - .5f, fy = y / (WH / rows) - .5f;
        int i = (int) Math.floor(fx), j = (int) Math.floor(fy);
        if (i < 0) i = 0; else if (i > cols - 2) i = cols - 2;
        if (j < 0) j = 0; else if (j > rows - 2) j = rows - 2;
        float tx = Math.min(1, Math.max(0, fx - i)), ty = Math.min(1, Math.max(0, fy - j));
        int o = j * cols + i;
        return (drD[o] * (1 - tx) + drD[o + 1] * tx) * (1 - ty) + (drD[o + cols] * (1 - tx) + drD[o + cols + 1] * tx) * ty;
    }
    boolean hasStatic() { return ckOn || drAny; }
    float sdfStatic(float x, float y) { float a = ckOn && !clockAnim ? sdfClock(x, y) : 99, b = drAny ? sdfDraw(x, y) : 99; return Math.min(a, b); }

    // ---------------- paso de simulación ----------------
    void buildGrid() {
        java.util.Arrays.fill(cellCount, 0);
        for (int i = 0; i < N; i++) {
            int cx = (int) (px[i] / H), cy = (int) (py[i] / H);
            cx = cx < 0 ? 0 : cx >= gridCols ? gridCols - 1 : cx; cy = cy < 0 ? 0 : cy >= gridRows ? gridRows - 1 : cy;
            int c = cy * gridCols + cx; pCell[i] = c; cellCount[c]++;
        }
        int s = 0;
        for (int c = 0; c < cellCount.length; c++) { cellStart[c] = s; s += cellCount[c]; cellCount[c] = 0; }
        cellStart[cellCount.length] = s;
        for (int i = 0; i < N; i++) { int c = pCell[i]; cellIdx[cellStart[c] + cellCount[c]++] = i; }
    }

    void bodyWalls(Body b) {
        float R = BS * ("cuadro".equals(C.shape) ? 1.15f : 1f) * scaleOf(b);
        if (b.x < R) { b.x = R; b.vx = Math.abs(b.vx) * .4f; } else if (b.x > WW - R) { b.x = WW - R; b.vx = -Math.abs(b.vx) * .4f; }
        if (b.y < R) { b.y = R; b.vy = Math.abs(b.vy) * .4f; } else if (b.y > WH - R) { b.y = WH - R; b.vy = -Math.abs(b.vy) * .4f; }
        if (hasStatic() && !isContainer() && !((creature == PEZ || creature == CAMARA) && b == creatureBody())) {   // el pez nada por detrás de la hora: no se atrapa en sus huecos
            float d = sdfStatic(b.x, b.y);
            if (d < R * .9f) {
                float e = 2, nx = sdfStatic(b.x + e, b.y) - sdfStatic(b.x - e, b.y), ny = sdfStatic(b.x, b.y + e) - sdfStatic(b.x, b.y - e);
                float l = hypot(nx, ny); if (l == 0) l = 1; nx /= l; ny /= l;
                float pen = Math.min(4, R * .9f - d); b.x += nx * pen; b.y += ny * pen;
                float vn = b.vx * nx + b.vy * ny; if (vn < 0) { b.vx -= 1.4f * vn * nx; b.vy -= 1.4f * vn * ny; }
            }
        }
    }

    static final int NBMAX = 256;
    final int[] nb = new int[NBMAX]; final float[] nq = new float[NBMAX], ndx = new float[NBMAX], ndy = new float[NBMAX];

    void step(float dt) {
        float fg = F.g, damp = F.damp;
        for (int i = 0; i < N; i++) {
            float g = T[i] != 0 ? fg * LIGHT_G : fg;
            vx[i] = (vx[i] + gx * g * dt) * damp; vy[i] = (vy[i] + gy * g * dt) * damp;
            ox[i] = px[i]; oy[i] = py[i];
            px[i] += vx[i] * dt; py[i] += vy[i] * dt;
        }
        boolean dyn = isDynamic();
        for (Body b : bodies) {
            if (isCreature(b) && !b.drag) { creatureStep(b, dt); continue; }
            if (b.drag) {
                float dx = (b.tx - b.x) * .5f, dy = (b.ty - b.y) * .5f, m = hypot(dx, dy);
                float cap = b == creatureBody() ? 8 : 3;   // la figura sigue al dedo de cerca
                if (m > cap) { dx *= cap / m; dy *= cap / m; }
                b.x += dx; b.y += dy; b.vx = dx / dt; b.vy = dy / dt;
            } else if (dyn) {
                b.vx = (b.vx + gx * dt) * .997f; b.vy = (b.vy + gy * dt) * .997f;
                float m = hypot(b.vx, b.vy); if (m > 7) { b.vx *= 7 / m; b.vy *= 7 / m; }
                b.x += b.vx * dt; b.y += b.vy * dt; b.a += b.w * dt; b.w *= .985f;
            } else { b.vx = b.vy = 0; }
        }
        if (dyn && bodies.length > 1) {
            float minD = BS * 1.85f;
            for (int a = 0; a < bodies.length; a++) for (int c = a + 1; c < bodies.length; c++) {
                Body A = bodies[a], Bb = bodies[c];
                float dx = Bb.x - A.x, dy = Bb.y - A.y, d = hypot(dx, dy); if (d == 0) d = .01f;
                if (d >= minD) continue;
                dx /= d; dy /= d; float pen = minD - d;
                int fa = A.drag || isCreature(A) ? 0 : 1, fb = Bb.drag || isCreature(Bb) ? 0 : 1, sum = fa + fb; if (sum == 0) continue;
                A.x -= dx * pen * fa / sum; A.y -= dy * pen * fa / sum; Bb.x += dx * pen * fb / sum; Bb.y += dy * pen * fb / sum;
                float rv = (Bb.vx - A.vx) * dx + (Bb.vy - A.vy) * dy;
                if (rv < 0) {
                    float j = -1.5f * rv / sum;
                    A.vx -= dx * j * fa; A.vy -= dy * j * fa; Bb.vx += dx * j * fb; Bb.vy += dy * j * fb;
                    A.w += (rnd.nextFloat() - .5f) * .02f * fa; Bb.w += (rnd.nextFloat() - .5f) * .02f * fb;
                }
            }
        }
        for (Body b : bodies) bodyWalls(b);

        buildGrid();
        float dt2 = dt * dt, K = F.k, KN = F.kn, REST = F.rest, minP = F.minP, h2 = H * H;
        boolean mixOn = C.mix > 0;
        for (int i = 0; i < N; i++) {
            float xi = px[i], yi = py[i]; byte ti = T[i];
            int c = pCell[i], cx = c % gridCols, cy = c / gridCols;
            float rho = 0, rhoN = 0, sw = 0, svx = 0, svy = 0; int n = 0;
            for (int yy = cy - 1; yy <= cy + 1; yy++) {
                if (yy < 0 || yy >= gridRows) continue;
                for (int xx = cx - 1; xx <= cx + 1; xx++) {
                    if (xx < 0 || xx >= gridCols) continue;
                    int cc = yy * gridCols + xx;
                    for (int k = cellStart[cc], e = cellStart[cc + 1]; k < e; k++) {
                        int j = cellIdx[k]; if (j == i) continue;
                        float dx = px[j] - xi, dy = py[j] - yi, d2 = dx * dx + dy * dy;
                        if (d2 >= h2 || n >= NBMAX) continue;
                        float d = (float) Math.sqrt(d2) + 1e-6f, q = 1 - d / H;
                        rho += q * q; rhoN += q * q * q;
                        if (T[j] == ti) { sw += q; svx += q * vx[j]; svy += q * vy[j]; }
                        nb[n] = j; nq[n] = q; ndx[n] = dx / d; ndy[n] = dy / d; n++;
                    }
                }
            }
            if (sw > 0) { avx[i] = svx / sw; avy[i] = svy / sw; } else { avx[i] = vx[i]; avy[i] = vy[i]; }
            float P = K * (rho - REST); if (P < minP) P = minP;
            float PN = KN * rhoN, Pcross = Math.max(P, 0) + K * .25f;
            float mi = ti != 0 ? LIGHT_M : 1f;
            float sx = 0, sy = 0;
            for (int m = 0; m < n; m++) {
                float q = nq[m]; int j = nb[m];
                boolean same = !mixOn || T[j] == ti;
                float D = dt2 * ((same ? P : Pcross) * q + PN * q * q) * .5f * H;
                float wj = 1, wi = 1;
                if (!same) { float mj = T[j] != 0 ? LIGHT_M : 1f; wj = 2 * mi / (mi + mj); wi = 2 * mj / (mi + mj); }
                float ddx = ndx[m] * D, ddy = ndy[m] * D;
                px[j] += ddx * wj; py[j] += ddy * wj; sx -= ddx * wi; sy -= ddy * wi;
            }
            px[i] += sx; py[i] += sy;
        }
        // figuras
        if (bodies.length > 0) {
            boolean cont = isContainer();
            float share = (1 / BM) / (1 + 1 / BM), lim = BS * 1.6f + 4, e = .6f;
            for (Body b : bodies) { b.dx = 0; b.dy = 0; b.da = 0; }
            for (int i = 0; i < N; i++) {
                if (cont) {
                    Body best = null; float bd = 1e9f;
                    for (Body b : bodies) { float d = sdfBody(b, px[i], py[i]); if (d < bd) { bd = d; best = b; } }
                    float pen = bd + PR; if (pen <= 0 || best == null) continue;
                    float nx = sdfBody(best, px[i] + e, py[i]) - sdfBody(best, px[i] - e, py[i]);
                    float ny = sdfBody(best, px[i], py[i] + e) - sdfBody(best, px[i], py[i] - e);
                    float nl = hypot(nx, ny); if (nl == 0) nl = 1; float p = Math.min(12, pen);
                    px[i] -= nx / nl * p; py[i] -= ny / nl * p;
                    continue;
                }
                for (Body b : bodies) {
                    if (Math.abs(px[i] - b.x) > lim || Math.abs(py[i] - b.y) > lim) continue;
                    float d = sdfBody(b, px[i], py[i]), pen = PR - d;
                    if (pen <= 0) continue;
                    float nx = sdfBody(b, px[i] + e, py[i]) - sdfBody(b, px[i] - e, py[i]);
                    float ny = sdfBody(b, px[i], py[i] + e) - sdfBody(b, px[i], py[i] - e);
                    float nl = hypot(nx, ny); if (nl == 0) nl = 1; nx /= nl; ny /= nl;
                    if (pen > 12) pen = 12;
                    boolean moves = dyn && !b.drag && !isCreature(b); float sp = moves ? share : 0;
                    px[i] += nx * pen * (1 - sp); py[i] += ny * pen * (1 - sp);
                    if (moves) {
                        float fx = -nx * pen * sp, fy = -ny * pen * sp;
                        b.dx += fx; b.dy += fy; b.da += ((px[i] - b.x) * fy - (py[i] - b.y) * fx) / (BS * BS * .5f);
                    }
                }
            }
            if (dyn) for (Body b : bodies) if (!b.drag && !isCreature(b)) {
                b.x += b.dx; b.y += b.dy; b.vx += b.dx / dt * .5f; b.vy += b.dy / dt * .5f;
                b.w += b.da * .5f; if (b.w > .15f) b.w = .15f; else if (b.w < -.15f) b.w = -.15f;
            }
        }
        // reloj y dibujo
        if (hasStatic()) {
            for (int i = 0; i < N; i++) {
                float d = sdfStatic(px[i], py[i]); if (d >= PR) continue;
                float e = 1.5f;
                float nx = sdfStatic(px[i] + e, py[i]) - sdfStatic(px[i] - e, py[i]), ny = sdfStatic(px[i], py[i] + e) - sdfStatic(px[i], py[i] - e);
                float nl = hypot(nx, ny); if (nl == 0) nl = 1; float p = Math.min(10, PR - d);
                px[i] += nx / nl * p; py[i] += ny / nl * p;
            }
        }
        float visc = F.visc;
        for (int i = 0; i < N; i++) {
            if (px[i] < PR) px[i] = PR + rnd.nextFloat() * .01f; else if (px[i] > WW - PR) px[i] = WW - PR - rnd.nextFloat() * .01f;
            if (py[i] < PR) py[i] = PR + rnd.nextFloat() * .01f; else if (py[i] > WH - PR) py[i] = WH - PR - rnd.nextFloat() * .01f;
            float nvx = (px[i] - ox[i]) / dt, nvy = (py[i] - oy[i]) / dt;
            float vs = T[i] != 0 ? Math.min(1, visc + .08f) : visc;
            nvx += (avx[i] - nvx) * vs; nvy += (avy[i] - nvy) * vs;
            float sp = nvx * nvx + nvy * nvy;
            if (sp > 64) { float f = 8 / (float) Math.sqrt(sp); nvx *= f; nvy *= f; }
            vx[i] = nvx; vy[i] = nvy;
        }
    }

    // ---------------- criatura ----------------
    /** Un toque (atrás o sobre la figura). Toques seguidos: al 3.º péndulo, desde el 4.º pez. */
    int burst = 0; long burstStart, lastTapMs = -10_000; public float tapShow = 0;
    /**
     * Toques en la pantalla (con cualquier dedo o combinación de dedos), como Spider-Man:
     * 1) toque en la figura: se activa; 2) toque en cualquier punto: dispara una telaraña y se ancla ahí;
     * 3) agarrar la figura, jalar y soltar: sale disparada (más estiras, más fuerza) y rebota.
     */
    int sBurst; long sStart, sLast = -10_000;
    /** Toques en la pantalla: con la figura convertida en píxel, 3 toques seguidos la vuelven anillo. */
    public synchronized boolean screenTap(int fingers, long tMs, float sx, float sy) {
        Body b = creatureBody();
        if (b == null) return false;
        if (!gameMode) { wpTap(true); return false; }            // fondo: se cuentan y se deciden al terminar la serie
        boolean ball = creature == BALA || creature == PAUSA || creature == TELA || creature == PENDULO;
        if (!ball) return false;                                  // con el anillo quieto los toques no hacen nada (dos dedos: otra combinación)
        if (tMs - sLast > 1300) { sBurst = 0; sStart = tMs; }
        sBurst++; sLast = tMs; burst = sBurst; tapShow = 1.6f;
        if (sBurst >= 3) { toRing(b); sBurst = 0; }
        return true;
    }
    // Fondo de pantalla: los toques se cuentan y, tras una pausa corta, 3 = pez y 4 = bola (lo mismo otra vez = anillo).
    int wpScreen, wpBack; long wpScreenT, wpBackT;
    void wpTap(boolean screen) {
        long t = System.nanoTime() / 1_000_000L; tapShow = 1.6f; flash = .4f;
        if (screen) { if (t - wpScreenT > 900) wpScreen = 0; wpScreen++; wpScreenT = t; burst = wpScreen; }
        else { if (t - wpBackT > 900) wpBack = 0; wpBack++; wpBackT = t; burst = wpBack; }
    }
    void wpResolve() {
        long t = System.nanoTime() / 1_000_000L;
        if (wpScreen > 0 && t - wpScreenT > 550) { wpGesture(wpScreen); wpScreen = 0; }
        if (wpBack > 0 && t - wpBackT > 550) { wpGesture(wpBack); wpBack = 0; }
    }
    void wpGesture(int n) {                                       // toques atrás: 3 = la bola a la mitad de la pantalla, 4 = el pez vuelve a la cámara
        if (n == 3) spawnBall(W * .5f, Hs * .45f);
        else if (n == 4) cameraGesture();
    }
    /** Bola que rueda con la inclinación del cel por encima de la hora (sin hoyos ni puntaje en el fondo). */
    void toggleBall(Body b) {
        if (creature == BALA) { toRing(b); return; }
        creature = BALA; restT = 0; armed = false; b.vx = b.vy = 0; flash = 1;
        g0x = gx; g0y = gy;                                       // como tengas el cel ahora cuenta como plano
    }
    // ---------- la cámara del cel es el hoyo ----------
    float camSX = -1, camSY, camSR;                              // en píxeles de pantalla
    int camNext; float camT;
    public synchronized void setCamera(float sx, float sy, float sr) { camSX = sx; camSY = sy; camSR = sr; }
    float camX() { return camSX >= 0 ? toWX(camSX) : WW / 2; }
    float camY() { return camSX >= 0 ? toWY(camSY) : WH * .025f; }
    float camR() { return camSX >= 0 ? Math.max(toWX(camSR), pixelR() * 1.5f) : pixelR() * 2.5f; }
    // =====================================================================================
    // Fondo de pantalla: una bola y un pez que existen por su cuenta. Nada aparece de la nada:
    // la bola sale disparada del puerto de carga, entra por la cámara; el pez nace en la cámara,
    // crece comiendo fluido (de 5 LEDs a su tamaño completo en unos 30 min) y saca la bola del hoyo.
    // =====================================================================================
    static final int B_NONE = 0, B_LAUNCH = 1, B_FREE = 2, B_HOLE = 3, B_CARRY = 4;
    static final int F_OUT = 0, F_SWIM = 1, F_EAT = 2, F_FETCH = 3, F_CARRY = 4, F_HOME = 5;
    public int ballSt = B_NONE; float bX, bY, bVX, bVY, bT;            // la bola
    public boolean fishOn; int fishSt; float fX, fY, fHead, fWag, fT, fishDue;   // el pez
    public float fishGrow; long fishBorn, nextMeal; float eatX, eatY;
    float hX = -1, hY = -1;                                          // la huella: donde pediste la bola
    // puntaje de cada tiro (desde que sale la bola hasta que entra por la cámara): empieza en 1000,
    // cada choque con los números resta 40 y cada segundo resta 10
    public float wpPts = -1; public boolean wpDone; float hitCool;
    void newRound() { wpPts = 1000; wpDone = false; }
    boolean ballInFluid;
    /** Salpicadura: el fluido alrededor del impacto sale hacia arriba (contra la gravedad) y hacia los lados; unas gotas saltan. */
    void splash(float x, float y, float speed, float ivx, float ivy) {
        float g = Math.max(.01f, hypot(gx, gy)), ux = -gx / g, uy = -gy / g, sg = F.g < 0 ? -1 : 1;
        ux *= sg; uy *= sg;
        float R = ledW() * (2.2f + Math.min(3, speed * .35f)), k = Math.min(1.6f, .25f + speed * .12f);
        for (int i = 0; i < N; i++) {
            float dx = px[i] - x, dy = py[i] - y, d = hypot(dx, dy);
            if (d < R && d > .01f) {
                float f = (1 - d / R) * k * 4, side = (dx * -uy + dy * ux);           // a los lados y hacia arriba
                vx[i] += ux * f * (1.2f + rnd.nextFloat()) + (-uy) * Math.signum(side) * f * .6f + ivx * .15f;
                vy[i] += uy * f * (1.2f + rnd.nextFloat()) + ux * Math.signum(side) * f * .6f + ivy * .15f;
            }
        }
    }
    boolean wantDeliver;
    float ledW() { return Math.max(WW / cols, WH / rows); }
    float ballR() { return ledW() * .45f; }
    float fishSMax() { return Math.min(C.size / 100f * WW * .5f, WW * .11f); }
    float fishS() { float mn = 5 * WW / cols / 2.67f; return mn + (Math.max(mn, fishSMax()) - mn) * fishGrow; }

    /** Tres toques con un dedo: pides la bola en ese lugar. */
    public synchronized void spawnBall(float sx, float sy) {
        hX = Math.max(2, Math.min(WW - 2, toWX(sx))); hY = Math.max(2, Math.min(WH - 2, toWY(sy)));
        if (fishOn && (ballSt == B_HOLE || ballSt == B_FREE)) { fishSt = F_FETCH; wantDeliver = true; fT = 0; return; }   // el pez te la trae
        if (ballSt == B_HOLE) return;                                // está en la cámara y aún no hay pez: ya va a salir
        if (ballSt == B_CARRY) { wantDeliver = true; return; }
        if (ballSt == B_FREE) { launch(bX, bY); return; }            // la bola ya está afuera: un golpe hacia la huella
        bX = WW / 2; bY = WH - ballR() - .5f;                        // sale del puerto de carga
        launch(bX, bY); newRound();
    }
    /** Lanza la bola para que suba hasta la altura de la huella (según la inclinación, sale más o menos fuerte). */
    void launch(float ox, float oy) {
        float ax = gx * 1.3f, ay = gy * 1.3f, g = hypot(ax, ay);
        float dx = hX - ox, dy = hY - oy;
        ballSt = B_LAUNCH; bT = 0; bX = ox; bY = oy;
        if (g < .02f) { bVX = dx / 50; bVY = dy / 50; return; }
        float ux = ax / g, uy = ay / g, along = dx * ux + dy * uy, h = -along + ledW() * 1.5f;   // un poco más alto: luego cae a la huella
        if (h < ledW()) { bVX = dx / 40; bVY = dy / 40; return; }
        float t = (float) Math.sqrt(2 * h / g);
        float px2 = dx - ux * along, py2 = dy - uy * along;           // desplazamiento de lado
        bVX = px2 / t - ux * g * t; bVY = py2 / t - uy * g * t;
    }
    /** Tres toques con dos dedos: el pez vuelve a meterse por la cámara (y se lleva lo que tenga en la boca). */
    public synchronized void cameraGesture() {
        if (fishOn) { fishSt = F_HOME; fT = 0; }
    }

    void lifeStep() {
        float dt = 1f, sec = 1 / 60f, now = tClock;
        // ---- bola ----
        if (ballSt == B_LAUNCH || ballSt == B_FREE) {
            bT += sec; hitCool -= sec;
            if (wpPts > 0 && !wpDone) wpPts = Math.max(0, wpPts - 10 * sec);
            float ax = gx * 1.3f, ay = gy * 1.3f;
            boolean launching = ballSt == B_LAUNCH;
            if (launching && (bVX * ax + bVY * ay > 0 || bT > 3)) { ballSt = B_FREE; launching = false; }   // ya va cayendo
            if (N > 0) {
                float rr0 = ledW() * 1.6f; int n0 = 0;
                for (int i = 0; i < N && n0 < 3; i++) { float ddx = px[i] - bX, ddy = py[i] - bY; if (ddx * ddx + ddy * ddy < rr0 * rr0) n0++; }
                boolean inF = n0 >= 3;
                if (inF && !ballInFluid && bT > .3f) splash(bX, bY, hypot(bVX, bVY), bVX, bVY);   // cae al fluido: salpica
                ballInFluid = inF;
            }
            if (!launching && N > 0) {                                // flota y la corriente la arrastra
                float rr = ledW() * 1.6f, sx = 0, sy = 0; int n = 0;
                for (int i = 0; i < N; i++) { float ddx = px[i] - bX, ddy = py[i] - bY; if (ddx * ddx + ddy * ddy < rr * rr) { sx += vx[i]; sy += vy[i]; n++; } }
                if (n > 0) {
                    float k = Math.min(1, n / 5f), sg = F.g < 0 ? -1 : 1;
                    ax -= gx * 1.9f * k * sg; ay -= gy * 1.9f * k * sg;
                    bVX += (sx / n - bVX) * .1f * k; bVY += (sy / n - bVY) * .1f * k;
                }
            }
            float damp = launching ? .9995f : .988f;
            bVX = (bVX + ax * dt) * damp; bVY = (bVY + ay * dt) * damp;
            float sp = hypot(bVX, bVY), cap = launching ? 40 : 10; if (sp > cap) { bVX *= cap / sp; bVY *= cap / sp; sp = cap; }
            float r = ballR(), rest = .5f;
            int nsub = Math.max(1, (int) Math.ceil(sp * dt / (r * .8f)));
            for (int k = 0; k < nsub; k++) {
                bX += bVX * dt / nsub; bY += bVY * dt / nsub;
                if (bX < r) { bX = r; bVX = Math.abs(bVX) * rest; } else if (bX > WW - r) { bX = WW - r; bVX = -Math.abs(bVX) * rest; }
                if (bY < r) { bY = r; bVY = Math.abs(bVY) * rest; } else if (bY > WH - r) { bY = WH - r; bVY = -Math.abs(bVY) * rest; }
                if (hasStatic()) for (int it = 0; it < 2; it++) {
                    float d = sdfStatic(bX, bY); if (d >= r) break;
                    float e = 1f, nx = sdfStatic(bX + e, bY) - sdfStatic(bX - e, bY), ny = sdfStatic(bX, bY + e) - sdfStatic(bX, bY - e);
                    float l = hypot(nx, ny); if (l < 1e-4f) { nx = -bVX; ny = -bVY; l = Math.max(1e-4f, hypot(nx, ny)); }
                    nx /= l; ny /= l; bX += nx * (r - d); bY += ny * (r - d);
                    float vn = bVX * nx + bVY * ny;
                    if (vn < 0) {
                        bVX -= (1 + rest) * vn * nx; bVY -= (1 + rest) * vn * ny; if (-vn > .8f) hapticBounce = Math.max(hapticBounce, Math.min(255, (int) (-vn * 45)));
                        if (-vn > .5f && hitCool <= 0 && !wpDone && wpPts > 0) { wpPts = Math.max(0, wpPts - 40); hitCool = .15f; }   // chocó con los números
                    }
                }
                if (fishOn && fishSt != F_OUT) {                                     // la bola rebota en el pez
                    float d = fishSdf(bX, bY);
                    if (d < r) {
                        float e = .8f, nx = fishSdf(bX + e, bY) - fishSdf(bX - e, bY), ny = fishSdf(bX, bY + e) - fishSdf(bX, bY - e);
                        float l = hypot(nx, ny); if (l < 1e-4f) { nx = bX - fX; ny = bY - fY; l = Math.max(1e-4f, hypot(nx, ny)); }
                        nx /= l; ny /= l; bX += nx * (r - d); bY += ny * (r - d);
                        float fvx = (float) Math.cos(fHead) * fishV, fvy = (float) Math.sin(fHead) * fishV;   // el pez también empuja
                        float vn = (bVX - fvx) * nx + (bVY - fvy) * ny;
                        if (vn < 0) { bVX -= 1.6f * vn * nx; bVY -= 1.6f * vn * ny; if (-vn > .8f) hapticBounce = Math.max(hapticBounce, Math.min(255, (int) (-vn * 45))); }
                    }
                }
                if (hypot(bX - camX(), bY - camY()) < camR() + r * .5f) {           // entró por la cámara
                    ballSt = B_HOLE; bVX = bVY = 0; flash = .5f; wpDone = true; hapticGoal = true;
                    if (!fishOn && fishDue <= 0) fishDue = .9f;                     // ...y adentro hay un pez
                    else if (fishOn && fishSt == F_SWIM) { fishSt = F_FETCH; wantDeliver = hX >= 0; fT = 0; }
                    break;
                }
            }
        }
        // ---- nace el pez en la cámara ----
        if (fishDue > 0) {
            fishDue -= sec;
            if (fishDue <= 0) {
                fishDue = 0; fishOn = true; fishSt = F_OUT; fT = 0; fishGrow = 0; fX = camX(); fY = camY();
                fHead = (float) (Math.PI / 2 + (rnd.nextFloat() - .5f) * .5f); fishBorn = System.currentTimeMillis();
                nextMeal = fishBorn + 25_000;
            }
        }
        if (!fishOn) return;
        fT += sec; fWag += dt * .3f;
        float s = fishS(), mouthX = fX + (float) Math.cos(fHead) * s, mouthY = fY + (float) Math.sin(fHead) * s;
        float scale = WW / 300f, spd = (.55f + .45f * fishGrow) * scale;
        float tx = Float.NaN, ty = 0;
        long nowMs = System.currentTimeMillis();
        switch (fishSt) {
            case F_OUT:                                               // sale de la cámara nadando hacia abajo
                if (fT > 1.4f) { fishSt = ballSt == B_HOLE ? F_FETCH : F_SWIM; wantDeliver = hX >= 0; fT = 0; }
                break;
            case F_SWIM:
                if (nowMs > nextMeal && N > 0) {                      // tiene hambre: busca la orilla del fluido
                    float best = 1e9f, sg = F.g < 0 ? -1 : 1;
                    for (int k = 0; k < 60; k++) { int i = rnd.nextInt(N); float h2 = (px[i] * gx + py[i] * gy) * sg; if (h2 < best) { best = h2; eatX = px[i]; eatY = py[i]; } }
                    fishSt = F_EAT; fT = 0;
                }
                break;
            case F_EAT:
                tx = eatX; ty = eatY;
                if (hypot(mouthX - eatX, mouthY - eatY) < s * .7f || fT > 12) {
                    int eaten = 0; float rr = Math.max(s * .55f, ledW() * 1.2f);
                    for (int i = N - 1; i >= 0 && eaten < 5; i--) { float ddx = px[i] - mouthX, ddy = py[i] - mouthY; if (ddx * ddx + ddy * ddy < rr * rr) { removeAt(i); eaten++; } }
                    if (eaten > 0) {
                        float allow = Math.min(1, (nowMs - fishBorn) / 1_800_000f);   // 30 minutos hasta su tamaño completo
                        fishGrow = Math.min(1, Math.min(allow, fishGrow + Math.max(1 / 30f, (allow - fishGrow) * .5f)));
                        splash(mouthX, mouthY, 3f, 0, 0);
                    }
                    nextMeal = nowMs + 40_000 + rnd.nextInt(40_000);
                    fishSt = F_SWIM; fT = 0;
                }
                break;
            case F_FETCH:                                             // va por la bola (a la cámara o donde esté)
                if (ballSt == B_HOLE) { tx = camX(); ty = camY() + s * .3f; }
                else if (ballSt == B_FREE || ballSt == B_LAUNCH) { tx = bX; ty = bY; }
                else { fishSt = F_SWIM; break; }
                if (hypot(mouthX - (ballSt == B_HOLE ? camX() : bX), mouthY - (ballSt == B_HOLE ? camY() : bY)) < Math.max(s * .5f, ledW() * 1.5f)) {
                    boolean fromHole = ballSt == B_HOLE;
                    ballSt = B_CARRY; fT = 0;
                    // si la gravedad la lleva hacia la huella, la suelta afuera de la cámara; si no, se la lleva
                    float gl = hypot(gx, gy), dx = hX - camX(), dy = hY - camY(), dl = hypot(dx, dy);
                    boolean gravityBrings = fromHole && gl > .05f && dl > 1 && (gx * dx + gy * dy) / (gl * dl) > .8f;
                    if (gravityBrings || !wantDeliver || hX < 0) { newRound(); ballSt = B_FREE; bX = mouthX; bY = mouthY; bVX = (float) Math.cos(fHead) * .5f; bVY = (float) Math.sin(fHead) * .5f; fishSt = F_SWIM; }
                    else fishSt = F_CARRY;
                }
                break;
            case F_CARRY:                                             // la lleva en la boca hasta la huella
                tx = hX; ty = hY;
                bX = mouthX; bY = mouthY;
                if (hypot(mouthX - hX, mouthY - hY) < ledW() * 1.5f || fT > 20) { ballSt = B_FREE; bVX = bVY = 0; wantDeliver = false; fishSt = F_SWIM; fT = 0; newRound(); }
                break;
            case F_HOME:                                              // vuelve a la cámara
                tx = camX(); ty = camY();
                if (ballSt == B_CARRY) { bX = mouthX; bY = mouthY; }
                if (hypot(fX - camX(), fY - camY()) < Math.max(s * .4f, ledW())) {
                    fishOn = false; if (ballSt == B_CARRY) ballSt = B_HOLE; flash = .5f;
                    return;
                }
                break;
        }
        // ---- nado ----
        float desired;
        if (fishSt == F_OUT) desired = fHead;
        else if (!Float.isNaN(tx)) desired = (float) Math.atan2(ty - fY, tx - fX);
        else desired = fHead + spd / (WW * .2f) * dt + (float) Math.sin(fT * .7f) * .01f;
        if (fishSt != F_OUT && fishSt != F_HOME && Float.isNaN(tx)) {
            float m = s * 1.6f, lx = fX + (float) Math.cos(fHead) * s * 3, ly = fY + (float) Math.sin(fHead) * s * 3;
            if (lx < m || lx > WW - m || ly < m || ly > WH - m) desired = (float) Math.atan2(WH / 2 - fY, WW / 2 - fX);
        }
        if (fishSt != F_OUT && hasStatic()) {                          // esquiva la hora
            float ax = fX + (float) Math.cos(fHead) * s * 2.2f, ay = fY + (float) Math.sin(fHead) * s * 2.2f;
            if (sdfStatic(ax, ay) < s * .8f) {
                float l = sdfStatic(fX + (float) Math.cos(fHead - .8f) * s * 2.2f, fY + (float) Math.sin(fHead - .8f) * s * 2.2f);
                float rr = sdfStatic(fX + (float) Math.cos(fHead + .8f) * s * 2.2f, fY + (float) Math.sin(fHead + .8f) * s * 2.2f);
                if (Float.isNaN(tx) || hypot(tx - fX, ty - fY) > s * 2) desired = fHead + (l > rr ? -1.1f : 1.1f);
            }
        }
        float diff = desired - fHead;
        while (diff > Math.PI) diff -= 2 * Math.PI;
        while (diff < -Math.PI) diff += 2 * Math.PI;
        fHead += Math.max(-.07f, Math.min(.07f, diff));
        float v = fishSt == F_OUT ? spd * .7f : (Float.isNaN(tx) ? spd : spd * 1.5f);
        fX += (float) Math.cos(fHead) * v * dt; fY += (float) Math.sin(fHead) * v * dt; fishV = v;
        if (fishSt != F_OUT && fishSt != F_HOME) { fX = Math.max(1, Math.min(WW - 1, fX)); fY = Math.max(1, Math.min(WH - 1, fY)); }
        // el pez aparta el fluido al nadar
        float pr = s * 1.1f;
        for (int i = 0; i < N; i++) { float ddx = px[i] - fX, ddy = py[i] - fY; float d2 = ddx * ddx + ddy * ddy; if (d2 < pr * pr && d2 > 1e-4f) { float d = (float) Math.sqrt(d2), f = (1 - d / pr) * .35f; vx[i] += ddx / d * f; vy[i] += ddy / d * f; } }
    }
    float fishV;
    /** Distancia al borde del pez (negativa adentro). */
    float fishSdf(float x, float y) {
        float c = (float) Math.cos(-fHead), sn = (float) Math.sin(-fHead), dx = x - fX, dy = y - fY;
        float ow = wag; wag = fWag; float d = sdfFish(dx * c - dy * sn, dx * sn + dy * c, fishS()); wag = ow;
        return d;
    }
    /** El pez como mascota: se guarda para que no se pierda al reiniciar el fondo o el cel. */
    public synchronized String petState() {
        if (!fishOn) return "";
        return fishGrow + "|" + fishBorn + "|" + (fX / WW) + "|" + (fY / WH) + "|" + fHead + "|" + nextMeal;
    }
    public synchronized void restorePet(String st) {
        if (st == null || st.isEmpty()) return;
        try {
            String[] a = st.split("\\|");
            fishGrow = Float.parseFloat(a[0]); fishBorn = Long.parseLong(a[1]);
            fX = Float.parseFloat(a[2]) * WW; fY = Float.parseFloat(a[3]) * WH; fHead = Float.parseFloat(a[4]); nextMeal = Long.parseLong(a[5]);
            fishOn = true; fishSt = F_SWIM; fT = 0;
        } catch (Exception ignored) {}
    }
    /** Pinta el pez y la bola en los LEDs (el pez nada por detrás de la hora). */
    void markLife(float lw, float lh) {
        if (fishOn) {
            float s = fishS(), R = s * 2.1f, c = (float) Math.cos(-fHead), sn = (float) Math.sin(-fHead);
            int x0 = Math.max(0, (int) ((fX - R) / lw)), x1 = Math.min(cols - 1, (int) ((fX + R) / lw)), y0 = Math.max(0, (int) ((fY - R) / lh)), y1 = Math.min(rows - 1, (int) ((fY + R) / lh));
            float oldWag = wag; wag = fWag;
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                float dx = (x + .5f) * lw - fX, dy = (y + .5f) * lh - fY, lx = dx * c - dy * sn, ly = dx * sn + dy * c;
                if (sdfFish(lx, ly, s) < Math.min(lw, lh) * .2f) { int id = y * cols + x; if (overlay[id] == 0 && !(ckOn && sdfClock((x + .5f) * lw, (y + .5f) * lh) < 0)) overlay[id] = 8; }
            }
            wag = oldWag;
        }
        if (ballSt == B_LAUNCH || ballSt == B_FREE || ballSt == B_CARRY) {
            int lx = (int) (bX / lw), ly = (int) (bY / lh);
            if (lx >= 0 && ly >= 0 && lx < cols && ly < rows) overlay[ly * cols + lx] = 9;
        }
    }
    /** Fondo de pantalla: el anillo se vuelve pez, o el pez vuelve a ser anillo. */
    void toggleFish(Body b) {
        if (creature == PEZ) { creature = ghost() ? IDLE : VUELTA; b.vx = b.vy = 0; flash = 1; }
        else if (allowFish) startFish(b);
    }
    /** El píxel vuelve a ser anillo donde esté. */
    void toRing(Body b) {
        throwsThisRound = 0;
        if (ghost()) { creature = IDLE; shrink = 0; morph = 0; b.vx = b.vy = 0; flash = 1; return; }
        creature = VUELTA; b.vx = b.vy = 0; armed = false; rehang = false; flash = 1;
        if (shrink <= 0) shrink = 1;
    }
    void startFish(Body b) {
        if (creature == PEZ) return;
        creature = PEZ;
        heading = b.vx != 0 || b.vy != 0 ? (float) Math.atan2(b.vy, b.vx) : rnd.nextFloat() * 6.283f;
        b.a = heading;
    }
    public synchronized void tap(long tMs) {
        flash = 1;
        if (tMs - lastTapMs > 1300) { burst = 0; burstStart = tMs; }   // una pausa larga empieza una serie nueva
        burst++; lastTapMs = tMs; tapShow = 1.6f;
        if (!gameMode) { wpTap(false); return; }                  // fondo: toques atrás
        Body b = creatureBody();
        if (b == null) return;
        if (burst == 3 && (creature == BALA || creature == PAUSA || creature == TELA || creature == PENDULO)) toRing(b);   // 3 toques: vuelve a ser anillo

    }
    void startPendulum(Body b, float halfT) {
        pHalf = Math.max(.5f, Math.min(1.6f, halfT));
        if (creature == PENDULO) { pAmp = Math.min(1.2f, pAmp + .4f); return; }   // más toques: más impulso
        float gm = hypot(gx, gy); pDirX = gm > 0 ? gx / gm : 0; pDirY = gm > 0 ? gy / gm : 1;
        pAnchor = ckOn && colonX >= 0;
        if (pAnchor) { pivX = colonX; pivY = colonY + colonH; }          // el hilo sale del punto de arriba de los dos puntos
        else { pivX = b.x - pDirX * Math.min(WH * .16f, b.y - 4); pivY = Math.max(2, b.y - pDirY * Math.min(WH * .16f, b.y - 4)); }
        float vx = b.x - pivX, vy = b.y - pivY, L = hypot(vx, vy);
        pLen = Math.max(BS * 1.6f, Math.min(WH * .35f, L));
        float th0 = L > 0 ? (float) Math.atan2(pDirX * vy - pDirY * vx, pDirX * vx + pDirY * vy) : 0;
        th0 = Math.max(-1.2f, Math.min(1.2f, th0));
        pAmp = Math.max(Math.abs(th0), .45f);
        pPhase = (float) Math.acos(Math.max(-1, Math.min(1, th0 / pAmp)));
        pTime = 0; b.a = 0;
        creature = PENDULO;
    }
    /** Al soltar el anillo jalado de la cuerda: sale disparado como de una cauchera. */
    void launch(Body b) {
        float rx = pivX + pDirX * pLen, ry = pivY + pDirY * pLen, dx = b.x - rx, dy = b.y - ry, st = hypot(dx, dy);
        if (st < BS * .6f) return;                     // casi no lo estiraste: sigue de péndulo
        float k = .14f, vx0 = -dx * k, vy0 = -dy * k, sp = hypot(vx0, vy0);
        if (sp > 14) { vx0 *= 14 / sp; vy0 *= 14 / sp; }
        b.vx = vx0; b.vy = vy0; b.w = (rnd.nextFloat() - .5f) * .2f;
        creature = BALA; restT = 0;
    }
    /** Soltar la figura jalada de la telaraña: la tela estirada la dispara hacia el ancla. */
    void launchWeb(Body b) {
        float dx = pivX - b.x, dy = pivY - b.y, d = hypot(dx, dy), stretch = d - pLen;
        if (stretch < BS * .4f) return;                         // casi sin estirar: sigue colgando y balanceándose
        float k = .16f, sp = Math.min(16, stretch * k);
        b.vx = dx / d * sp; b.vy = dy / d * sp; b.w = (rnd.nextFloat() - .5f) * .2f;
        creature = BALA; restT = 0;
    }
    void creatureStep(Body b, float dt) {
        float sec = dt / 60f;
        if (creature == PAUSA) { b.vx = b.vy = 0; return; }    // congelada esperando dónde anclar
        if (creature == TELA) {                                // cuelga de la telaraña con física real (cuerda que se tensa)
            if (!webFromBall) shrink = Math.max(0, shrink - sec / .6f);
            ropeT = Math.min(1, ropeT + sec / .15f);
            b.vx = (b.vx + gx * dt) * .996f; b.vy = (b.vy + gy * dt) * .996f;
            b.x += b.vx * dt; b.y += b.vy * dt;
            float dx = b.x - pivX, dy = b.y - pivY, d = hypot(dx, dy);
            if (d > pLen && ropeT >= 1) {
                float nx = dx / d, ny = dy / d;
                b.x = pivX + nx * pLen; b.y = pivY + ny * pLen;
                float vr = b.vx * nx + b.vy * ny; if (vr > 0) { b.vx -= vr * nx; b.vy -= vr * ny; }
            }
            b.a += (b.vx * .02f - b.a * .05f) * dt;
            return;
        }
        if (creature == CAMARA) {
            camT += sec;
            float cx = camX(), cy = camY(), dx = cx - b.x, dy = cy - b.y, d = hypot(dx, dy);
            if (camNext == PEZ || camNext == VUELTA) {
                if (d > .6f) {                                    // va hacia la cámara, cada vez más rápido
                    float sp = Math.min(d, (1.5f + camT * 6) * dt);
                    b.x += dx / d * sp; b.y += dy / d * sp; b.a = (float) Math.atan2(dy, dx); heading = b.a;
                    if (camNext == VUELTA) shrink = Math.min(1, shrink + sec / .5f);
                    return;
                }
                flash = 1;
                if (camNext == VUELTA) { b.x = b.hx0; b.y = b.hy0; creature = ghost() ? IDLE : VUELTA; shrink = ghost() ? 0 : 1; morph = 0; return; }   // el pez entró: vuelve el anillo
                camNext = -1; camT = 0; b.x = cx; b.y = cy;      // la bola entró: un momento adentro...
                return;
            }
            if (camT > .7f) {                                     // ...y sale un pez, nadando hacia abajo
                creature = PEZ; heading = (float) (Math.PI / 2 + (rnd.nextFloat() - .5f) * .6f); b.a = heading;
                shrink = 1; morph = 0; b.x = cx; b.y = cy + 1;
            }
            return;
        }
        if (creature == BALA) {
            // Bola de laberinto: rueda con la inclinación del cel sobre los números hasta caer en un hoyo.
            shrink = Math.min(1, shrink + sec / .25f);
            morph = Math.max(0, morph - sec / .3f);
            // juego: inclinación relativa a cómo tenías el cel al lanzar, amplificada; fondo: gravedad real y se deja llevar por el fluido
            float ax = (gx - g0x) * (gameMode ? 2.2f : 1.3f), ay = (gy - g0y) * (gameMode ? 2.2f : 1.3f);
            if (!gameMode && N > 0) {
                float rr = Math.max(WW / cols, WH / rows) * 1.6f, sx = 0, sy = 0; int n = 0;
                for (int i = 0; i < N; i++) { float ddx = px[i] - b.x, ddy = py[i] - b.y; if (ddx * ddx + ddy * ddy < rr * rr) { sx += vx[i]; sy += vy[i]; n++; } }
                if (n > 0) {
                    float k = Math.min(1, n / 5f);
                    ax -= gx * 1.9f * k * (F.g < 0 ? -1 : 1); ay -= gy * 1.9f * k * (F.g < 0 ? -1 : 1);   // flota
                    b.vx += (sx / n - b.vx) * .1f * k; b.vy += (sy / n - b.vy) * .1f * k;                 // la corriente la arrastra
                }
            }
            b.vx = (b.vx + ax * dt) * .993f; b.vy = (b.vy + ay * dt) * .993f;
            float sp = hypot(b.vx, b.vy); if (sp > 10) { b.vx *= 10 / sp; b.vy *= 10 / sp; }
            float r = pixelR() * .75f, rest = .5f;
            float impact = 0;
            int nsub = Math.max(1, (int) Math.ceil(sp * dt / (r * .8f)));   // pasos cortos: nunca se mete dentro de un número
            for (int sub = 0; sub < nsub; sub++) {
            b.x += b.vx * dt / nsub; b.y += b.vy * dt / nsub;
            if (b.x < r) { impact = Math.max(impact, Math.abs(b.vx)); b.x = r; b.vx = Math.abs(b.vx) * rest; b.vy *= .97f; } else if (b.x > WW - r) { impact = Math.max(impact, Math.abs(b.vx)); b.x = WW - r; b.vx = -Math.abs(b.vx) * rest; b.vy *= .97f; }
            if (b.y < r) { impact = Math.max(impact, Math.abs(b.vy)); b.y = r; b.vy = Math.abs(b.vy) * rest; b.vx *= .97f; } else if (b.y > WH - r) { impact = Math.max(impact, Math.abs(b.vy)); b.y = WH - r; b.vy = -Math.abs(b.vy) * rest; b.vx *= .97f; }
            if (hasStatic()) {
                for (int it = 0; it < 2; it++) {
                    float d = sdfStatic(b.x, b.y);
                    if (d >= r) break;
                    float e = 1f, nx = sdfStatic(b.x + e, b.y) - sdfStatic(b.x - e, b.y), ny = sdfStatic(b.x, b.y + e) - sdfStatic(b.x, b.y - e);
                    float l = hypot(nx, ny);
                    if (l < 1e-4f) { float vl = hypot(b.vx, b.vy); if (vl > 1e-4f) { nx = -b.vx; ny = -b.vy; l = vl; } else { nx = 0; ny = -1; l = 1; } }   // punto sin dirección clara: se devuelve
                    nx /= l; ny /= l;
                    b.x += nx * (r - d); b.y += ny * (r - d);
                    float vn = b.vx * nx + b.vy * ny;
                    if (vn < 0) {                          // rebote suave y roce, como una bola en un laberinto
                        impact = Math.max(impact, -vn);
                        b.vx -= (1 + rest) * vn * nx; b.vy -= (1 + rest) * vn * ny;
                        float tx = b.vx - (b.vx * nx + b.vy * ny) * nx, ty = b.vy - (b.vx * nx + b.vy * ny) * ny;
                        b.vx -= tx * .02f; b.vy -= ty * .02f;
                    }
                }
            }
            }
            if (impact > .8f) hapticBounce = Math.max(hapticBounce, Math.min(255, (int) (impact * 45)));   // vibración al rebotar
            if (!gameMode && hypot(b.x - camX(), b.y - camY()) < camR() + r) { creature = CAMARA; camNext = PEZ; camT = 0; return; }   // cayó en la cámara
            for (int h = 0; gameMode && h < holes.length; h += 2) {    // los hoyos (solo en el juego): si la bola pasa por uno, cae
                float dx = holes[h] - b.x, dy = holes[h + 1] - b.y;
                // atracción suave solo dentro de la celda del hoyo (antes jalaba a través de las paredes y la bola quedaba pegada)
                if (Math.abs(dx) < holeHX * .95f && Math.abs(dy) < holeHY * .95f) { b.vx += dx * .015f; b.vy += dy * .015f; }
                if (Math.abs(dx) < holeHX * .6f && Math.abs(dy) < holeHY * .6f) {
                    goalT = 1.8f; flash = 1;
                    b.x = b.hx0; b.y = b.hy0; b.vx = b.vy = 0; b.a = 0;
                    creature = VUELTA; shrink = 1;          // ¡adentro! el anillo reaparece en su lugar
                    score += throwsThisRound <= 1 ? 2 : 1;   // de un solo lanzamiento vale doble
                    if (score > best) best = score; rehang = true; hapticGoal = true; throwsThisRound = 0;
                    break;
                }
            }
            return;
        }
        if (creature == VUELTA) {
            shrink = Math.max(0, shrink - sec / .9f);
            morph = Math.max(0, morph - sec / .8f);
            b.vx = b.vy = 0; b.a *= .9f;
            if (shrink == 0 && morph == 0) { creature = IDLE; rehang = false; b.a = 0; }   // anillo listo para deslizar otra vez
            return;
        }
        if (creature == PENDULO) {
            morph = Math.max(0, morph - sec / .8f);
            shrink = Math.max(0, shrink - sec / .6f);
            if (pAnchor && colonX >= 0) { pivX = colonX; pivY = colonY + colonH; }   // sigue a la hora si cambia de lugar
            pTime += sec;
            float th = pAmp * (float) Math.cos(Math.PI * pTime / pHalf + pPhase);
            float c = (float) Math.cos(th), s = (float) Math.sin(th);
            float dx = pDirX * c - pDirY * s, dy = pDirX * s + pDirY * c;
            float nx = pivX + dx * pLen, ny = pivY + dy * pLen;
            b.vx = (nx - b.x) / dt; b.vy = (ny - b.y) / dt; b.x = nx; b.y = ny;
            b.a = th;
            pAmp *= (float) Math.exp(-sec / 20f);
            if (pAmp < .02f) { creature = IDLE; b.vx = b.vy = 0; b.a = 0; }
            return;
        }
        // pez
        morph = Math.min(1, morph + sec / .8f);
        if (!gameMode) shrink = Math.max(0, shrink - sec / .9f);
        float scale = WW / 300f;
        boolean chase = touching;
        float spd = (chase ? 1.7f : .9f) * scale, desired;
        if (chase) {
            float ang = (float) Math.atan2(ty0 - b.y, tx0 - b.x), dist = hypot(tx0 - b.x, ty0 - b.y);
            desired = dist < BS * 2.2f ? ang + 1.5708f : ang;            // al alcanzar el dedo, nada en círculos a su alrededor
        } else {
            desired = heading + spd / (WW * .2f) * dt;                   // nada en círculos
        }
        float lx = b.x + (float) Math.cos(heading) * BS * 3, ly = b.y + (float) Math.sin(heading) * BS * 3, m = BS * 1.3f;
        if (lx < m || lx > WW - m || ly < m || ly > WH - m) desired = (float) Math.atan2(WH / 2 - b.y, WW / 2 - b.x);
        else if (hasStatic()) {                                 // esquiva la hora y los dibujos: gira hacia el lado más despejado
            float ax = b.x + (float) Math.cos(heading) * BS * 2.2f, ay = b.y + (float) Math.sin(heading) * BS * 2.2f;
            if (sdfStatic(ax, ay) < BS || sdfStatic(b.x, b.y) < BS * .6f) {
                float l = sdfStatic(b.x + (float) Math.cos(heading - .8f) * BS * 2.2f, b.y + (float) Math.sin(heading - .8f) * BS * 2.2f);
                float rr = sdfStatic(b.x + (float) Math.cos(heading + .8f) * BS * 2.2f, b.y + (float) Math.sin(heading + .8f) * BS * 2.2f);
                desired = heading + (l > rr ? -1.2f : 1.2f);
            }
        }
        float diff = desired - heading;
        while (diff > Math.PI) diff -= 2 * Math.PI;
        while (diff < -Math.PI) diff += 2 * Math.PI;
        float maxT = (chase ? .08f : .05f) * dt;
        heading += Math.max(-maxT, Math.min(maxT, diff));
        b.vx = (float) Math.cos(heading) * spd; b.vy = (float) Math.sin(heading) * spd;
        b.x += b.vx * dt; b.y += b.vy * dt; b.a = heading; b.w = 0;
        wag += dt * (chase ? .45f : .28f);
    }

    // ---------------- reloj de arena ----------------
    void removeAt(int i) {
        int l = --N;
        if (i != l) { px[i] = px[l]; py[i] = py[l]; vx[i] = vx[l]; vy[i] = vy[l]; ox[i] = ox[l]; oy[i] = oy[l]; T[i] = T[l]; }
    }
    boolean spawn(float width) {
        if (N >= CAP) return false;
        boolean up = F.g < 0;
        for (int tries = 0; tries < 6; tries++) {
            float x = Math.min(WW - PR - 1, Math.max(PR + 1, WW / 2 + (rnd.nextFloat() - .5f) * width));
            float y = up ? WH - PR - 1 - rnd.nextFloat() * 4 : PR + 1 + rnd.nextFloat() * 4;
            if (hasStatic() && sdfStatic(x, y) < PR * 2) continue;
            if (bodies.length > 0 && (isContainer() ? sdfShapes(x, y) > -PR : sdfShapes(x, y) < PR * 2)) continue;
            px[N] = ox[N] = x; py[N] = oy[N] = y; vx[N] = (rnd.nextFloat() - .5f) * .8f; vy[N] = up ? -.6f : .6f;
            T[N] = (byte) (C.mix > 0 && rnd.nextFloat() < C.mix / 100f ? 1 : 0); N++;
            return true;
        }
        return false;
    }
    void removeBottom() {
        int best = -1; float bp = -1e9f, sg = F.g < 0 ? -1 : 1;
        for (int i = 0; i < N; i++) { float p = (px[i] * gx + py[i] * gy) * sg; if (p > bp) { bp = p; best = i; } }
        if (best >= 0) removeAt(best);
    }
    int drainHole(int count, float hw) {
        int removed = 0; boolean up = F.g < 0;
        for (int i = N - 1; i >= 0 && removed < count; i--)
            if ((up ? py[i] < PR + 3 : py[i] > WH - PR - 3) && Math.abs(px[i] - WW / 2) < hw) { removeAt(i); removed++; }
        return removed;
    }
    void hourglassTick() {
        if ("off".equals(C.hg)) return;
        float ppc = hgOccCells > 15 ? (float) N / hgOccCells : 1.2f;
        int tgt = Math.max(0, Math.min(CAP, Math.round(N + (hgFrac() - hgOcc) * hgAvail * ppc)));
        int diff = tgt - N; float base = C.flow / 60f;
        if ("bateria".equals(C.hg)) {                         // batería: llueve solo mientras carga, y suben burbujas
            base = charging ? Math.max(C.flow, 8) / 60f : 0;
            if (charging && N > 0) for (int k = 0; k < 2; k++) { int i = rnd.nextInt(N); if (py[i] > WH * .6f) { vy[i] -= 2.5f + rnd.nextFloat() * 2; vx[i] += (rnd.nextFloat() - .5f); } }
        }
        if (diff < -150) draining = true; else if (diff > -10) draining = false;
        hgAdd += base + Math.max(0, diff) * .02f;
        int add = Math.min(25, (int) Math.floor(hgAdd)); hgAdd -= add; if (hgAdd > 30) hgAdd = 30;
        while (add-- > 0) spawn(WW);
        hgRem += base + Math.max(0, N - tgt) * .02f;
        int rem = Math.min(25, (int) Math.floor(hgRem)); if (rem <= 0) return;
        if ("vaciar".equals(C.hg) || draining) {
            int got = drainHole(rem, draining ? 30 : 9);
            hgRem -= got; if (hgRem > 40) hgRem = 40;
            if (got < rem && N > tgt + 40) { for (int k = got; k < rem; k++) removeBottom(); hgRem -= rem - got; }
        } else { for (int k = 0; k < rem; k++) removeBottom(); hgRem -= rem; }
    }

    // ---------------- entrada ----------------
    public synchronized void setGravity(float ax, float ay) {   // valores del acelerómetro (m/s²), ya rotados a la pantalla
        sgx = -ax / 9.81f * GMAG * 1.2f; sgy = ay / 9.81f * GMAG * 1.2f;
    }
    public synchronized void shake(float lax, float lay) {
        float kx = -lax * .35f, ky = lay * .35f;
        for (int i = 0; i < N; i++) { float r = .4f + rnd.nextFloat() * 1.2f; vx[i] += kx * r; vy[i] += ky * r; }
        if (isDynamic()) for (Body b : bodies) { b.vx += kx * .8f; b.vy += ky * .8f; }
    }
    float tx0, ty0; boolean touching; Body dragBody;
    /** ¿El dedo está sobre la figura? Cuenta también el hueco del anillo (donde uno toca naturalmente). */
    boolean hits(Body b, float x, float y) {
        float d = sdfBody(b, x, y);
        if (isContainer()) return Math.abs(d) < 14;
        return d < 14 || hypot(x - b.x, y - b.y) < BS * scaleOf(b) + (shrink > .5f ? 24 : 14);
    }
    float toWX(float x) { return x / W * WW; }
    float toWY(float y) { return y / Hs * WH; }
    final float[] fhX = new float[8], fhY = new float[8]; final long[] fhT = new long[8]; int fhN;
    void fingerPush(float x, float y) {
        if (fhN == 8) { System.arraycopy(fhX, 1, fhX, 0, 7); System.arraycopy(fhY, 1, fhY, 0, 7); System.arraycopy(fhT, 1, fhT, 0, 7); fhN--; }
        fhX[fhN] = x; fhY[fhN] = y; fhT[fhN] = System.nanoTime(); fhN++;
    }
    public synchronized void touchDown(float sx, float sy) {
        float x = toWX(sx), y = toWY(sy);
        fhN = 0; fingerPush(x, y);
        dragBody = null;
        for (Body b : bodies) { if (!gameMode && b == creatureBody()) continue; if (hits(b, x, y)) { dragBody = b; break; } }   // en el fondo el anillo no se agarra
        if (dragBody != null) { dragBody.drag = true; dragBody.tx = x; dragBody.ty = y; touching = false; }
        else { touching = true; tx0 = x; ty0 = y; }
    }
    public synchronized void touchMove(float sx, float sy) {
        float x = toWX(sx), y = toWY(sy);
        fingerPush(x, y);
        if (dragBody != null) { dragBody.tx = x; dragBody.ty = y; return; }
        if (!touching) return;
        stir(x, y, (x - tx0) * .6f, (y - ty0) * .6f); tx0 = x; ty0 = y;
    }
    public synchronized boolean onFigure(float sx, float sy) {
        Body b = creatureBody(); return b != null && hits(b, toWX(sx), toWY(sy));
    }
    public synchronized boolean dragging() { return dragBody != null; }
    public float heartT = 0;                                  // animación al guardar una favorita
    // gota de notificación: cae desde arriba y salpica el fluido con el color de la app que avisa
    float dropX, dropY, dropV, rippleT, rippleX, rippleY; int[] dropColor = WHITE; boolean dropping;
    public synchronized void notificationDrop(int[] color) {
        if (C.gotas == 0) return;
        dropX = WW * (.2f + rnd.nextFloat() * .6f); dropY = 0; dropV = .5f; dropColor = color; dropping = true;
    }
    void dropStep(float el) {
        if (dropping) {
            for (int k = 0; k < 2; k++) {
                dropV += .18f; dropY += dropV;
                boolean hit = dropY >= WH - 2;
                for (int i = 0; i < N && !hit; i += 3) if (Math.abs(px[i] - dropX) < 6 && Math.abs(py[i] - dropY) < 6) hit = true;   // llegó al fluido
                if (!hit && hasStatic() && sdfStatic(dropX, dropY) < 0) hit = true;
                if (hit) {
                    dropping = false; rippleT = 1; rippleX = dropX; rippleY = dropY; flash = .6f;
                    for (int i = 0; i < N; i++) {                        // salpicadura
                        float dx = px[i] - dropX, dy = py[i] - dropY, d = hypot(dx, dy);
                        if (d < 36 && d > .01f) { float f = (1 - d / 36) * 5; vx[i] += dx / d * f; vy[i] += dy / d * f - f * .8f; }
                    }
                    break;
                }
            }
        }
        if (rippleT > 0) rippleT = Math.max(0, rippleT - el / 900f);
    }
    /** Velocidad del dedo en los últimos ~100 ms, en unidades de la simulación por paso. */
    float[] flingVelocity() {
        long now = System.nanoTime(); int i0 = fhN - 1;
        while (i0 > 0 && now - fhT[i0 - 1] < 100_000_000L) i0--;
        float vx = 0, vy = 0;
        if (fhN >= 2 && i0 < fhN - 1) {
            float dtMs = Math.max(8, (fhT[fhN - 1] - fhT[i0]) / 1e6f);
            vx = (fhX[fhN - 1] - fhX[i0]) / dtMs * 16.67f * .9f; vy = (fhY[fhN - 1] - fhY[i0]) / dtMs * 16.67f * .9f;
        }
        float sp = hypot(vx, vy); if (sp > 16) { vx *= 16 / sp; vy *= 16 / sp; }
        return new float[]{vx, vy};
    }
    public synchronized void touchUp() {
        touching = false;
        Body cb = creatureBody();
        if (dragBody != null && dragBody == cb && (creature == IDLE || creature == VUELTA || creature == BALA || creature == PAUSA)) {
            float[] fv = flingVelocity(); float vx = fv[0], vy = fv[1], sp = hypot(vx, vy);   // velocidad del lanzamiento
            dragBody.drag = false;
            if (sp > 1.2f || creature == BALA || creature == PAUSA) {   // deslizado: se vuelve el píxel y sale con esa velocidad
                dragBody.vx = vx; dragBody.vy = vy; dragBody.w = (rnd.nextFloat() - .5f) * .2f;
                creature = BALA; restT = 0; armed = false;
                g0x = gx; g0y = gy; throwsThisRound++;          // la posición actual del cel cuenta como plano
            } else { dragBody.vx = dragBody.vy = 0; }                    // solo lo moviste despacio: sigue siendo anillo
            dragBody = null; return;
        }
        if (dragBody != null) { dragBody.drag = false; if (!isDynamic() && !isCreature(dragBody)) dragBody.vx = dragBody.vy = 0; dragBody = null; }   // el píxel atrapado sale lanzado
    }
    void stir(float x, float y, float dx, float dy) {
        float r = 26, r2 = r * r;
        for (int i = 0; i < N; i++) {
            float ax = px[i] - x, ay = py[i] - y, d2 = ax * ax + ay * ay;
            if (d2 < r2) {
                float d = (float) Math.sqrt(d2) + 1e-3f, f = 1 - d / r;
                vx[i] += (ax / d) * f * 1.2f + dx * f * .25f; vy[i] += (ay / d) * f * 1.2f + dy * f * .25f;
            }
        }
    }

    // ---------------- cuadro ----------------
    float acc = 0; long clockCheck = 0;
    /** Avanza la simulación `ms` milisegundos y deja listos los colores de los LEDs en `pixels`. */
    public synchronized void frame(float ms) {
        float el = Math.min(50, ms);
        acc += el / 16.67f; tClock += el / 1000f;
        long now = System.nanoTime() / 1_000_000L;
        if (ckOn && now - clockCheck > 1000) { clockCheck = now; buildClock(false); }
        float gs = C.grav / 100f;
        gx += (sgx * gs - gx) * .35f; gy += (sgy * gs - gy) * .35f;
        hourglassTick();
        int steps = 0;
        while (acc >= 1 && steps < 3) { for (int s = 0; s < SUB; s++) step(1f / SUB); if (!gameMode) lifeStep(); acc -= 1; steps++; }
        if (steps == 3) acc = 0;
        if (touching) stir(tx0, ty0, 0, 0);
        flash *= .85f;
        tapShow = Math.max(0, tapShow - el / 1000f);
        goalT = Math.max(0, goalT - el / 1000f);
        heartT = Math.max(0, heartT - el / 1000f);
        if (!gameMode) wpResolve();
        dropStep(el);
        if (clockAnim) { animT += el / 1000f; if (animT > ANIM_DUR + .7f) clockAnim = false; }
        if (armed) { armedT -= el / 1000f; if (armedT <= 0) { armed = false; if (creature == PAUSA) creature = BALA; } }   // si no anclas, sigue cayendo
        if (ckOn) {
            String m = clockText();
            if (!m.equals(scoreMinute)) {                      // cada minuto se empieza de cero
                if (score > 0 && scoreMinute.length() > 0) {    // récord por último dígito, con la hora en que se hizo
                    int d = scoreMinute.charAt(scoreMinute.length() - 1) - '0';
                    if (d >= 0 && d <= 9 && score > bestDigit[d]) { bestDigit[d] = score; bestDigitTime[d] = scoreMinute; digitRecordChanged = true; }
                }
                scoreMinute = m; score = 0;
            }
        }
        rasterize();
    }

    static final int[] WHITE = rgb(255, 255, 255);
    final float[] tmp = new float[3];
    void hsl(float hh, float l) {
        float A = Math.min(l, 1 - l);
        for (int idx = 0; idx < 3; idx++) {
            int n = idx == 0 ? 0 : idx == 1 ? 8 : 4;
            float k = (n + hh * 12) % 12;
            tmp[idx] = (l - A * Math.max(-1, Math.min(Math.min(k - 3, 9 - k), 1))) * 255;
        }
    }
    void fluidColor(Pal P, float v, float f, int x, int y, float hueOff) {
        if (P.rainbow) {
            float hue = ((x / (float) cols) * .35f + (y / (float) rows) * .45f + tClock * .03f + hueOff) % 1f;
            if (hue < 0) hue += 1;
            hsl(hue, .5f + f * .4f); return;
        }
        float t = Math.min(1, v * .6f), k = 1 - t * .55f;
        float r = P.deep[0] + (P.mid[0] - P.deep[0]) * k, g = P.deep[1] + (P.mid[1] - P.deep[1]) * k, b = P.deep[2] + (P.mid[2] - P.deep[2]) * k;
        tmp[0] = r + (P.hi[0] - r) * f; tmp[1] = g + (P.hi[1] - g) * f; tmp[2] = b + (P.hi[2] - b) * f;
    }
    /** Tono (0-360) más alejado de los tonos dados (prueba cada 15°). */
    static float pickHue(float... avoid) {
        float best = 0, bestD = -1;
        for (int h = 0; h < 360; h += 15) {
            float m = 999;
            for (float a : avoid) if (a >= 0) { float d = Math.abs(((h - a) % 360 + 540) % 360 - 180); m = Math.min(m, d); }
            if (m > bestD) { bestD = m; best = h; }
        }
        return best;
    }
    float fluidHue() { Pal p = getPal(C.color); return p.rainbow ? -1 : Aesthetics.hueOf(p.mid); }
    float fluidHue2() { if (C.mix <= 0) return -1; Pal p = getPal(C.color2); return p.rainbow ? -1 : Aesthetics.hueOf(p.mid); }
    static boolean isLight(int[] c) {     // blanco o casi blanco: se confunde con la espuma
        int mx = Math.max(c[0], Math.max(c[1], c[2])), mn = Math.min(c[0], Math.min(c[1], c[2]));
        return mx > 170 && (mx - mn) < mx * .4f;
    }
    /** Color de la hora: el elegido, salvo que sea blanco/claro o "auto": entonces un tono saturado lejos del fluido. */
    int[] clockColor() {
        int[] c = "auto".equals(C.ccolor) ? null : toRGBplain(C.ccolor);
        if (c != null && !isLight(c)) return c;
        return hexRgb(Aesthetics.hsv(pickHue(fluidHue(), fluidHue2()), .85f, 1));
    }
    /** Color de la figura y la bola: contrasta con el fluido y con la hora, saturado y no claro. */
    int[] contrastColor() {
        float hc = Aesthetics.hueOf(clockColor());
        return hexRgb(Aesthetics.hsv(pickHue(fluidHue(), fluidHue2(), hc), .9f, .95f));
    }
    int[] contrastColorOld() {
        int[] base = getPal(C.color).rainbow ? rgb(255, 0, 128) : getPal(C.color).mid;
        float h = Aesthetics.hueOf(base);
        if (h < 0) h = 30;
        float target = h + 180;
        int[] cc = toRGBplain(C.ccolor);
        float hc = cc == null ? -1 : Aesthetics.hueOf(cc);
        if (hc >= 0) { float d = Math.abs(((target - hc) % 360 + 540) % 360 - 180); if (d < 45) target += 60; }
        if (C.mix > 0) { float h2 = Aesthetics.hueOf(getPal(C.color2).mid); if (h2 >= 0) { float d = Math.abs(((target - h2) % 360 + 540) % 360 - 180); if (d < 40) target -= 70; } }
        return hexRgb(Aesthetics.hsv(target, .85f, 1));
    }
    int[] toRGBplain(String k) { return isHex(k) ? hexRgb(k) : SCOLORS.get(k); }
    int[] toRGB(String k, Pal P) {
        if ("auto".equals(k)) return contrastColor();
        if (isHex(k)) return hexRgb(k);
        int[] c = SCOLORS.get(k);
        return c != null ? c : P.rainbow ? WHITE : P.mid;
    }
    static int clamp255(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    // marcador: números pequeños de 3x5 LEDs
    static final String[] MINI = {"111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
            "111100111001111", "111100111101111", "111001010010010", "111101111101111", "111101111001111"};
    byte[] overlay;
    void miniText(String t, int x0, int y0, byte v) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') {
                String g = MINI[c - '0'];
                for (int r = 0; r < 5; r++) for (int q = 0; q < 3; q++) if (g.charAt(r * 3 + q) == '1') {
                    int x = x0 + i * 4 + q, y = y0 + r;
                    if (x >= 0 && y >= 0 && x < cols && y < rows) overlay[y * cols + x] = v;
                }
            }
        }
    }
    boolean gameOn() { return gameMode && ckOn && creatureBody() != null && (best > 0 || creature == PENDULO || creature == BALA || creature == VUELTA); }

    void rasterize() {
        int n = cols * rows;
        java.util.Arrays.fill(dens, 0); java.util.Arrays.fill(dens2, 0); java.util.Arrays.fill(spd, 0);
        float lw = WW / cols, lh = WH / rows;
        float R = Math.max(H * .55f, .8f * Math.max(lw, lh)), R2 = R * R, rx = R / lw, ry = R / lh;
        boolean mixOn = C.mix > 0;
        for (int i = 0; i < N; i++) {
            float lx = px[i] / lw - .5f, ly = py[i] / lh - .5f, v = Math.abs(vx[i]) + Math.abs(vy[i]);
            boolean light = mixOn && T[i] != 0;
            int x0 = Math.max(0, (int) Math.ceil(lx - rx)), x1 = Math.min(cols - 1, (int) Math.floor(lx + rx));
            int y0 = Math.max(0, (int) Math.ceil(ly - ry)), y1 = Math.min(rows - 1, (int) Math.floor(ly + ry));
            for (int yy = y0; yy <= y1; yy++) {
                float dy = (yy - ly) * lh, dy2 = dy * dy; if (dy2 >= R2) continue;
                for (int xx = x0; xx <= x1; xx++) {
                    float dx = (xx - lx) * lw, d2 = dx * dx + dy2; if (d2 >= R2) continue;
                    float w = 1 - d2 / R2, ww = w * w; int id = yy * cols + xx;
                    dens[id] += ww; spd[id] += ww * v; if (light) dens2[id] += ww;
                }
            }
        }
        float mx = 0; for (int id = 0; id < n; id++) if (dens[id] > mx) mx = dens[id];
        float s = 0; int c = 0; for (int id = 0; id < n; id++) if (dens[id] > mx * .5f) { s += dens[id]; c++; }
        float lvl = c > 0 ? s / c : 1; fullLevel = fullLevel > 0 ? fullLevel + (lvl - fullLevel) * .05f : lvl;
        boolean hasB = bodies.length > 0, hasC = ckOn || drAny, cont = isContainer();
        if (clockAnim) markAnimatedClock();
        if (clockAnim && animMask == null) clockAnim = false;
        if (hasB || hasC) for (int y = 0, id = 0; y < rows; y++) for (int x = 0; x < cols; x++, id++) {
            float wx = (x + .5f) * lw, wy = (y + .5f) * lh;
            float v = hasB ? sdfShapes(wx, wy) : 1e9f;
            if (drAny && drG[id] != 0) v = -1e6f;
            if (ckOn && (clockAnim ? animMask[id] != 0 : sdfClock(wx, wy) < 0)) v = -2e6f;
            if (!clockAnim && gameMode) for (int h = 0; h < holes.length; h += 2)
                if (Math.abs(wx - holes[h]) < holeHX && Math.abs(wy - holes[h + 1]) < holeHY) { v = -3e6f; break; }
            shp[id] = v;
        }
        Pal P = getPal(C.color), P2 = getPal(C.color2);
        float fl = fullLevel > 0 ? fullLevel : 1, foamK = F.foam;
        float gm = hypot(gx, gy); if (gm == 0) gm = 1;
        float ux = -gx / gm, uy = -gy / gm;
        int off = (Math.abs(uy) > .38f ? (int) Math.signum(uy) * cols : 0) + (Math.abs(ux) > .38f ? (int) Math.signum(ux) : 0);
        int[] CC = clockColor(), SC = toRGB(C.scolor, P), HI = P.rainbow ? WHITE : P.hi;
        if (isLight(SC)) SC = contrastColor();            // la figura tampoco puede ser blanca o muy clara
        // color de los hoyos: el complementario del reloj, aclarado para que resalte sobre él
        int[] HC = rgb(Math.round((255 - CC[0]) * .6f + 102), Math.round((255 - CC[1]) * .6f + 102), Math.round((255 - CC[2]) * .6f + 102));
        int sat = Math.max(CC[0], Math.max(CC[1], CC[2])) - Math.min(CC[0], Math.min(CC[1], CC[2]));
        if (sat < 70) HC = rgb(255, 214, 0);   // reloj blanco o gris: hoyos amarillos
        float edge = Math.max(lw, lh) * .6f;
        int avail = 0, occ = 0;
        float night = C.noche != 0 ? nightFactor() : 0;
        if (overlay == null || overlay.length != n) overlay = new byte[n];
        java.util.Arrays.fill(overlay, (byte) 0);
        if (heartT > 0) {                                  // corazón que late al guardar la estética
            float sc = WW * .2f * (1 + .12f * (float) Math.sin(tClock * 14)), cx = WW / 2, cy = WH * .5f;
            for (int y = 0, id = 0; y < rows; y++) for (int x = 0; x < cols; x++, id++) {
                float X = Math.abs(((x + .5f) * lw - cx) / (sc * 1.75f)), Y = -(((y + .5f) * lh - cy) / (sc * 1.75f)) + .55f, d;
                if (Y + X > 1) d = (float) Math.sqrt(dot2(X - .25f, Y - .75f)) - (float) (Math.sqrt(2) / 4);
                else { float m = .5f * Math.max(X + Y, 0); d = (float) Math.sqrt(Math.min(dot2(X, Y - 1), dot2(X - m, Y - m))) * sign(X - Y); }
                if (d < 0) overlay[id] = 3;
            }
        }
        if (!gameMode) markLife(lw, lh);                  // el pez y la bola del fondo
        if (dropping) { int lx = (int) (dropX / lw), ly = (int) (dropY / lh); if (lx >= 0 && ly >= 0 && lx < cols && ly < rows) overlay[ly * cols + lx] = 5; }
        if (rippleT > 0) {                                  // onda de la gota
            float rad = (1 - rippleT) * WW * .25f + 4, th = Math.max(lw, lh) * .7f;
            for (int y = 0, id = 0; y < rows; y++) for (int x = 0; x < cols; x++, id++) {
                float d = hypot((x + .5f) * lw - rippleX, (y + .5f) * lh - rippleY);
                if (Math.abs(d - rad) < th && overlay[id] == 0) overlay[id] = 6;
            }
        }
        if (gameOn()) {                                   // puntaje de este minuto (izquierda) y récord (derecha)
            String sc = String.valueOf(score), bs = String.valueOf(best);
            miniText(sc, 2, 2, (byte) 1);
            miniText(bs, cols - 2 - bs.length() * 4 + 1, 2, (byte) 2);
        }
        for (int y = 0, id = 0; y < rows; y++) for (int x = 0; x < cols; x++, id++) {
            float v = dens[id] / fl;
            float b = (v - .22f) / .45f; b = b < 0 ? 0 : b > 1 ? 1 : b; b = b * b * (3 - 2 * b);
            float gr = (dens[id] - .3f) / .5f; if (gr > 0) { float gb = Math.min(1, gr) * .75f; if (gb > b) b = gb; }
            float sv = dens[id] > .01f ? spd[id] / dens[id] : 0;
            float f = Math.min(1, Math.max(0, (sv - 1.2f) / 4 * foamK));
            fluidColor(P, v, f, x, y, 0);
            float r = tmp[0], g = tmp[1], bl = tmp[2];
            if (mixOn && dens2[id] > 0) {
                float m = Math.min(1, dens2[id] / dens[id]), mm = m * m * (3 - 2 * m);
                fluidColor(P2, v, f, x, y, .5f);
                r += (tmp[0] - r) * mm; g += (tmp[1] - g) * mm; bl += (tmp[2] - bl) * mm;
            }
            float fluidB = b;
            int nbid = id + off;
            if (b > .3f && foamK > 0 && nbid >= 0 && nbid < n && dens[nbid] / fl < .22f) {
                r += (HI[0] - r) * .35f; g += (HI[1] - g) * .35f; bl += (HI[2] - bl) * .35f;
            }
            if (hasB || hasC) {
                float sd = shp[id], sb = 0; boolean solid = false;
                if (sd < -2.5e6f) {                                       // hoyo: brilla en el color opuesto al del reloj y palpita
                    float sp = creature == BALA ? 12 : 5;                  // con la bola en juego palpita más rápido
                    float pulse = .72f + .28f * (float) Math.sin(tClock * sp);
                    r = HC[0]; g = HC[1]; bl = HC[2]; b = pulse;
                    sd = 1; sb = 0;
                }
                if (sd < -1e5f) { sb = 1; solid = true; }
                else if (cont) { float a = Math.abs(sd); if (a < edge) sb = .55f * (1 - a / edge * .5f); }
                else if (sd < 0) { sb = sd > -edge ? 1 : .8f; solid = true; }
                if (solid || sb > b) {
                    int[] K = sd < -1.5e6f ? CC : SC; r = K[0]; g = K[1]; bl = K[2]; b = sb;
                    if (armed && K == SC) { float w = .5f + .5f * (float) Math.sin(tClock * 10); r += (255 - r) * w * .6f; g += (255 - g) * w * .6f; bl += (255 - bl) * w * .6f; }   // activada: palpita
                    if (goalT > 0 && sd < -1.5e6f) { float w = Math.min(1, goalT) * (.5f + .5f * (float) Math.sin(tClock * 20)); r += (255 - r) * w; g += (255 - g) * w; bl += (255 - bl) * w; }
                }
            }
            if ((creature == PENDULO || creature == TELA) && bodies.length > 0 && b < .6f && shp[id] > 0) {   // el hilo / la telaraña
                Body cb = creatureBody();
                float rt = creature == TELA ? ropeT : 1;                                   // la telaraña sale disparada desde la figura
                float ax = cb.x + (pivX - cb.x) * rt, ay = cb.y + (pivY - cb.y) * rt;
                float wx = (x + .5f) * lw, wy = (y + .5f) * lh, sx = cb.x - ax, sy = cb.y - ay, l2 = sx * sx + sy * sy;
                float t = l2 > 0 ? Math.max(0, Math.min(1, ((wx - ax) * sx + (wy - ay) * sy) / l2)) : 0;
                if (hypot(wx - ax - sx * t, wy - ay - sy * t) < Math.max(lw, lh) * .5f) { r = SC[0]; g = SC[1]; bl = SC[2]; b = creature == TELA ? .6f : .5f; }
                if (creature == TELA && rt >= 1 && hypot(wx - pivX, wy - pivY) < Math.max(lw, lh) * .9f) { r = 255; g = 255; bl = 255; b = 1; }   // punto de anclaje
            }
            if (tapShow > 0 && burst > 0 && y == rows - 3) {                            // contador de toques: un punto por toque
                int k = Math.min(burst, 8), x0 = cols / 2 - (k - 1);
                if (x >= x0 && x <= x0 + 2 * (k - 1) && (x - x0) % 2 == 0) {
                    int[] K = burst >= 4 ? CC : SC; r = K[0]; g = K[1]; bl = K[2]; b = Math.min(1, tapShow);
                }
            }
            if (overlay[id] == 1) { r = HC[0]; g = HC[1]; bl = HC[2]; b = 1; }
            else if (overlay[id] == 2) { r = 210; g = 210; bl = 210; b = .55f; }
            else if (overlay[id] == 8) { r = SC[0]; g = SC[1]; bl = SC[2]; b = 1; }          // pez
            else if (overlay[id] == 9) { r = SC[0]; g = SC[1]; bl = SC[2]; b = 1; }          // bola
            else if (overlay[id] == 5) { r = dropColor[0]; g = dropColor[1]; bl = dropColor[2]; b = 1; }
            else if (overlay[id] == 6) { r = dropColor[0]; g = dropColor[1]; bl = dropColor[2]; b = Math.max(b, rippleT * .8f); }
            else if (overlay[id] == 4) { r = SC[0]; g = SC[1]; bl = SC[2]; b = .45f; }
            else if (overlay[id] == 3) { r = 255; g = 60; bl = 110; b = Math.min(1, heartT); }
            if (night > 0) { b *= 1 - .45f * night; r *= 1 - .22f * night; g *= 1 - .08f * night; }   // de noche: más tenue y más frío
            pixels[id] = (clamp255(b * 255) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(bl);
            if (!(hasB || hasC) || shp[id] >= 0) { avail++; if (fluidB > .5f) occ++; }
        }
        hgAvail = avail; hgOccCells = occ; hgOcc = avail > 0 ? (float) occ / avail : 0;
    }

    public int offColor() { int[] o = getPal(C.color).off; return 0xFF000000 | (o[0] << 16) | (o[1] << 8) | o[2]; }
}
