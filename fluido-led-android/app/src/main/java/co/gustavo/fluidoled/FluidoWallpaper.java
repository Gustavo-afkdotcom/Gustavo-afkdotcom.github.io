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
        private long lastFrame, lastDiag, lastLockCheck, lastBattery, idleSince;
        private int frameN;
        private int savedBest;
        private int nTouch, nCommand, nBackTap, nFigureTap, maxPtr, nCancel, cmdExtra, nIgnoredBack;
        private volatile boolean touchDownNow; private volatile long lastCmdT;
        private final StringBuilder gestLog = new StringBuilder(); private String lastTouchInfo = "";
        private String lastCommand = "";

        /** Guarda lo que el fondo está recibiendo para que la app lo muestre (diagnóstico). */
        private void writeDiag() {
            try {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("t", System.currentTimeMillis()); o.put("touch", nTouch); o.put("cmd", nCommand); o.put("lastCmd", lastCommand);
                o.put("back", nBackTap); o.put("fig", nFigureTap); o.put("peak", Math.round(taps.peak * 10) / 10f);
                o.put("th", Math.round(taps.threshold() * 10) / 10f); o.put("rate", Math.round(taps.rate));
                o.put("shape", cfg != null ? cfg.shape : "?"); o.put("mode", cfg != null ? cfg.mode : "?"); o.put("ver", 42); o.put("vib", nVib + (vibErr.isEmpty() ? "" : " (" + vibErr + ")")); o.put("backIgn", nIgnoredBack); o.put("ball", new String[]{"no hay", "volando", "afuera", "en la cámara", "en la boca del pez"}[Math.max(0, Math.min(4, sim.ballSt))]); o.put("fish", sim.aq.fish.size() + " peces, " + sim.aq.eggs.size() + " huevos" + (sim.aq.hidden ? " (escondidos)" : "")); o.put("err", sim.lifeError); o.put("cam", Math.round(sim.camSX) + "," + Math.round(sim.camSY) + " r" + Math.round(sim.camSR)); o.put("grav", nGrav); o.put("maxPtr", maxPtr); o.put("cancel", nCancel); o.put("seq", gestLog.toString()); o.put("lastTouch", lastTouchInfo);
                Store.prefs(FluidoWallpaper.this).edit().putString(Store.KEY_DIAG, o.toString()).apply();
            } catch (Exception ignored) {}
        }
        private Cfg cfg, active;                   // cfg: ajustes de la app; active: la estética que se ve ahora
        private volatile boolean applyPending;
        private long hiddenAt;
        private final java.util.Random rnd = new java.util.Random();
        private final float[] stroke = new float[4000]; private int np;   // trazo del dedo (para el corazón)

        /** Estética según el modo elegido: fija, aleatoria o rotando entre las favoritas. */
        private Cfg pickVariation() {
            if ("aleatoria".equals(cfg.estetica)) return Aesthetics.random(cfg, rnd, Store.ban(FluidoWallpaper.this));
            if ("favoritas".equals(cfg.estetica)) { Cfg f = Store.nextFavorite(FluidoWallpaper.this, cfg); if (f != null) return f; }
            return cfg;
        }
        private void applyActive() {
            sim.configure(active, width, height);
            updateCamera();
            if (!petLoaded) {
                petLoaded = true; sim.restorePet(Store.prefs(FluidoWallpaper.this).getString("pet", ""));   // tus peces siguen ahí
                SharedPreferences pr = Store.prefs(FluidoWallpaper.this);
                if (!pr.getBoolean("rescue1", false)) {
                    pr.edit().putBoolean("rescue1", true).apply();
                    if (sim.aq.rescueCompanion()) { savePet(); toast("Llegó un compañero nuevo para tu pez"); }
                }
            }
            Store.prefs(FluidoWallpaper.this).edit().putString(Store.KEY_CURRENT, Store.looks(active).toString()).apply();   // para "me gusta" desde la app
            sim.best = savedBest = Store.prefs(FluidoWallpaper.this).getInt(GameActivity.KEY_BEST, 0);
            renderer.prepare(width, height, sim.cols, sim.rows, cfg != null && cfg.liso != 0 ? "liso" : active.led, active.off != 0, sim.offColor());
            taps.sens = active.tsens / 100f;
        }
        private android.os.Vibrator vib; private long lastVib; private int nVib; private String vibErr = "";
        private void vibrate(int ms, int amp) {
            long now = SystemClock.uptimeMillis();
            if (now - lastVib < 45) return;
            lastVib = now;
            try {
                if (vib == null) vib = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (vib == null || !vib.hasVibrator()) { vibErr = "sin vibrador"; return; }
                android.os.VibrationEffect ef = android.os.VibrationEffect.createOneShot(ms, Math.max(1, Math.min(255, amp)));
                if (android.os.Build.VERSION.SDK_INT >= 33)       // vibración de toque: la que el sistema permite a lo que está en pantalla
                    vib.vibrate(ef, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_TOUCH));
                else vib.vibrate(ef, new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build());
                nVib++;
            } catch (Exception e) { vibErr = e.getClass().getSimpleName(); }
        }
        private boolean petLoaded; private long lastPetSave;
        private void savePet() {
            try { String st, info; synchronized (sim) { st = sim.petState(); info = sim.aq.info(); }
                Store.prefs(FluidoWallpaper.this).edit().putString("pet", st).putString("acuario", info).apply();
            } catch (Throwable e) { sim.lifeError = Sim.describe(e); }
        }
        private void toast(String t) {
            new Handler(android.os.Looper.getMainLooper()).post(() -> android.widget.Toast.makeText(getApplicationContext(), t, android.widget.Toast.LENGTH_SHORT).show());
        }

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
        public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if (Store.KEY_CFG.equals(key) || Store.KEY_DRAW.equals(key)) needConfig = true;
            if (Store.KEY_SKIP.equals(key) && active != null && cfg != null) { active = Aesthetics.random(cfg, rnd, Store.ban(FluidoWallpaper.this)); applyPending = true; }   // "no me gusta" desde la app
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            if (v) {
                // al encender la pantalla: nueva combinación o la siguiente favorita (si ese es el modo)
                if (cfg != null && !"fija".equals(cfg.estetica) && SystemClock.uptimeMillis() - hiddenAt > 1500 && hiddenAt > 0) { active = pickVariation(); applyPending = true; }
                checkLock();
                registerSensors();
                startLoop();
            } else {
                try {   // la pantalla se apagó: lo próximo que se ve es la pantalla de bloqueo (sin hora)
                    android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                    if (pm != null && !pm.isInteractive()) sim.setClockBottom(true);
                } catch (Exception ignored) {}
                sensors.unregisterListener(this);
                if (petLoaded) savePet();
                hiddenAt = SystemClock.uptimeMillis();
                running = false;   // el bucle se detiene solo en el próximo cuadro: no gasta batería oculto
            }
        }

        private void checkLock() {
            try { KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE); sim.setClockBottom(km != null && km.isKeyguardLocked()); lastLockCheck = SystemClock.uptimeMillis(); } catch (Exception ignored) {}
        }
        private long lastGravEvt, lastReReg; private int nGrav;
        private void registerSensors() {
            sensors.unregisterListener(this);
            lastGravEvt = lastReReg = SystemClock.uptimeMillis();
            Sensor g = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (g == null) g = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (g != null) sensors.registerListener(this, g, SensorManager.SENSOR_DELAY_GAME);
            Sensor la = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
            if (la != null) sensors.registerListener(this, la, SensorManager.SENSOR_DELAY_GAME);
            Sensor acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);   // crudo y rápido: para los toques atrás
            if (acc != null && acc != g) sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_FASTEST);
            else if (acc != null) { sensors.unregisterListener(this, acc); sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_FASTEST); }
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
                active = pickVariation();
                applyActive(); applyPending = false;
            }
            if (applyPending) { applyPending = false; applyActive(); }
            long now = SystemClock.uptimeMillis();
            if (now - lastBattery > 20000 || lastBattery == 0) {   // nivel de batería y si está cargando
                lastBattery = now;
                android.content.Intent bi = registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
                if (bi != null) {
                    int lvl = bi.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), sc = bi.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                    int st = bi.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                    if (lvl >= 0 && sc > 0) sim.battery = lvl / (float) sc;
                    sim.charging = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING || st == android.os.BatteryManager.BATTERY_STATUS_FULL;
                }
            }
            // si el sistema dejó de mandar la inclinación (pasa en algunos lanzadores al volver al inicio), se vuelve a pedir
            if (visible && now - lastGravEvt > 1500 && now - lastReReg > 3000) registerSensors();
            // ahorro de batería: con todo quieto, solo 15 cuadros por segundo
            frameN++;
            if (sim.activity() > .25f) idleSince = 0; else if (idleSince == 0) idleSince = now;
            if (idleSince != 0 && now - idleSince > 2000 && frameN % 4 != 0) { Choreographer.getInstance().postFrameCallback(this); return; }
            float ms = lastFrame == 0 ? 16.67f : now - lastFrame;
            lastFrame = now;
            sim.frame(ms);
            if (sim.hapticGoal) { sim.hapticGoal = false; sim.hapticBounce = 0; vibrate(60, 255); }       // entró por la cámara
            else if (sim.hapticBounce > 0) { int a = sim.hapticBounce; sim.hapticBounce = 0; vibrate(12, Math.max(40, a)); }   // rebote
            if (sim.best > savedBest) { savedBest = sim.best; Store.prefs(FluidoWallpaper.this).edit().putInt(GameActivity.KEY_BEST, savedBest).apply(); }
            if (now - lastDiag > 1000) { lastDiag = now; writeDiag(); }
            if (petLoaded && now - lastPetSave > 10000) { lastPetSave = now; savePet(); }
            if (now - lastLockCheck > 300) {      // en la pantalla de bloqueo la hora va abajo (arriba la tapan las notificaciones)
                lastLockCheck = now;
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                sim.setClockBottom(km != null && km.isKeyguardLocked());   // bloqueo: sin hora; al desbloquear sube desde abajo
            }
            Canvas c = null;
            try {
                c = holder.getSurface().lockHardwareCanvas();
                if (c != null) renderer.draw(c, sim.pixels, Math.min(100, active.glow + (int) (sim.flash * 35)));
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
                if (taps.feed(e.values[0], e.values[1], e.values[2], SystemClock.uptimeMillis())) {
                    long nowT = SystemClock.uptimeMillis();
                    // un toque en la pantalla también sacude el cel: eso no cuenta como toque atrás
                    if (touchDownNow || nowT - lastRawTouch < 700 || nowT - lastCmdT < 700) nIgnoredBack++;
                    else { nBackTap++; sim.tap(nowT); }
                }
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
                sim.setGravity(x, y); lastGravEvt = SystemClock.uptimeMillis(); nGrav++;
            }
        }

        @Override public void onAccuracyChanged(Sensor s, int a) {}

        private long downT; private float downX, downY; private boolean downOnFigure;
        private long lastRawTouch = -10_000;

        /** Respaldo: algunos lanzadores no reenvían el movimiento del dedo, solo avisan que hubo un toque. */
        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            nCommand++; lastCommand = action; lastCmdT = SystemClock.uptimeMillis();
            if (WallpaperManager.COMMAND_SECONDARY_TAP.equals(action) && SystemClock.uptimeMillis() - lastRawTouch > 600) { cmdExtra++; return null; }
            if (WallpaperManager.COMMAND_TAP.equals(action) && SystemClock.uptimeMillis() - lastRawTouch > 600) {
                int f = 1 + cmdExtra; cmdExtra = 0;
                if (f > 1) { nFigureTap++; addTap(f, x, y); return null; }
                sim.touchDown(x, y);
                handler.postDelayed(sim::touchUp, 220);           // un toque corto: salpica el fluido en ese punto
                nFigureTap++; addTap(1, x, y);
            }
            return null;
        }

        // ---------- gestos del inicio ----------
        // 1 dedo x3: aparece una bola donde tocaste · 2 dedos x3: la bola entra por la cámara y sale un pez (con el pez: vuelve el anillo)
        // 3 dedos x3: al azar <-> tu predeterminada · 3 dedos x2: siguiente de la carpeta (favorita o aleatoria) · 3 dedos x1: no me gusta
        private int seqFingers, seqCount; private float seqX, seqY; private long seqLast;
        private final Runnable seqResolve = this::resolveTaps;
        private void addTap(int f, float x, float y) {
            long now = SystemClock.uptimeMillis();
            handler.removeCallbacks(seqResolve);
            if (seqCount > 0 && now - seqLast > 700) resolveTaps();
            // la serie cuenta con el máximo de dedos: si un dedo se levantó antes en algún toque, no se corta la serie
            if (seqCount == 0) { seqFingers = f; seqX = x; seqY = y; } else seqFingers = Math.max(seqFingers, f);
            if (f == 1) { seqX = x; seqY = y; }
            seqCount++; seqLast = now;
            handler.postDelayed(seqResolve, 650);
        }
        private void resolveTaps() {
            int f = seqFingers, n = seqCount; seqCount = 0;
            if (n == 0) return;
            idleSince = 0;
            // 3 dedos los cancela HyperOS (capturas de pantalla), así que cada gesto tiene su versión con 2 dedos
            boolean ball = f == 1 && n == 3, cam = f == 2 && n == 3, azar = (f == 2 && n >= 4) || (f >= 3 && n >= 3), next = n == 2 && f >= 2, dislike = (f >= 3 && n == 1) || (f == 1 && n >= 5);
            String what = ball ? "bola" : cam ? "los peces se esconden / salen" : azar ? "azar / predeterminada" : next ? "siguiente" : dislike ? "no me gusta" : "nada";
            String line = f + (f == 1 ? " dedo" : " dedos") + " × " + n + " → " + what;
            gestLog.insert(0, line + "\n"); if (gestLog.length() > 400) gestLog.setLength(400);
            if (!ball && !azar && !next && !dislike && (n >= 2 || f >= 2)) toast(line);   // si no hizo nada, muestra qué contó
            if (ball) sim.spawnBall(seqX, seqY);
            else if (cam) sim.cameraGesture();
            else if (azar) {
                boolean az = Store.toggleAzar(FluidoWallpaper.this);
                toast(az ? "Al azar" : "Tu predeterminada");
            } else if (next) nextInFolder();
            else if (dislike && active != null) {
                String label = Store.banCombo(FluidoWallpaper.this, active);
                active = Aesthetics.random(cfg != null ? cfg : active, rnd, Store.ban(FluidoWallpaper.this)); applyPending = true;
                toast("✕ No volverá a salir: " + label);
            }
        }
        /** Siguiente opción de la carpeta en la que estás: otra aleatoria, o la siguiente favorita. */
        private void nextInFolder() {
            if (cfg == null) return;
            if ("aleatoria".equals(cfg.estetica)) { active = Aesthetics.random(cfg, rnd, Store.ban(FluidoWallpaper.this)); applyPending = true; toast(Aesthetics.label(active)); return; }
            Cfg f = Store.nextFavorite(FluidoWallpaper.this, cfg);
            if (f == null) { toast("Aún no tienes favoritas: mantén dos dedos quietos para guardar una"); return; }
            active = f; applyPending = true;
            try { org.json.JSONArray a = Store.favorites(FluidoWallpaper.this); int i = Store.prefs(FluidoWallpaper.this).getInt(Store.KEY_FAV_IDX, 0); toast("♥ " + a.getJSONObject(i).optString("label")); } catch (Exception ignored) {}
        }
        /** Dónde está la cámara (el hoyo de la pantalla), en píxeles del fondo. */
        private void updateCamera() {
            float cx = width / 2f, cy = height * .028f, cr = Math.min(width, height) * .03f;
            try {
                DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
                Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
                if (android.os.Build.VERSION.SDK_INT >= 29 && d != null && d.getCutout() != null) {
                    android.graphics.Rect best = null;
                    for (android.graphics.Rect r : d.getCutout().getBoundingRects()) if (best == null || r.top < best.top) best = r;
                    if (best != null) {
                        android.util.DisplayMetrics m = new android.util.DisplayMetrics(); d.getRealMetrics(m);
                        float kx = width / (float) Math.max(1, m.widthPixels), ky = height / (float) Math.max(1, m.heightPixels);
                        cx = best.exactCenterX() * kx; cy = best.exactCenterY() * ky; cr = Math.max(best.width() * kx, best.height() * ky) / 2f;
                    }
                }
            } catch (Exception ignored) {}
            sim.setCamera(cx, cy, cr);
        }
        private int fingers; private boolean moved, strokeOk, liked; private float likeX, likeY;
        private final Runnable likeHold = () -> {                 // mantener dos dedos quietos: me gusta (se guarda como favorita)
            if (active == null) return;
            liked = true; moved = true;
            String label = Store.addFavorite(FluidoWallpaper.this, active); sim.heartT = 1.6f;
            toast("♥ Me gusta: " + label);
        };
        @Override
        public void onTouchEvent(MotionEvent e) {
            lastRawTouch = SystemClock.uptimeMillis(); idleSince = 0;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    touchDownNow = true;
                    nTouch++;
                    downT = SystemClock.uptimeMillis(); downX = e.getX(); downY = e.getY(); fingers = 1; moved = false;
                    sim.touchDown(e.getX(), e.getY());
                    np = 0; strokeOk = !sim.dragging();
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    fingers = Math.max(fingers, e.getPointerCount()); maxPtr = Math.max(maxPtr, fingers);
                    handler.removeCallbacks(likeHold);
                    if (e.getPointerCount() == 2) { likeX = e.getX(1); likeY = e.getY(1); handler.postDelayed(likeHold, 650); }   // dos dedos quietos: me gusta
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) > 40) { moved = true; handler.removeCallbacks(likeHold); }
                    if (e.getPointerCount() >= 2 && Math.hypot(e.getX(1) - likeX, e.getY(1) - likeY) > 40) handler.removeCallbacks(likeHold);
                    if (strokeOk && fingers == 1 && np < stroke.length - 1) { stroke[np++] = e.getX(); stroke[np++] = e.getY(); }
                    sim.touchMove(e.getX(), e.getY()); break;
                case MotionEvent.ACTION_POINTER_UP:
                    handler.removeCallbacks(likeHold); break;
                case MotionEvent.ACTION_UP:
                    touchDownNow = false;
                    handler.removeCallbacks(likeHold);
                    sim.touchUp();
                    if (liked) { liked = false; break; }
                    // toque corto sin arrastrar: se cuenta según cuántos dedos y se decide al terminar la serie
                    lastTouchInfo = fingers + " dedo(s), " + (SystemClock.uptimeMillis() - downT) + " ms" + (moved ? ", se movió" : "");
                    if (!moved && SystemClock.uptimeMillis() - downT < 350) {
                        nFigureTap++;
                        addTap(fingers, downX, downY);
                    } else if (moved && strokeOk && fingers == 1 && active != null && HeartRecognizer.isHeart(stroke, np / 2)) {
                        String label = Store.addFavorite(FluidoWallpaper.this, active); sim.heartT = 1.6f;   // corazón: guardar esta estética
                        toast("♥ Guardada: " + label);
                    }
                    break;
                case MotionEvent.ACTION_CANCEL: touchDownNow = false; nCancel++; lastTouchInfo = fingers + " dedo(s): el sistema canceló el toque"; handler.removeCallbacks(likeHold); sim.touchUp(); break;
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
