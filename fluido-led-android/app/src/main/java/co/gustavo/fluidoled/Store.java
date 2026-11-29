package co.gustavo.fluidoled;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** Ajustes compartidos entre la app (página) y el fondo nativo. */
final class Store {
    static final String PREFS = "fluido";
    static final String KEY_CFG = "cfg", KEY_DRAW = "draw", KEY_DIAG = "diag";

    private Store() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static final String KEY_FAVS = "favs", KEY_FAV_IDX = "favIdx";

    static Cfg load(Context ctx) {
        SharedPreferences p = prefs(ctx);
        Cfg c = new Cfg();
        try { String s = p.getString(KEY_CFG, null); if (s != null) apply(c, new JSONObject(s)); } catch (Exception ignored) {}
        try {
            String d = p.getString(KEY_DRAW, null);
            if (d != null && !d.isEmpty()) {
                JSONObject o = new JSONObject(d);
                c.setDrawingRle(o.optInt("c"), o.optInt("r"), o.optString("d", null));
            }
        } catch (Exception ignored) {}
        return c;
    }

    /** Copia en c los ajustes presentes en o (los que faltan se quedan como están). */
    static void apply(Cfg c, JSONObject o) {
        c.fluid = o.optString("fluid", c.fluid);
        c.color = o.optString("color", c.color);
        c.color2 = o.optString("color2", c.color2);
        c.led = o.optString("led", c.led);
        c.shape = o.optString("shape", c.shape);
        c.mode = o.optString("mode", c.mode);
        c.scolor = o.optString("scolor", c.scolor);
        c.ccolor = o.optString("ccolor", o.optString("scolor", c.ccolor));
        c.hg = o.optString("hg", c.hg);
        c.holes = o.optString("holes", c.holes);
        c.estetica = o.optString("estetica", c.estetica);
        c.mix = o.optInt("mix", c.mix);
        c.off = o.optInt("off", c.off);
        c.glow = o.optInt("glow", c.glow);
        c.cols = o.optInt("cols", c.cols);
        c.rows = o.optInt("rows", c.rows);
        c.fill = o.optInt("fill", c.fill);
        c.grav = o.optInt("grav", c.grav);
        c.nshapes = o.optInt("nshapes", c.nshapes);
        c.size = o.optInt("size", c.size);
        c.clock = o.optInt("clock", c.clock);
        c.c24 = o.optInt("c24", c.c24);
        c.csize = o.optInt("csize", c.csize);
        c.flow = o.optInt("flow", c.flow);
        c.tsens = o.optInt("tsens", c.tsens);
        c.noche = o.optInt("noche", c.noche);
        c.liso = o.optInt("liso", c.liso);
        c.gotas = o.optInt("gotas", c.gotas);
    }

    /** Solo la parte estética (lo que cambia entre variaciones). */
    static JSONObject looks(Cfg c) {
        JSONObject o = new JSONObject();
        try {
            o.put("fluid", c.fluid); o.put("color", c.color); o.put("color2", c.color2); o.put("mix", c.mix);
            o.put("led", c.led); o.put("off", c.off); o.put("glow", c.glow); o.put("cols", c.cols); o.put("rows", c.rows);
            o.put("fill", c.fill); o.put("grav", c.grav); o.put("scolor", c.scolor); o.put("ccolor", c.ccolor);
        } catch (Exception ignored) {}
        return o;
    }

    static JSONArray favorites(Context ctx) {
        try { return new JSONArray(prefs(ctx).getString(KEY_FAVS, "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    /** Guarda la estética como favorita con su etiqueta; devuelve la etiqueta. */
    static String addFavorite(Context ctx, Cfg c) {
        JSONArray a = favorites(ctx);
        String label = Aesthetics.label(c);
        int same = 0;
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null && a.optJSONObject(i).optString("label").startsWith(label)) same++;
        if (same > 0) label = label + " " + (same + 1);
        try {
            JSONObject f = new JSONObject();
            f.put("label", label); f.put("cfg", looks(c)); f.put("t", System.currentTimeMillis());
            a.put(f);
            prefs(ctx).edit().putString(KEY_FAVS, a.toString()).apply();
        } catch (Exception ignored) {}
        return label;
    }
    /** Siguiente favorita para la rotación (null si no hay). */
    static Cfg nextFavorite(Context ctx, Cfg base) {
        JSONArray a = favorites(ctx);
        if (a.length() == 0) return null;
        SharedPreferences p = prefs(ctx);
        int i = (p.getInt(KEY_FAV_IDX, -1) + 1) % a.length();
        p.edit().putInt(KEY_FAV_IDX, i).apply();
        Cfg c = base.copy();
        JSONObject f = a.optJSONObject(i);
        if (f != null && f.optJSONObject("cfg") != null) apply(c, f.optJSONObject("cfg"));
        Aesthetics.lockClock(base, c, null);   // la hora conserva su tamaño
        return c;
    }
    /** Gesto de dos dedos en el inicio: alterna entre la predeterminada (o tus favoritas) y el modo al azar. Devuelve true si quedó al azar. */
    static boolean toggleAzar(Context ctx) {
        SharedPreferences p = prefs(ctx);
        try {
            JSONObject o = new JSONObject(p.getString(KEY_CFG, "{}"));
            String est = o.optString("estetica", "fija");
            boolean toAzar = !"aleatoria".equals(est);
            if (toAzar) { p.edit().putString("prevEst", est).apply(); o.put("estetica", "aleatoria"); }
            else o.put("estetica", p.getString("prevEst", "fija"));
            p.edit().putString(KEY_CFG, o.toString()).apply();
            return toAzar;
        } catch (Exception e) { return false; }
    }
    static final String KEY_BAN = "ban", KEY_CURRENT = "current", KEY_SKIP = "skip";
    /** Restricciones guardadas desde la app o con el gesto de "no me gusta". */
    static Aesthetics.Ban ban(Context ctx) {
        Aesthetics.Ban b = new Aesthetics.Ban();
        try {
            JSONObject o = new JSONObject(prefs(ctx).getString(KEY_BAN, "{}"));
            String[] keys = {"fluid", "led", "hue", "combo"};
            java.util.Set<?>[] sets = {b.fluid, b.led, b.hue, b.combo};
            for (int k = 0; k < keys.length; k++) {
                JSONArray a = o.optJSONArray(keys[k]);
                if (a != null) for (int i = 0; i < a.length(); i++) ((java.util.Set<String>) sets[k]).add(a.optString(i));
            }
        } catch (Exception ignored) {}
        return b;
    }
    /** "No me gusta": esta combinación exacta no vuelve a salir. Devuelve su etiqueta. */
    static String banCombo(Context ctx, Cfg c) {
        String label = Aesthetics.label(c);
        try {
            JSONObject o = new JSONObject(prefs(ctx).getString(KEY_BAN, "{}"));
            JSONArray a = o.optJSONArray("combo"); if (a == null) { a = new JSONArray(); o.put("combo", a); }
            boolean has = false; for (int i = 0; i < a.length(); i++) if (label.equals(a.optString(i))) has = true;
            if (!has) a.put(label);
            prefs(ctx).edit().putString(KEY_BAN, o.toString()).apply();
        } catch (Exception ignored) {}
        return label;
    }
    static final String KEY_DIGITS = "digits";
    /** Récord por último dígito de la hora y la hora en que se hizo. */
    static void loadDigitRecords(Context ctx, Sim sim) {
        try {
            JSONObject o = new JSONObject(prefs(ctx).getString(KEY_DIGITS, "{}"));
            JSONArray d = o.optJSONArray("d"), t = o.optJSONArray("t");
            for (int i = 0; i < 10; i++) { sim.bestDigit[i] = d != null ? d.optInt(i, 0) : 0; sim.bestDigitTime[i] = t != null ? t.optString(i, "") : ""; }
        } catch (Exception ignored) {}
    }
    static void saveDigitRecords(Context ctx, Sim sim) {
        try {
            JSONArray d = new JSONArray(), t = new JSONArray();
            for (int i = 0; i < 10; i++) { d.put(sim.bestDigit[i]); t.put(sim.bestDigitTime[i] == null ? "" : sim.bestDigitTime[i]); }
            JSONObject o = new JSONObject(); o.put("d", d); o.put("t", t);
            prefs(ctx).edit().putString(KEY_DIGITS, o.toString()).apply();
        } catch (Exception ignored) {}
    }
}
