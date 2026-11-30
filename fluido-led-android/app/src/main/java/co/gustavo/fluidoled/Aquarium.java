package co.gustavo.fluidoled;

import java.util.ArrayList;

/**
 * El acuario del fondo de pantalla: peces que viven semanas.
 *
 * - La primera vez que la bola entra por la cámara salen dos crías de 5 LEDs.
 * - Cada vez que la bola entra por la cámara cae una ración de comida; los peces van por ella.
 *   Sin ración en 24 h se ven pálidos, nadan lento y crecen más despacio (nunca mueren).
 * - Bien alimentados llegan a adultos en unas 2 semanas.
 * - Dos adultos bien alimentados por unos días se cortejan y dejan 1-2 huevos en el fondo; nacen en 2-3 días.
 *   Cada cría hereda una mezcla del color y del carácter de sus padres, con un poco de azar.
 * - Máximo 6 entre peces y huevos. A los ~2 meses un pez vuelve a la cámara y no regresa.
 * - El fluido es su comida de a poquitos: lo mordisquean y baja; se recupera solo, y mucho más rápido cargando.
 * Todo corre con el reloj real: sigue pasando el tiempo aunque la pantalla esté apagada.
 */
final class Aquarium {
    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    static final long GROW_TIME = 14 * DAY, HATCH_MIN = 48 * HOUR, HATCH_MAX = 72 * HOUR, LIFE = 60 * DAY, LAY_COOLDOWN = 4 * DAY, WELL_FED = 2 * DAY;
    static final int MAX = 6;
    static final int OUT = 0, SWIM = 1, FOOD = 2, NIBBLE = 3, FETCH = 4, CARRY = 5, COURT = 6, HOME = 7, HIDDEN = 8, PLAY = 9;

    static final String[] NAMES = {"Luma", "Coral", "Nilo", "Bruma", "Pixel", "Kai", "Lía", "Tizón", "Mora", "Indi", "Brisa", "Onda", "Zafiro", "Ámbar",
            "Nube", "Chispa", "Río", "Lumen", "Neón", "Duna", "Musgo", "Cobre", "Alba", "Orión", "Vela", "Jade", "Eco", "Faro", "Lago", "Nácar"};

    static final class Fish {
        String name; int gen; float hue, sat, pers;            // pers: carácter (velocidad/curiosidad), 0.75..1.3
        long born, lastFed, fedSince, lastLaid, lastNibble, growT;
        float grow;                                           // 0 = cría de 5 LEDs, 1 = adulto
        float x, y, head, wag, t, v; int st = SWIM; float tx, ty, cx, cy; int partner = -1; long nextNibble;
        boolean leaving;                                      // solo se va para siempre el que cumplió sus 2 meses
        // energía: sube con cada bolita y se gasta sola; si come seguido (días con ración) se gasta más despacio
        float energy; long eT; int daysMask; long maskDay; float spinT, pulseT, celebT;
        int shine; long day; int today;                       // brillo: raciones comidas (máximo 4 por día cuentan)
        float patHue; int patType;                            // patrón heredado: segundo color y tipo (0 rayas, 1 puntos)
        final float[] trX = new float[14], trY = new float[14]; int trN, trI;   // estela
    }
    static final int S_SCALES = 20, S_PATTERN = 60, S_FINS = 120, S_TRAIL = 180, DAILY = 4;
    static final float E_PER = 5, E_MAX = 40;                 // minutos de energía por bolita y tope
    /** Constancia: fracción de los últimos 7 días en que comió al menos una ración (0..1). */
    float constancy(Fish f) { shiftMask(f, now()); return Integer.bitCount(f.daysMask & 0x7f) / 7f; }
    void shiftMask(Fish f, long n) {
        long dk = n / DAY;
        if (f.maskDay == 0) f.maskDay = dk;
        if (dk > f.maskDay) { long k = Math.min(31, dk - f.maskDay); f.daysMask = (int) ((f.daysMask & 0xffffffffL) << k); f.maskDay = dk; }
    }
    /** Velocidad extra: un poco fija si come con constancia + un empujón grande que dura lo que dure la energía. */
    float energyBoost(Fish f) { return 1 + .15f * constancy(f) + .4f * Math.min(1, f.energy / 20f); }
    static final class Bubble { float x, y, t; }
    final ArrayList<Bubble> bubbles = new ArrayList<>();
    void bubbles(float x, float y, int k) { for (int i = 0; i < k; i++) { Bubble b = new Bubble(); b.x = x + (s.rnd.nextFloat() - .5f) * s.ledW() * 1.5f; b.y = y; b.t = -i * .18f; bubbles.add(b); } }
    float fin(Fish f) { return f.shine >= S_FINS ? 1.35f : 1; }
    float boost(Fish f) { return 1 + Math.min(1, f.shine / 180f) * .45f; }   // con brillo nada más rápido (nunca más lento)
    static final class Egg { float x, y, hue, sat, pers, patHue; int gen, patType, shine; long laid, hatch; }
    static final class Pellet { float x, y, vx, vy; long t; }

    final Sim s;
    final ArrayList<Fish> fish = new ArrayList<>();
    final ArrayList<Egg> eggs = new ArrayList<>();
    final ArrayList<Pellet> pellets = new ArrayList<>();
    boolean hidden, wantDeliver; int lastRation;
    long timeShift;                                           // solo para pruebas: adelantar el reloj
    float pendingRain; long rainT;
    int fluidTarget;                                          // cuánto fluido había al configurar (lo que se recupera)
    final int[][] rgb = new int[8][3], prgb = new int[8][3]; final float[] halo = new float[8];

    Aquarium(Sim s) { this.s = s; }
    long now() { return System.currentTimeMillis() + timeShift; }
    boolean any() { return !fish.isEmpty(); }
    boolean active() { return any() || !eggs.isEmpty() || !pellets.isEmpty() || !bubbles.isEmpty(); }

    float sMin() { return 5 * s.WW / s.cols / 2.67f; }       // 5 LEDs de largo
    float sMax() { return Math.max(sMin() * 1.2f, Math.min(s.C.size / 100f * s.WW * .5f, s.WW * .09f)); }
    float size(Fish f) { return sMin() + (sMax() - sMin()) * f.grow; }
    boolean hungry(Fish f) { return now() - f.lastFed > DAY; }

    Fish newFish(float x, float y, float hue, float sat, float pers, int gen) {
        Fish f = new Fish();
        f.name = pickName(); f.gen = gen; f.hue = (hue % 360 + 360) % 360; f.sat = Math.max(.55f, Math.min(1, sat)); f.pers = Math.max(.75f, Math.min(1.3f, pers));
        long n = now(); f.born = n; f.lastFed = n; f.fedSince = n; f.lastLaid = n; f.growT = n; f.nextNibble = n + (3 + s.rnd.nextInt(4)) * MIN;
        f.x = x; f.y = y; f.head = (float) (Math.PI / 2 + (s.rnd.nextFloat() - .5f) * .7f); f.st = OUT; f.t = 0; f.wag = s.rnd.nextFloat() * 6;
        f.patHue = (f.hue + 150 + s.rnd.nextFloat() * 60) % 360; f.patType = s.rnd.nextInt(2);
        return f;
    }
    String pickName() {
        for (int k = 0; k < 40; k++) {
            String n = NAMES[s.rnd.nextInt(NAMES.length)]; boolean used = false;
            for (Fish f : fish) if (f.name.equals(n)) used = true;
            if (!used) return n;
        }
        return NAMES[s.rnd.nextInt(NAMES.length)] + " " + (fish.size() + 1);
    }

    // ------------------------------------------------------------------ eventos
    /** La bola entró por la cámara: la primera vez salen dos crías; después cae una ración y un pez va por la bola. */
    void ballInCamera(boolean shot) {
        if (fish.isEmpty() && eggs.isEmpty()) {
            float h1 = s.rnd.nextFloat() * 360, h2 = h1 + 120 + s.rnd.nextFloat() * 120;
            Fish a = newFish(s.camX(), s.camY(), h1, .85f + s.rnd.nextFloat() * .15f, 1.15f + s.rnd.nextFloat() * .15f, 1);   // curiosa y rápida
            Fish b = newFish(s.camX(), s.camY(), h2, .8f + s.rnd.nextFloat() * .2f, .8f + s.rnd.nextFloat() * .1f, 1);         // tranquila
            b.t = -1.1f;                                          // sale un momento después
            fish.add(a); fish.add(b);
            hidden = false;
            return;
        }
        if (!shot) return;                                        // la soltó un pez y volvió a caer: ni comida ni otra búsqueda
        dropRation();
        fetchBall(s.hX >= 0);
    }
    /** La ración depende del tiro: menos rebotes y más rápido = más comida (de 2 a 12 bolitas). */
    void dropRation() {
        float q = s.wpPts < 0 ? .5f : Math.max(0, Math.min(1, s.wpPts / 1000f));
        int count = 2 + Math.round(q * q * 10);
        lastRation = count;
        for (int k = 0; k < count; k++) {
            Pellet p = new Pellet();
            p.x = s.camX() + (s.rnd.nextFloat() - .5f) * s.ledW() * 2; p.y = s.camY() + s.ledW();
            p.vx = (s.rnd.nextFloat() - .5f) * .8f; p.vy = .3f + s.rnd.nextFloat() * .5f; p.t = now();
            pellets.add(p);
        }
    }
    Fish leader() {
        for (Fish f : fish) if (f.st == SWIM || f.st == NIBBLE || f.st == FOOD) return f;
        return null;
    }
    boolean wantFetch;
    /** Recorre la caída desde (x,y) en la dirección de la gravedad: true si llega a la altura de la huella cerca de ella sin chocar con la hora. */
    boolean fallsTo(float x, float y, float hx, float hy) {
        if (hx < 0) return true;
        float g = Sim.hypot(s.gx, s.gy); if (g < .05f) return false;
        float ux = s.gx / g, uy = s.gy / g, target = (hx - x) * ux + (hy - y) * uy, r = s.ballR();
        if (target <= 0) return false;
        for (float d = 0; d < target; d += 1.5f) {
            float px = x + ux * d, py = y + uy * d;
            if (px < 0 || py < 0 || px > s.WW || py > s.WH) return false;
            if (s.hasStatic() && s.sdfStatic(px, py) < r * 1.2f) return false;
        }
        float ex = x + ux * target, ey = y + uy * target;
        return Sim.hypot(ex - hx, ey - hy) < s.ledW() * 3;
    }
    void fetchBall(boolean deliver) {
        if (hidden) toggleHidden();                               // si estaban escondidos, salen a buscarla
        wantDeliver |= deliver;
        for (Fish f : fish) if (f.st == FETCH || f.st == CARRY) return;
        Fish f = leader();
        if (f != null) { f.st = FETCH; f.t = 0; wantFetch = false; }
        else wantFetch = true;                                    // ninguno libre ahora: el primero que quede libre va
    }
    /** Dos dedos x3: los peces se esconden en la cámara, o vuelven a salir. */
    /** Una sola vez, tras el arreglo: si quedó un pez solo y sin huevos, le llega un compañero desde la cámara. */
    boolean rescueCompanion() {
        if (fish.size() != 1 || !eggs.isEmpty()) return false;
        Fish a = fish.get(0);
        Fish b = newFish(s.camX(), s.camY(), a.hue + 120 + s.rnd.nextFloat() * 120, .85f, a.pers > 1 ? .85f : 1.15f, a.gen);
        fish.add(b); return true;
    }
    void toggleHidden() {
        if (fish.isEmpty()) return;
        hidden = !hidden;
        float d = 0;
        for (Fish f : fish) {
            if (hidden) { if (f.st != HIDDEN) { if (f.st == CARRY) dropBall(f); f.st = HOME; f.t = 0; } }
            else if (f.st == HIDDEN) { f.x = s.camX(); f.y = s.camY(); f.st = OUT; f.t = d; d -= .9f; f.head = (float) (Math.PI / 2 + (s.rnd.nextFloat() - .5f) * .7f); }
            else if (f.st == HOME && !f.leaving) { f.st = SWIM; f.t = 0; }   // iba a esconderse: se devuelve
        }
    }
    void dropBall(Fish f) { if (s.ballSt == Sim.B_CARRY) { s.ballSt = Sim.B_FREE; s.bVX = s.bVY = 0; } }

    // ------------------------------------------------------------------ paso
    void step() {
        long n = now();
        float sec = 1 / 60f, lw = s.ledW();
        // comida que cae despacio
        for (int i = pellets.size() - 1; i >= 0; i--) {
            Pellet p = pellets.get(i);
            float ax = s.gx * .25f, ay = s.gy * .25f;
            p.vx = (p.vx + ax) * .96f; p.vy = (p.vy + ay) * .96f; p.x += p.vx; p.y += p.vy;
            p.x = Math.max(1, Math.min(s.WW - 1, p.x)); p.y = Math.max(1, Math.min(s.WH - 1, p.y));
            if (s.hasStatic() && s.sdfStatic(p.x, p.y) < lw * .3f) { p.x -= p.vx; p.y -= p.vy; p.vx *= -.3f; p.vy *= -.3f; }
            if (n - p.t > 15 * MIN) pellets.remove(i);
        }
        for (int i = bubbles.size() - 1; i >= 0; i--) {          // burbujas que suben
            Bubble b = bubbles.get(i); b.t += sec;
            if (b.t > 0) { float g = Math.max(.01f, Sim.hypot(s.gx, s.gy)); b.x -= s.gx / g * .9f * (s.WW / 300f) + (float) Math.sin(b.t * 9) * .15f; b.y -= s.gy / g * .9f * (s.WW / 300f); }
            if (b.t > 1.6f) bubbles.remove(i);
        }
        // huevos que nacen
        for (int i = eggs.size() - 1; i >= 0; i--) {
            Egg e = eggs.get(i);
            if (n >= e.hatch && fish.size() < MAX) {
                Fish f = newFish(e.x, e.y, e.hue, e.sat, e.pers, e.gen);
                f.patHue = (e.patHue % 360 + 360) % 360; f.patType = e.patType; f.shine = e.shine;
                f.st = SWIM; f.head = (float) (-Math.PI / 2 + (s.rnd.nextFloat() - .5f)); s.flash = .4f;
                fish.add(f); eggs.remove(i);
            }
        }
        // el fluido se recupera solo (y mucho más rápido cargando)
        if (rainT == 0) rainT = n;
        if ("off".equals(s.C.hg) && fluidTarget > 0) {
            float hours = (n - rainT) / (float) HOUR;
            pendingRain += hours * fluidTarget * (s.charging ? .6f : .05f);
            pendingRain = Math.min(pendingRain, Math.max(0, fluidTarget - s.N));
            for (int k = 0; k < 2 && pendingRain >= 1 && s.N < fluidTarget; k++) if (s.spawn(s.WW * .9f)) pendingRain -= 1; else break;
        }
        rainT = n;
        // cortejo: dos adultos bien alimentados
        if (fish.size() >= 2 && fish.size() + eggs.size() < MAX && !hidden && s.rnd.nextInt(300) == 0) tryCourt(n);

        if (wantFetch && (s.ballSt == Sim.B_HOLE || s.ballSt == Sim.B_FREE)) { Fish f = leader(); if (f != null) { f.st = FETCH; f.t = 0; wantFetch = false; } }
        else if (s.ballSt != Sim.B_HOLE && s.ballSt != Sim.B_FREE) wantFetch = false;
        for (int i = fish.size() - 1; i >= 0; i--) {
            Fish f = fish.get(i);
            // crece con el tiempo real: rápido si comió una ración en las últimas 24 h
            long dt = Math.max(0, n - f.growT);
            long fed = Math.max(0, Math.min(n, f.lastFed + DAY) - f.growT);   // parte del intervalo en que estaba bien alimentado
            fed = Math.min(fed, dt); f.growT = n;
            float slow = n - f.lastNibble < 6 * HOUR ? .45f : .25f;          // sin ración crece despacio (algo más si mordisquea fluido)
            f.grow = Math.min(1, f.grow + (fed + (dt - fed) * slow) / (float) GROW_TIME);
            if (n - f.born > LIFE && !f.leaving && f.st != HIDDEN && f.st != OUT) { if (f.st == CARRY) dropBall(f); f.st = HOME; f.t = 0; f.leaving = true; }   // se despide
            if (stepFish(f, i, n, sec)) fish.remove(i);
        }
        if (fish.isEmpty()) hidden = false;
    }

    void tryCourt(long n) {
        Fish a = null, b = null;
        for (Fish f : fish) {
            boolean ok = f.grow >= 1 && !hungry(f) && n - f.fedSince >= WELL_FED && n - f.lastLaid >= LAY_COOLDOWN && f.st == SWIM && n - f.born < LIFE - 3 * DAY;
            if (!ok) continue;
            if (a == null) a = f; else if (b == null) { b = f; break; }
        }
        if (a == null || b == null) return;
        float cx = (a.x + b.x) / 2, cy = (a.y + b.y) / 2;
        cx = Math.max(s.WW * .25f, Math.min(s.WW * .75f, cx)); cy = Math.max(s.WH * .35f, Math.min(s.WH * .75f, cy));
        int ia = fish.indexOf(a), ib = fish.indexOf(b);
        a.st = b.st = COURT; a.t = b.t = 0; a.cx = b.cx = cx; a.cy = b.cy = cy; a.partner = ib; b.partner = ia;
    }
    void layEggs(Fish a, Fish b) {
        long n = now();
        int extra = a.shine >= S_FINS && b.shine >= S_FINS ? 1 : 0;      // padres con mucho brillo dejan más huevos
        int count = Math.min(MAX - fish.size() - eggs.size(), 1 + s.rnd.nextInt(2) + extra);
        float g = Math.max(.01f, Sim.hypot(s.gx, s.gy)), ux = s.gx / g, uy = s.gy / g;
        for (int k = 0; k < count; k++) {
            Egg e = new Egg();
            float x = a.cx + (k - .5f) * s.ledW() * 2.2f, y = a.cy;
            for (int st = 0; st < 400; st++) {                       // se hunde hasta el fondo (o hasta tocar algo)
                float nx = x + ux * 2, ny = y + uy * 2;
                if (nx < 2 || ny < 2 || nx > s.WW - 2 || ny > s.WH - 2 || (s.hasStatic() && s.sdfStatic(nx, ny) < s.ledW())) break;
                x = nx; y = ny;
            }
            e.x = x; e.y = y; e.laid = n; e.hatch = n + HATCH_MIN + (long) (s.rnd.nextFloat() * (HATCH_MAX - HATCH_MIN));
            // herencia: mezcla del color (por el camino más corto en la rueda de color) y del carácter, con un poco de azar
            float dh = ((b.hue - a.hue + 540) % 360) - 180, w = s.rnd.nextFloat();
            e.hue = a.hue + dh * w + (s.rnd.nextFloat() - .5f) * 50;
            e.sat = a.sat + (b.sat - a.sat) * w + (s.rnd.nextFloat() - .5f) * .15f;
            e.pers = a.pers + (b.pers - a.pers) * s.rnd.nextFloat() + (s.rnd.nextFloat() - .5f) * .1f;
            e.gen = Math.max(a.gen, b.gen) + 1;
            Fish pp = s.rnd.nextBoolean() ? a : b;                       // patrón de uno de los padres
            e.patHue = pp.patHue + (s.rnd.nextFloat() - .5f) * 30; e.patType = pp.patType;
            float rare = Math.min(1, (a.shine + b.shine) / 360f) * .35f;   // padres muy brillantes: más chance de algo raro
            if (s.rnd.nextFloat() < rare) { e.hue = s.rnd.nextFloat() * 360; e.patType = s.rnd.nextInt(2); e.patHue = (e.hue + 180) % 360; }
            e.shine = Math.round((a.shine + b.shine) / 2f * .2f);         // arrancan con un poco del brillo de sus padres
            eggs.add(e);
        }
        a.lastLaid = b.lastLaid = n; s.flash = .5f;
    }

    /** Mueve un pez; devuelve true si se fue por la cámara para siempre. */
    boolean stepFish(Fish f, int idx, long n, float sec) {
        f.t += sec; f.wag += (hungry(f) ? .18f : .3f) * f.pers * (1 + Math.min(1, f.energy / 20f) * .5f);
        if (f.eT == 0) f.eT = n;
        if (f.energy > 0) {                                       // se gasta: rápido si fue un atracón, despacio si come seguido
            float mins = (n - f.eT) / 60000f, half = 4 + 21 * constancy(f);
            f.energy *= (float) Math.pow(.5, mins / half); if (f.energy < .05f) f.energy = 0;
        }
        f.eT = n;
        f.pulseT = Math.max(0, f.pulseT - sec); f.spinT = Math.max(0, f.spinT - sec); f.celebT = Math.max(0, f.celebT - sec);
        if (f.st == SWIM && f.energy > 8 && f.spinT <= 0 && s.rnd.nextInt(Math.max(60, (int) (900 - f.energy * 15))) == 0) f.spinT = 1.1f;   // pirueta
        if (f.st == SWIM && f.energy > 15 && s.ballSt == Sim.B_FREE && s.wpDone && s.rnd.nextInt(700) == 0) { f.st = PLAY; f.t = 0; }        // juega con la bola
        float sz = size(f), mouthX = f.x + (float) Math.cos(f.head) * sz, mouthY = f.y + (float) Math.sin(f.head) * sz;
        float scale = s.WW / 300f, spd = (.5f + .4f * f.grow) * scale * f.pers * (hungry(f) ? .6f : 1) * boost(f) * energyBoost(f);
        float tx = Float.NaN, ty = 0;
        if (f.st == HIDDEN) return false;
        if (f.st == OUT) {
            if (f.t < 0) { f.x = s.camX(); f.y = s.camY(); return false; }   // todavía adentro
            if (f.t > 1.3f) { f.st = SWIM; f.t = 0; }
        }
        // ración en el agua: van por ella (los que no están ocupados)
        if ((f.st == SWIM || f.st == NIBBLE) && !pellets.isEmpty()) { f.st = FOOD; f.t = 0; }
        // dedo en la pantalla: los que andan libres vienen y nadan alrededor de él
        boolean toFinger = s.touching && (f.st == SWIM || f.st == NIBBLE);
        if (toFinger) {
            float trust = Math.min(1, f.shine / 120f);                   // confianza: entre más ha comido, más cerca nada
            float a = f.t * .9f * f.pers + idx * 2.1f, rr = sz * (1.4f - .5f * trust) + s.ledW();
            tx = s.tx0 + (float) Math.cos(a) * rr; ty = s.ty0 + (float) Math.sin(a) * rr;
        }
        if (!toFinger) switch (f.st) {
            case SWIM:
                if (n > f.nextNibble && s.N > 0) {                  // mordisquea la orilla del fluido de vez en cuando
                    float best = 1e9f, sg = s.F.g < 0 ? -1 : 1;
                    for (int k = 0; k < 50; k++) { int i = s.rnd.nextInt(s.N); float h = (s.px[i] * s.gx + s.py[i] * s.gy) * sg; if (h < best) { best = h; f.tx = s.px[i]; f.ty = s.py[i]; } }
                    f.st = NIBBLE; f.t = 0;
                }
                break;
            case NIBBLE:
                tx = f.tx; ty = f.ty;
                if (Sim.hypot(mouthX - f.tx, mouthY - f.ty) < Math.max(sz * .7f, s.ledW()) || f.t > 12) {
                    int eaten = 0; float rr = Math.max(sz * .55f, s.ledW() * 1.2f);
                    for (int i = s.N - 1; i >= 0 && eaten < 2; i--) { float dx = s.px[i] - mouthX, dy = s.py[i] - mouthY; if (dx * dx + dy * dy < rr * rr) { s.removeAt(i); eaten++; } }
                    if (eaten > 0) { f.lastNibble = n; s.splash(mouthX, mouthY, 2.5f, 0, 0); }
                    f.nextNibble = n + (3 + s.rnd.nextInt(4)) * MIN;
                    f.st = SWIM; f.t = 0;
                }
                break;
            case FOOD: {
                Pellet best = null; float bd = 1e9f;
                for (Pellet p : pellets) { float d = Sim.hypot(p.x - mouthX, p.y - mouthY); if (d < bd) { bd = d; best = p; } }
                if (best == null) { f.st = SWIM; break; }
                tx = best.x; ty = best.y;
                if (bd < Math.max(sz * .5f, s.ledW() * 1.2f)) {
                    pellets.remove(best);
                    if (n - f.lastFed > 30 * HOUR) f.fedSince = n;   // la racha de bien alimentado empieza de nuevo
                    f.lastFed = n;
                    long dk = n / DAY; if (dk != f.day) { f.day = dk; f.today = 0; }
                    if (f.today < DAILY) { f.today++; f.shine++; if (f.shine == S_SCALES || f.shine == S_PATTERN || f.shine == S_FINS || f.shine == S_TRAIL) s.flash = .6f; if (f.today == DAILY) f.celebT = 1.6f; }   // lleno por hoy: celebra
                    f.energy = Math.min(E_MAX, f.energy + E_PER); f.pulseT = .6f;   // energía y destello al instante
                    shiftMask(f, n); f.daysMask |= 1;
                    bubbles(mouthX, mouthY, 2 + s.rnd.nextInt(2));
                }
                break;
            }
            case FETCH:
                if (f.t > 25) { f.st = SWIM; f.t = 0; wantFetch = true; break; }
                if (s.ballSt == Sim.B_HOLE) { tx = s.camX(); ty = s.camY() + sz * .3f; }
                else if (s.ballSt == Sim.B_FREE || s.ballSt == Sim.B_LAUNCH) { tx = s.bX; ty = s.bY; }
                else { f.st = SWIM; break; }
                float bx = s.ballSt == Sim.B_HOLE ? s.camX() : s.bX, by = s.ballSt == Sim.B_HOLE ? s.camY() : s.bY;
                if (Sim.hypot(mouthX - bx, mouthY - by) < Math.max(sz * .5f, s.ledW() * 1.5f)) {
                    boolean gravityBrings = fallsTo(mouthX, mouthY, s.hX, s.hY);   // ¿cae sola hasta la huella sin chocar con nada?
                    if (gravityBrings || !wantDeliver || s.hX < 0) {   // la gravedad la lleva: la suelta afuera de la cámara
                        boolean fromHole = s.ballSt == Sim.B_HOLE;
                        if (fromHole) s.releaseFromCamera((float) Math.cos(f.head) * .5f, (float) Math.sin(f.head) * .5f);
                        else { s.ballSt = Sim.B_FREE; s.bX = mouthX; s.bY = mouthY; s.bVX = (float) Math.cos(f.head) * .5f; s.bVY = (float) Math.sin(f.head) * .5f; s.bT = 1; }
                        if (wantDeliver && gravityBrings) s.newRound();       // te la entregó: empieza un tiro nuevo
                        wantDeliver = false;
                        f.st = SWIM; f.t = 0;
                    } else { s.ballSt = Sim.B_CARRY; f.st = CARRY; f.t = 0; }
                }
                break;
            case CARRY:
                tx = s.hX; ty = s.hY;
                s.bX = mouthX; s.bY = mouthY;
                if (Sim.hypot(mouthX - s.hX, mouthY - s.hY) < s.ledW() * 1.5f || f.t > 20) {
                    s.ballSt = Sim.B_FREE; s.bVX = s.bVY = 0; s.bT = 1; wantDeliver = false; f.st = SWIM; f.t = 0;
                    s.newRound();                                         // te la dejó en la huella: empieza un tiro nuevo
                }
                break;
            case COURT: {                                         // nadan juntos en círculos ~20 s y dejan los huevos
                Fish p = f.partner >= 0 && f.partner < fish.size() ? fish.get(f.partner) : null;
                if (p == null || p.st != COURT) { f.st = SWIM; f.partner = -1; break; }
                float ang = f.t * 1.4f + (idx < f.partner ? 0 : (float) Math.PI), r = sz * 1.6f;
                tx = f.cx + (float) Math.cos(ang) * r; ty = f.cy + (float) Math.sin(ang) * r;
                if (f.t > 20 && idx < f.partner) { layEggs(f, p); f.st = SWIM; p.st = SWIM; f.partner = p.partner = -1; f.t = p.t = 0; }
                break;
            }
            case PLAY: {                                          // empuja la bola con la nariz (sin comida: no cuenta como tiro)
                if (s.ballSt != Sim.B_FREE || f.t > 10) { f.st = SWIM; f.t = 0; break; }
                tx = s.bX; ty = s.bY;
                if (Sim.hypot(mouthX - s.bX, mouthY - s.bY) < Math.max(sz * .6f, s.ledW() * 1.5f)) {
                    float k = 1.5f + f.energy / 20f;
                    s.bVX += (float) Math.cos(f.head) * k; s.bVY += (float) Math.sin(f.head) * k - .6f;
                    s.wpDone = true; s.camCool = .8f;
                    f.st = SWIM; f.t = 0; f.spinT = s.rnd.nextBoolean() ? .9f : 0;
                }
                break;
            }
            case HOME:
                tx = s.camX(); ty = s.camY();
                if (Sim.hypot(f.x - s.camX(), f.y - s.camY()) < Math.max(sz * .4f, s.ledW())) {
                    s.flash = .4f;
                    if (f.leaving) return true;                   // cumplió su vida: se fue
                    if (hidden) { f.st = HIDDEN; return false; }  // escondido en la cámara
                    f.st = OUT; f.t = 0; f.head = (float) (Math.PI / 2 + (s.rnd.nextFloat() - .5f) * .7f);   // ya no hay que esconderse: vuelve a salir
                    return false;
                }
                break;
        }
        // ---- nado ----
        float desired;
        if (f.st == OUT) desired = f.head;
        else if (!Float.isNaN(tx)) desired = (float) Math.atan2(ty - f.y, tx - f.x);
        else desired = f.head + spd / (s.WW * .2f) + (float) Math.sin(f.t * .7f * f.pers + idx) * .012f;
        if (f.st != OUT && f.st != HOME && Float.isNaN(tx)) {
            float m = sz * 1.6f, lx = f.x + (float) Math.cos(f.head) * sz * 3, ly = f.y + (float) Math.sin(f.head) * sz * 3;
            if (lx < m || lx > s.WW - m || ly < m || ly > s.WH - m) desired = (float) Math.atan2(s.WH / 2 - f.y, s.WW / 2 - f.x);
            for (Fish o : fish) if (o != f && o.st != HIDDEN) {   // no se encima con los demás
                float dx = f.x - o.x, dy = f.y - o.y, d = Sim.hypot(dx, dy), lim = (sz + size(o)) * 1.1f;
                if (d < lim && d > .01f) desired += .04f * Math.signum((float) Math.sin(Math.atan2(dy, dx) - f.head));
            }
        }
        boolean errand = toFinger || f.st == FETCH || f.st == CARRY || f.st == HOME || f.st == FOOD || f.st == PLAY;
        if (f.st != OUT && !errand && s.hasStatic()) {             // esquiva la hora (con un encargo pasa por detrás)
            float ax = f.x + (float) Math.cos(f.head) * sz * 2.2f, ay = f.y + (float) Math.sin(f.head) * sz * 2.2f;
            if (s.sdfStatic(ax, ay) < sz * .8f) {
                float l = s.sdfStatic(f.x + (float) Math.cos(f.head - .8f) * sz * 2.2f, f.y + (float) Math.sin(f.head - .8f) * sz * 2.2f);
                float rr = s.sdfStatic(f.x + (float) Math.cos(f.head + .8f) * sz * 2.2f, f.y + (float) Math.sin(f.head + .8f) * sz * 2.2f);
                if (Float.isNaN(tx) || Sim.hypot(tx - f.x, ty - f.y) > sz * 2) desired = f.head + (l > rr ? -1.1f : 1.1f);
            }
        }
        float diff = desired - f.head;
        while (diff > Math.PI) diff -= 2 * Math.PI;
        while (diff < -Math.PI) diff += 2 * Math.PI;
        if ((f.spinT > 0 || f.celebT > 0) && Float.isNaN(tx)) f.head += .2f;      // pirueta / vuelta de celebración
        else f.head += Math.max(-.07f * f.pers, Math.min(.07f * f.pers, diff));
        float v = f.st == OUT ? spd * .7f : (Float.isNaN(tx) ? spd : spd * (f.st == COURT ? 1.2f : 1.5f));
        if (toFinger) { float d = Sim.hypot(tx - f.x, ty - f.y); v = spd * Math.min(1.8f + Math.min(1, f.shine / 120f), .6f + d / (sz * 3)); }   // llega rápido y frena cerca
        f.x += (float) Math.cos(f.head) * v; f.y += (float) Math.sin(f.head) * v; f.v = v;
        if (f.shine >= S_TRAIL && ((int) (f.t * 60)) % 3 == 0) { float bx = f.x - (float) Math.cos(f.head) * sz * 1.6f, by = f.y - (float) Math.sin(f.head) * sz * 1.6f; f.trX[f.trI] = bx; f.trY[f.trI] = by; f.trI = (f.trI + 1) % f.trX.length; f.trN = Math.min(f.trN + 1, f.trX.length); }
        if (f.st != OUT && f.st != HOME) { f.x = Math.max(1, Math.min(s.WW - 1, f.x)); f.y = Math.max(1, Math.min(s.WH - 1, f.y)); }
        float pr = sz * 1.1f;                                     // aparta el fluido al nadar
        for (int i = 0; i < s.N; i++) { float dx = s.px[i] - f.x, dy = s.py[i] - f.y, d2 = dx * dx + dy * dy; if (d2 < pr * pr && d2 > 1e-4f) { float d = (float) Math.sqrt(d2), k = (1 - d / pr) * .35f; s.vx[i] += dx / d * k; s.vy[i] += dy / d * k; } }
        return false;
    }

    // ------------------------------------------------------------------ forma y dibujo
    static float sdfFish(float x, float y, float sz, float wag) { return sdfFish(x, y, sz, wag, 1); }
    /** fin > 1: aletas y cola más largas y más onduladas (el cuerpo no engorda). */
    static float sdfFish(float x, float y, float sz, float wag, float fin) {
        float yb = y - .12f * sz * fin * (float) Math.sin(wag - x / sz * 1.3f) * (x < 0 ? 1f : .35f);
        float a = sz, bb = .58f * sz;
        float dBody = (Sim.hypot(x / a, yb / bb) - 1) * Math.min(a, bb);
        float jx = -.82f * sz, phi = .6f * fin * (float) Math.sin(wag);
        float tx0 = x - jx, c = (float) Math.cos(-phi), sn = (float) Math.sin(-phi);
        float tx = tx0 * c - yb * sn, ty = tx0 * sn + yb * c, lt = .85f * sz * fin;
        float dTail = Math.max(Math.max(Math.abs(ty) - (-tx) * (.6f * sz * (float) Math.sqrt(fin) / lt), tx), -tx - lt) * .8f;
        float d = Math.min(dBody, dTail);
        if (fin > 1) {                                          // aleta de arriba
            float fx = x + .1f * sz, fy = -yb - .45f * sz;
            float dFin = Math.max(Math.max(-fy, fy - .38f * sz * fin + Math.abs(fx) * .9f), Math.abs(fx) - .35f * sz) * .8f;
            d = Math.min(d, dFin);
        }
        return d;
    }
    float sdf(Fish f, float x, float y) {
        float c = (float) Math.cos(-f.head), sn = (float) Math.sin(-f.head), dx = x - f.x, dy = y - f.y;
        return sdfFish(dx * c - dy * sn, dx * sn + dy * c, size(f), f.wag, fin(f));
    }
    boolean solid(Fish f) { return f.st != HIDDEN && f.st != OUT && !(f.st == HOME && Sim.hypot(f.x - s.camX(), f.y - s.camY()) < size(f) * 2); }

    void mark(byte[] ov, float lw, float lh) {
        int cols = s.cols, rows = s.rows;
        for (int i = 0; i < fish.size() && i < 8; i++) {
            Fish f = fish.get(i);
            if (f.st == HIDDEN || (f.st == OUT && f.t < 0)) continue;
            float pale = hungry(f) ? .45f : 1;                     // con hambre se ve pálido
            float sat = f.shine >= S_SCALES ? Math.min(1, f.sat * 1.15f + .05f) : f.sat;   // escamas brillantes: color más vivo
            float en = Math.min(1, f.energy / 20f);
            sat = Math.min(1, sat + .15f * en);                    // con energía: más vivo
            halo[i] = f.energy > .5f ? Math.min(.55f, .12f + .45f * Math.min(1, f.energy / E_MAX)) : 0;
            int[] c = Sim.hexRgb(Aesthetics.hsv(f.hue, sat * pale, hungry(f) ? .75f : 1));
            rgb[i][0] = c[0]; rgb[i][1] = c[1]; rgb[i][2] = c[2];
            int[] pc = Sim.hexRgb(Aesthetics.hsv(f.patHue, .9f * pale, hungry(f) ? .7f : 1));
            prgb[i][0] = pc[0]; prgb[i][1] = pc[1]; prgb[i][2] = pc[2];
            float sz = size(f), R = sz * 2.1f * fin(f);
            if (f.shine >= S_TRAIL) for (int k = 0; k < f.trN; k++) {       // estela de luz
                int tx = (int) (f.trX[k] / lw), ty = (int) (f.trY[k] / lh);
                if (tx >= 0 && ty >= 0 && tx < cols && ty < rows && ov[ty * cols + tx] == 0) ov[ty * cols + tx] = (byte) (60 + i);
            }
            if (halo[i] > 0 || f.celebT > 0) {                   // halo suave alrededor (y chispas si celebra)
                float hr = Math.max(lw, lh) * 1.3f;
                int hx0 = Math.max(0, (int) ((f.x - R - hr) / lw)), hx1 = Math.min(cols - 1, (int) ((f.x + R + hr) / lw)), hy0 = Math.max(0, (int) ((f.y - R - hr) / lh)), hy1 = Math.min(rows - 1, (int) ((f.y + R + hr) / lh));
                for (int y = hy0; y <= hy1; y++) for (int x = hx0; x <= hx1; x++) {
                    float px = (x + .5f) * lw, py = (y + .5f) * lh, d = sdf(f, px, py);
                    int id = y * cols + x;
                    if (d > Math.min(lw, lh) * .2f && d < hr && ov[id] == 0) {
                        if (f.celebT > 0 && ((x * 31 + y * 17 + (int) (f.celebT * 20)) % 7) == 0) ov[id] = (byte) (80 + i);   // chispas
                        else if (halo[i] > 0) ov[id] = (byte) (70 + i);
                    }
                }
            }
            float glintX = f.pulseT > 0 ? (1 - f.pulseT / .6f) * sz * 2.4f - sz * 1.2f : f.shine >= S_SCALES ? ((f.t * .35f + i * .37f) % 2.5f - .6f) * sz * 2.4f - sz * 1.2f : 1e9f;   // destello que recorre el cuerpo cada tanto
            float cc = (float) Math.cos(-f.head), ss = (float) Math.sin(-f.head);
            int x0 = Math.max(0, (int) ((f.x - R) / lw)), x1 = Math.min(cols - 1, (int) ((f.x + R) / lw)), y0 = Math.max(0, (int) ((f.y - R) / lh)), y1 = Math.min(rows - 1, (int) ((f.y + R) / lh));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                float px = (x + .5f) * lw, py = (y + .5f) * lh;
                if (sdf(f, px, py) < Math.min(lw, lh) * .2f) {
                    int id = y * cols + x; if (ov[id] != 0 || (s.clockShown() && !s.clockAnim && s.sdfClock(px, py) < 0)) continue;
                    float dx = px - f.x, dy = py - f.y, lx = dx * cc - dy * ss, ly = dx * ss + dy * cc;
                    byte code = (byte) (20 + i);
                    if (f.shine >= S_PATTERN && lx > -.8f * sz && lx < .75f * sz) {   // patrón en el cuerpo
                        boolean on = f.patType == 0 ? ((int) Math.floor((lx / sz + 2) * 3.2f)) % 2 == 0
                                                    : ((((x * 7 + y * 13 + i * 5)) % 5) == 0 && Math.abs(ly) < .4f * sz);
                        if (on) code = (byte) (40 + i);
                    }
                    if (Math.abs(lx - glintX) < Math.max(lw, lh) * .8f) code = (byte) (50 + i);
                    ov[id] = code;
                }
            }
        }
        for (Egg e : eggs) { int x = (int) (e.x / lw), y = (int) (e.y / lh); if (x >= 0 && y >= 0 && x < cols && y < rows && ov[y * cols + x] == 0) ov[y * cols + x] = 30; }
        for (Bubble b : bubbles) { if (b.t < 0) continue; int x = (int) (b.x / lw), y = (int) (b.y / lh); if (x >= 0 && y >= 0 && x < cols && y < rows && ov[y * cols + x] == 0) ov[y * cols + x] = 32; }
        for (Pellet p : pellets) { int x = (int) (p.x / lw), y = (int) (p.y / lh); if (x >= 0 && y >= 0 && x < cols && y < rows && ov[y * cols + x] == 0) ov[y * cols + x] = 31; }
    }
    int[] eggColor() {
        if (eggs.isEmpty()) return new int[]{255, 255, 255};
        Egg e = eggs.get(0);
        return Sim.hexRgb(Aesthetics.hsv(e.hue, Math.max(.3f, e.sat * .6f), 1));
    }

    // ------------------------------------------------------------------ guardar (texto simple, sin json para poder probarlo fuera del cel)
    String save() {
        StringBuilder b = new StringBuilder("v2;").append(hidden ? 1 : 0).append(';').append(fluidTarget).append(';');
        for (Fish f : fish) b.append("F,").append(f.name.replace(",", " ")).append(',').append(f.gen).append(',').append(f.hue).append(',').append(f.sat).append(',').append(f.pers)
                .append(',').append(f.born).append(',').append(f.lastFed).append(',').append(f.fedSince).append(',').append(f.lastLaid).append(',').append(f.lastNibble)
                .append(',').append(f.grow).append(',').append(f.x / s.WW).append(',').append(f.y / s.WH).append(',').append(f.head).append(',').append(f.st == HIDDEN || f.st == HOME && hidden ? 1 : 0)
                .append(',').append(f.shine).append(',').append(f.day).append(',').append(f.today).append(',').append(f.patHue).append(',').append(f.patType)
                .append(',').append(f.energy).append(',').append(f.eT).append(',').append(f.daysMask).append(',').append(f.maskDay).append(';');
        for (Egg e : eggs) b.append("E,").append(e.x / s.WW).append(',').append(e.y / s.WH).append(',').append(e.hue).append(',').append(e.sat).append(',').append(e.pers)
                .append(',').append(e.gen).append(',').append(e.laid).append(',').append(e.hatch)
                .append(',').append(e.patHue).append(',').append(e.patType).append(',').append(e.shine).append(';');
        return b.toString();
    }
    void load(String st) {
        fish.clear(); eggs.clear(); pellets.clear();
        if (st == null || st.isEmpty()) return;
        try {
            if (!st.startsWith("v2;")) {                           // la versión de un solo pez: se vuelve el primero del acuario
                String[] a = st.split("\\|");
                Fish f = newFish(Float.parseFloat(a[2]) * s.WW, Float.parseFloat(a[3]) * s.WH, s.rnd.nextFloat() * 360, .9f, 1.1f, 1);
                f.born = Long.parseLong(a[1]); f.grow = Math.min(.15f, Float.parseFloat(a[0])); f.st = SWIM; f.head = Float.parseFloat(a[4]);
                fish.add(f);
                Fish g = newFish(s.camX(), s.camY(), f.hue + 120 + s.rnd.nextFloat() * 120, .85f, .85f, 1);   // y llega su compañero, recién salido de la cámara
                fish.add(g);
                return;
            }
            String[] parts = st.split(";");
            hidden = "1".equals(parts[1]); fluidTarget = Integer.parseInt(parts[2]);
            for (int k = 3; k < parts.length; k++) {
                String[] a = parts[k].split(",");
                if (a[0].equals("F")) {
                    Fish f = new Fish();
                    f.name = a[1]; f.gen = Integer.parseInt(a[2]); f.hue = Float.parseFloat(a[3]); f.sat = Float.parseFloat(a[4]); f.pers = Float.parseFloat(a[5]);
                    f.born = Long.parseLong(a[6]); f.lastFed = Long.parseLong(a[7]); f.fedSince = Long.parseLong(a[8]); f.lastLaid = Long.parseLong(a[9]); f.lastNibble = Long.parseLong(a[10]);
                    f.grow = Float.parseFloat(a[11]); f.x = Float.parseFloat(a[12]) * s.WW; f.y = Float.parseFloat(a[13]) * s.WH; f.head = Float.parseFloat(a[14]);
                    f.st = "1".equals(a[15]) ? HIDDEN : SWIM; f.growT = now(); f.nextNibble = now() + (1 + s.rnd.nextInt(4)) * MIN; f.wag = s.rnd.nextFloat() * 6;
                    if (a.length > 20) { f.shine = Integer.parseInt(a[16]); f.day = Long.parseLong(a[17]); f.today = Integer.parseInt(a[18]); f.patHue = Float.parseFloat(a[19]); f.patType = Integer.parseInt(a[20]); }
                    else { f.patHue = (f.hue + 170) % 360; f.patType = s.rnd.nextInt(2); }
                    if (a.length > 24) { f.energy = Float.parseFloat(a[21]); f.eT = Long.parseLong(a[22]); f.daysMask = Integer.parseInt(a[23]); f.maskDay = Long.parseLong(a[24]); }
                    fish.add(f);
                } else if (a[0].equals("E")) {
                    Egg e = new Egg();
                    e.x = Float.parseFloat(a[1]) * s.WW; e.y = Float.parseFloat(a[2]) * s.WH; e.hue = Float.parseFloat(a[3]); e.sat = Float.parseFloat(a[4]); e.pers = Float.parseFloat(a[5]);
                    e.gen = Integer.parseInt(a[6]); e.laid = Long.parseLong(a[7]); e.hatch = Long.parseLong(a[8]);
                    if (a.length > 11) { e.patHue = Float.parseFloat(a[9]); e.patType = Integer.parseInt(a[10]); e.shine = Integer.parseInt(a[11]); } else e.patHue = (e.hue + 170) % 360;
                    eggs.add(e);
                }
            }
        } catch (Exception ignored) {}
    }
    /** Resumen para la app: una línea por pez (nombre|generación|días|tamaño %|tono|hambre|estado) y una por huevo. */
    String info() {
        long n = now(); StringBuilder b = new StringBuilder();
        String[] stN = {"saliendo", "nadando", "comiendo", "mordisqueando", "va por la bola", "lleva la bola", "cortejando", "volviendo a la cámara", "escondido"};
        for (Fish f : fish) b.append("F|").append(f.name).append('|').append(f.gen).append('|').append((n - f.born) / DAY).append('|').append(Math.round(f.grow * 100))
                .append('|').append(Math.round(f.hue)).append('|').append(hungry(f) ? 1 : 0).append('|').append(stN[Math.max(0, Math.min(8, f.st))]).append('|').append(Math.max(0, (LIFE - (n - f.born)) / DAY))
                .append('|').append(f.shine).append('|').append(Math.round(f.patHue)).append('|').append(f.today)
                .append('|').append(Math.round(f.energy)).append('|').append(Math.round(constancy(f) * 7)).append('\n');
        for (Egg e : eggs) b.append("E|").append(e.gen).append('|').append(Math.max(0, (e.hatch - n) / HOUR)).append('|').append(Math.round(e.hue)).append('\n');
        return b.toString();
    }
}
