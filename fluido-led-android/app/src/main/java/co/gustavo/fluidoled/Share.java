package co.gustavo.fluidoled;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.OutputStream;

/** Imagen del récord en LEDs (con la estética actual) para compartir por WhatsApp u otras apps. */
final class Share {
    private Share() {}

    static void shareRecord(Activity a) {
        try {
            int best = Store.prefs(a).getInt(GameActivity.KEY_BEST, 0);
            Cfg c = Store.load(a);
            if ("ninguna".equals(c.shape) || "recipiente".equals(c.mode)) { c.shape = "anillo"; c.mode = "fijo"; c.size = 19; c.nshapes = 1; }
            c.clock = 1; c.hg = "off";
            int W = 1080, H = 1350, band = 230;
            Sim sim = new Sim();
            sim.gameMode = true;
            sim.configure(c, W, H - band);
            sim.best = best; sim.score = best;
            sim.setGravity(0, 9.8f);
            for (int i = 0; i < 90; i++) sim.frame(16.67f);   // que el fluido se acomode
            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            cv.drawColor(Color.BLACK);
            LedRenderer r = new LedRenderer();
            r.prepare(W, H - band, sim.cols, sim.rows, c.liso != 0 ? "liso" : c.led, c.off != 0, sim.offColor());
            r.draw(cv, sim.pixels, c.glow);
            r.recycle();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            p.setColor(0xFFFF7A1A); p.setTextSize(64);
            cv.drawText(best == 1 ? "Mi récord: 1 bola en un minuto" : "Mi récord: " + best + " bolas en un minuto", 60, H - band + 100, p);
            p.setTypeface(Typeface.DEFAULT); p.setColor(0xFFB8C0C8); p.setTextSize(40);
            cv.drawText("Fluido LED · " + Aesthetics.label(c), 60, H - band + 170, p);

            Uri uri;
            String name = "fluido-led-record-" + System.currentTimeMillis() + ".png";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Fluido LED");
                uri = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) throw new Exception("sin acceso a imágenes");
                try (OutputStream o = a.getContentResolver().openOutputStream(uri)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); }
            } else {
                String s = MediaStore.Images.Media.insertImage(a.getContentResolver(), bmp, name, "Fluido LED");
                if (s == null) throw new Exception("sin acceso a imágenes");
                uri = Uri.parse(s);
            }
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_TEXT, "¿Cuántas bolas metes tú antes de que cambie el minuto? Fluido LED");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(i, "Compartir récord"));
        } catch (Exception e) {
            Toast.makeText(a, "No se pudo crear la imagen: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
