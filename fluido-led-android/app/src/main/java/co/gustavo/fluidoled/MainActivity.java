package co.gustavo.fluidoled;

import android.Manifest;
import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private WebView web;
    private PermissionRequest pendingMic;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = Page.create(this);
        web.addJavascriptInterface(new Bridge(), "FluidoApp");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest req) {
                runOnUiThread(() -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        req.grant(req.getResources());
                    } else {
                        pendingMic = req;
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
                    }
                });
            }
        });
        setContentView(web);
        hideBars();
        web.loadUrl(Page.URL + "?app=1");
    }

    private void hideBars() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (pendingMic == null) return;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) pendingMic.grant(pendingMic.getResources());
        else pendingMic.deny();
        pendingMic = null;
    }

    @Override protected void onResume() { super.onResume(); web.onResume(); hideBars(); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    void openWallpaperPicker() {
        try {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, FluidoWallpaper.class));
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
                Toast.makeText(this, "Elige \"Fluido LED\" en la lista", Toast.LENGTH_LONG).show();
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(this, "Ve a Ajustes › Fondo de pantalla › Fondos animados › Fluido LED", Toast.LENGTH_LONG).show();
            }
        }
    }

    final class Bridge {
        @JavascriptInterface public void setWallpaper() { runOnUiThread(MainActivity.this::openWallpaperPicker); }
        /** La página guarda aquí sus ajustes para que el fondo nativo los lea. */
        @JavascriptInterface public void saveConfig(String json) { Store.prefs(MainActivity.this).edit().putString(Store.KEY_CFG, json).apply(); }
        @JavascriptInterface public void play() { runOnUiThread(() -> startActivity(new Intent(MainActivity.this, GameActivity.class))); }
        @JavascriptInterface public int getBest() { return Store.prefs(MainActivity.this).getInt(GameActivity.KEY_BEST, 0); }
        @JavascriptInterface public String getDigitRecords() { return Store.prefs(MainActivity.this).getString(Store.KEY_DIGITS, "{}"); }
        @JavascriptInterface public void shareRecord() { runOnUiThread(() -> Share.shareRecord(MainActivity.this)); }
        @JavascriptInterface public String getFavorites() { return Store.favorites(MainActivity.this).toString(); }
        @JavascriptInterface public void removeFavorite(int i) {
            org.json.JSONArray a = Store.favorites(MainActivity.this), b = new org.json.JSONArray();
            for (int k = 0; k < a.length(); k++) if (k != i) b.put(a.opt(k));
            Store.prefs(MainActivity.this).edit().putString(Store.KEY_FAVS, b.toString()).apply();
        }
        /** Combinación aleatoria a partir de los ajustes actuales (JSON de la página); devuelve la parte estética. */
        @JavascriptInterface public String randomLooks(String json) {
            Cfg c = new Cfg();
            try { Store.apply(c, new org.json.JSONObject(json)); } catch (Exception ignored) {}
            return Store.looks(Aesthetics.random(c, new java.util.Random(), Store.ban(MainActivity.this))).toString();
        }
        @JavascriptInterface public String addFavorite(String json) {
            Cfg c = new Cfg();
            try { Store.apply(c, new org.json.JSONObject(json)); } catch (Exception ignored) {}
            return Store.addFavorite(MainActivity.this, c);
        }
        @JavascriptInterface public String getAquarium() { return Store.prefs(MainActivity.this).getString("acuario", ""); }
        @JavascriptInterface public String getBan() { return Store.prefs(MainActivity.this).getString(Store.KEY_BAN, "{}"); }
        @JavascriptInterface public void setBan(String json) { Store.prefs(MainActivity.this).edit().putString(Store.KEY_BAN, json == null ? "{}" : json).apply(); }
        @JavascriptInterface public String current() {
            try { Cfg c = Store.load(MainActivity.this); Store.apply(c, new org.json.JSONObject(Store.prefs(MainActivity.this).getString(Store.KEY_CURRENT, "{}"))); return Aesthetics.label(c); } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public String likeCurrent() {
            try { Cfg c = Store.load(MainActivity.this); Store.apply(c, new org.json.JSONObject(Store.prefs(MainActivity.this).getString(Store.KEY_CURRENT, "{}"))); return Store.addFavorite(MainActivity.this, c); } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public String dislikeCurrent() {
            try {
                Cfg c = Store.load(MainActivity.this); Store.apply(c, new org.json.JSONObject(Store.prefs(MainActivity.this).getString(Store.KEY_CURRENT, "{}")));
                String l = Store.banCombo(MainActivity.this, c);
                Store.prefs(MainActivity.this).edit().putLong(Store.KEY_SKIP, System.currentTimeMillis()).apply();   // el fondo cambia a otra
                return l;
            } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public String getDiag() { return Store.prefs(MainActivity.this).getString(Store.KEY_DIAG, ""); }
        @JavascriptInterface public void saveDrawing(String json) { Store.prefs(MainActivity.this).edit().putString(Store.KEY_DRAW, json == null ? "" : json).apply(); }
    }
}
