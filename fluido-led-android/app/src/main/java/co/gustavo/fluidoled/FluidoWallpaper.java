package co.gustavo.fluidoled;

import android.app.Presentation;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.ViewGroup;
import android.webkit.WebView;

public class FluidoWallpaper extends WallpaperService {
    @Override
    public Engine onCreateEngine() { return new FluidoEngine(); }

    final class FluidoEngine extends Engine {
        private VirtualDisplay display;
        private Presentation presentation;
        private WebView web;
        private int width, height;
        private final Handler ui = new Handler(Looper.getMainLooper());

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(true);
            setOffsetNotificationsEnabled(false);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            int dpi = getResources().getDisplayMetrics().densityDpi;
            if (display == null) {
                width = w; height = h;
                try { start(holder, dpi); } catch (Exception ex) { stop(); showError(holder, ex); }
            } else if (w != width || h != height) {
                width = w; height = h;
                display.resize(w, h, dpi);
            }
        }

        private void start(SurfaceHolder holder, int dpi) {
            DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            // pantalla virtual privada de la app: no necesita permisos y su salida es la superficie del fondo
            display = dm.createVirtualDisplay("fluido-led", width, height, dpi, holder.getSurface(), 0);
            presentation = new Presentation(FluidoWallpaper.this, display.getDisplay());
            Context pc = presentation.getContext();
            web = Page.create(pc);
            presentation.setContentView(web, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            presentation.show();
            web.loadUrl(Page.URL + "?wp=1");
        }

        /** Si el teléfono no permite el método, se avisa en el fondo en vez de cerrarse. */
        private void showError(SurfaceHolder holder, Exception ex) {
            android.graphics.Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c == null) return;
                c.drawColor(android.graphics.Color.BLACK);
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFFFF7A1A); p.setTextSize(42f); p.setTextAlign(android.graphics.Paint.Align.CENTER);
                c.drawText("Fluido LED no pudo iniciar el fondo", width / 2f, height / 2f, p);
                p.setColor(0xFF9AA5B1); p.setTextSize(30f);
                String m = String.valueOf(ex.getMessage());
                c.drawText(m.length() > 60 ? m.substring(0, 60) : m, width / 2f, height / 2f + 56, p);
            } catch (Exception ignored) {
            } finally { if (c != null) try { holder.unlockCanvasAndPost(c); } catch (Exception ignored) {} }
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            if (web == null) return;
            if (visible) web.onResume(); else web.onPause();
        }

        @Override
        public void onTouchEvent(MotionEvent e) {
            if (web != null) {
                MotionEvent c = MotionEvent.obtain(e);
                web.dispatchTouchEvent(c);
                c.recycle();
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            stop();
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() { stop(); super.onDestroy(); }

        private void stop() {
            if (presentation != null) { try { presentation.dismiss(); } catch (Exception ignored) {} presentation = null; }
            if (web != null) { web.destroy(); web = null; }
            if (display != null) { display.release(); display = null; }
        }
    }
}
