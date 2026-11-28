package co.gustavo.fluidoled;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.display.DisplayManager;
import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.Choreographer;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;

/** Fondo de pantalla animado nativo: simulación en Java y dibujo directo en la superficie del fondo. */
public class FluidoWallpaper extends WallpaperService {
    @Override
    public Engine onCreateEngine() { return new FluidoEngine(); }

    final class FluidoEngine extends Engine implements SensorEventListener, Choreographer.FrameCallback,
            SharedPreferences.OnSharedPreferenceChangeListener {
        private final Sim sim = new Sim();
        private final LedRenderer renderer = new LedRenderer();
        private final TapDetector taps = new TapDetector();
        private HandlerThread thread;
        private Handler handler;
        private SensorManager sensors;
        private SurfaceHolder holder;
        private int width, height;
        private volatile boolean visible, running, needConfig = true;
        private long lastFrame, lastDiag, lastLockCheck;
        private int savedBest;
        private int nTouch, nCommand, nBackTap, nFigureTap;
        private String lastCommand = "";

        /** Guarda lo que el fondo está recibiendo para que la app lo muestre (diagnóstico). */
        private void writeDiag() {
            try {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("t", System.currentTimeMillis()); o.put("touch", nTouch); o.put("cmd", nCommand); o.put("lastCmd", lastCommand);
                o.put("back", nBackTap); o.put("fig", nFigureTap); o.put("peak", Math.round(taps.peak * 10) / 10f);
                o.put("th", Math.round(taps.threshold() * 10) / 10f); o.put("rate", Math.round(taps.rate));
                o.put("shape", cfg != null ? cfg.shape : "?"); o.put("mode", cfg != null ? cfg.mode : "?"); o.put("ver", 14);
                Store.prefs(FluidoWallpaper.this).edit().putString(Store.KEY_DIAG, o.toString()).apply();
            } catch (Exception ignored) {}
        }
        private Cfg cfg;

        @Override
        public void onCreate(SurfaceHolder h) {
            super.onCreate(h);
            setTouchEventsEnabled(true);
            setOffsetNotificationsEnabled(false);
            sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            thread = new HandlerThread("fluido-led");
            thread.start();
            handler = new Handler(thread.getLooper());
            Store.prefs(FluidoWallpaper.this).registerOnSharedPreferenceChangeListener(this);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder h, int format, int w, int hgt) {
            super.onSurfaceChanged(h, format, w, hgt);
            holder = h; width = w; height = hgt; needConfig = true;
            startLoop();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences p, String key) { if (!Store.KEY_DIAG.equals(key) && !GameActivity.KEY_BEST.equals(key)) needConfig = true; }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            if (v) {
                Sensor g = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
                if (g == null) g = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                if (g != null) sensors.registerListener(this, g, SensorManager.SENSOR_DELAY_GAME);
                Sensor la = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
                if (la != null) sensors.registerListener(this, la, SensorManager.SENSOR_DELAY_GAME);
                Sensor acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);   // crudo y rápido: para los toques atrás
                if (acc != null && acc != g) sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_FASTEST);
                else if (acc != null) { sensors.unregisterListener(this, acc); sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_FASTEST); }
                startLoop();
            } else {
                sensors.unregisterListener(this);
                running = false;   // el bucle se detiene solo en el próximo cuadro: no gasta batería oculto
            }
        }

        private void startLoop() {
            if (!visible || holder == null || running) return;
            running = true;
            lastFrame = 0;
            handler.post(() -> { Choreographer ch = Choreographer.getInstance(); ch.removeFrameCallback(this); ch.postFrameCallback(this); });
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running || holder == null) { running = false; return; }
            if (needConfig) {
                needConfig = false;
                cfg = Store.load(FluidoWallpaper.this);
                sim.configure(cfg, width, height);
                sim.best = savedBest = Store.prefs(FluidoWallpaper.this).getInt(GameActivity.KEY_BEST, 0);
                renderer.prepare(width, height, sim.cols, sim.rows, cfg.led, cfg.off != 0, sim.offColor());
                taps.sens = cfg.tsens / 100f;
            }
            long now = SystemClock.uptimeMillis();
            float ms = lastFrame == 0 ? 16.67f : now - lastFrame;
            lastFrame = now;
            sim.frame(ms);
            if (sim.best > savedBest) { savedBest = sim.best; Store.prefs(FluidoWallpaper.this).edit().putInt(GameActivity.KEY_BEST, savedBest).apply(); }
            if (now - lastDiag > 1000) { lastDiag = now; writeDiag(); }
            if (now - lastLockCheck > 300) {      // en la pantalla de bloqueo la hora va abajo (arriba la tapan las notificaciones)
                lastLockCheck = now;
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                sim.setClockBottom(km != null && km.isKeyguardLocked());
            }
            Canvas c = null;
            try {
                c = holder.getSurface().lockHardwareCanvas();
                if (c != null) renderer.draw(c, sim.pixels, Math.min(100, cfg.glow + (int) (sim.flash * 35)));
            } catch (Exception ignored) {
            } finally {
                if (c != null) try { holder.getSurface().unlockCanvasAndPost(c); } catch (Exception ignored) {}
            }
            Choreographer.getInstance().postFrameCallback(this);
        }

        private int rotation() {
            DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
            return d != null ? d.getRotation() : Surface.ROTATION_0;
        }

        private long lastShake;
        @Override
        public void onSensorChanged(SensorEvent e) {
            int type = e.sensor.getType();
            if (type == Sensor.TYPE_ACCELEROMETER) {
                if (taps.feed(e.values[0], e.values[1], e.values[2], SystemClock.uptimeMillis())) { nBackTap++; sim.tap(SystemClock.uptimeMillis()); }
                if (sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) != null) return;   // la gravedad viene de su propio sensor
            }
            float x = e.values[0], y = e.values[1];
            switch (rotation()) {   // pasar del sistema del teléfono al de la pantalla
                case Surface.ROTATION_90: { float t = x; x = -y; y = t; break; }
                case Surface.ROTATION_180: { x = -x; y = -y; break; }
                case Surface.ROTATION_270: { float t = x; x = y; y = -t; break; }
            }
            if (e.sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
                long now = SystemClock.uptimeMillis();
                if (Math.hypot(x, y) > 6 && now - lastShake > 120) { lastShake = now; sim.shake(x, y); }
            } else {
                sim.setGravity(x, y);
            }
        }

        @Override public void onAccuracyChanged(Sensor s, int a) {}

        private long downT; private float downX, downY; private boolean downOnFigure;
        private long lastRawTouch = -10_000;

        /** Respaldo: algunos lanzadores no reenvían el movimiento del dedo, solo avisan que hubo un toque. */
        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            nCommand++; lastCommand = action;
            if (WallpaperManager.COMMAND_TAP.equals(action) && SystemClock.uptimeMillis() - lastRawTouch > 600) {
                sim.touchDown(x, y);
                handler.postDelayed(sim::touchUp, 220);           // un toque corto: salpica el fluido en ese punto
                nFigureTap++; sim.screenTap(1, SystemClock.uptimeMillis(), x, y);
            }
            return null;
        }

        private int fingers; private boolean moved;
        @Override
        public void onTouchEvent(MotionEvent e) {
            lastRawTouch = SystemClock.uptimeMillis();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    nTouch++;
                    downT = SystemClock.uptimeMillis(); downX = e.getX(); downY = e.getY(); fingers = 1; moved = false;
                    sim.touchDown(e.getX(), e.getY()); break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    fingers = Math.max(fingers, e.getPointerCount()); break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) > 40) moved = true;
                    sim.touchMove(e.getX(), e.getY()); break;
                case MotionEvent.ACTION_UP:
                    sim.touchUp();
                    // toque corto sin arrastrar: cuenta para los gestos (1 dedo: hilo, 2 dedos: pez)
                    if (!moved && SystemClock.uptimeMillis() - downT < 350) { nFigureTap++; sim.screenTap(fingers, SystemClock.uptimeMillis(), downX, downY); }
                    break;
                case MotionEvent.ACTION_CANCEL: sim.touchUp(); break;
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder h) {
            running = false; holder = null;
            super.onSurfaceDestroyed(h);
        }

        @Override
        public void onDestroy() {
            running = false;
            sensors.unregisterListener(this);
            Store.prefs(FluidoWallpaper.this).unregisterOnSharedPreferenceChangeListener(this);
            handler.post(() -> { renderer.recycle(); thread.quitSafely(); });
            super.onDestroy();
        }
    }
}
