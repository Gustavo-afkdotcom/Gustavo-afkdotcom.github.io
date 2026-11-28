package co.gustavo.fluidoled;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** Ajustes compartidos entre la app (página) y el fondo nativo. */
final class Store {
    static final String PREFS = "fluido";
    static final String KEY_CFG = "cfg", KEY_DRAW = "draw", KEY_DIAG = "diag";

    private Store() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static Cfg load(Context ctx) {
        SharedPreferences p = prefs(ctx);
        Cfg c = new Cfg();
        try {
            String s = p.getString(KEY_CFG, null);
            if (s != null) {
                JSONObject o = new JSONObject(s);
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
            }
        } catch (Exception ignored) {}
        try {
            String d = p.getString(KEY_DRAW, null);
            if (d != null && !d.isEmpty()) {
                JSONObject o = new JSONObject(d);
                c.setDrawingRle(o.optInt("c"), o.optInt("r"), o.optString("d", null));
            }
        } catch (Exception ignored) {}
        return c;
    }
}
