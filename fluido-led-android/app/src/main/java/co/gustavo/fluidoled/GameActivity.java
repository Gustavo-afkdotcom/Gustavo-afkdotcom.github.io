package co.gustavo.fluidoled;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/**
 * Modo juego: el mismo motor del fondo en pantalla completa, con el táctil completo (multitáctil)
 * sin depender del lanzador. Usa los mismos ajustes que el fondo y guarda el récord.
 */
public class GameActivity extends Activity implements SurfaceHolder.Callback, Choreographer.FrameCallback, SensorEventListener {
    static final String KEY_BEST = "best";
    private final Sim sim = new Sim();
    private final LedRenderer renderer = new LedRenderer();
    private final TapDetector taps = new TapDetector();
    private HandlerThread thread;
    private Handler handler;
    private SensorManager sensors;
    private volatile SurfaceHolder holder;
    private volatile int width, height;
    private volatile boolean running, needConfig = true;
    private long lastFrame;
    private int savedBest;
    private Cfg cfg, active;
    private volatile boolean applyPending;
    private final java.util.Random rnd = new java.util.Random();
    private final float[] stroke = new float[4000]; private int np; private boolean strokeOk;
    private void applyActive() {
        sim.configure(active, width, height);
        sim.best = savedBest;
        Store.loadDigitRecords(this, sim);
        renderer.prepare(width, height, sim.cols, sim.rows, cfg != null && cfg.liso != 0 ? "liso" : active.led, active.off != 0, sim.offColor());
        taps.sens = active.tsens / 100f;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        SurfaceView sv = new SurfaceView(this);
        sv.getHolder().addCallback(this);
        sv.setOnTouchListener((v, e) -> { onTouch(e); return true; });
        setContentView(sv);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        thread = new HandlerThread("fluido-juego");
        thread.start();
        handler = new Handler(thread.getLooper());
        hideBars();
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

    @Override public void surfaceCreated(SurfaceHolder h) { holder = h; }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) { holder = h; width = w; height = hh; needConfig = true; start(); }
    @Override public void surfaceDestroyed(SurfaceHolder h) { running = false; holder = null; }

    @Override
    protected void onResume() {
        super.onResume();
        hideBars();
        Sensor g = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (g == null) g = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (g != null) sensors.registerListener(this, g, SensorManager.SENSOR_DELAY_GAME);
        Sensor la = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        if (la != null) sensors.registerListener(this, la, SensorManager.SENSOR_DELAY_GAME);
        Sensor acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) { sensors.unregisterListener(this, acc); sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_FASTEST); }
        needConfig = true;   // por si cambiaste ajustes en la app
        start();
    }

    @Override
    protected void onPause() {
        sensors.unregisterListener(this);
        running = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        running = false;
        handler.post(() -> { renderer.recycle(); thread.quitSafely(); });
        super.onDestroy();
    }

    private void start() {
        if (holder == null || running || width == 0) return;
        running = true; lastFrame = 0;
        handler.post(() -> { Choreographer ch = Choreographer.getInstance(); ch.removeFrameCallback(this); ch.postFrameCallback(this); });
    }

    @Override
    public void doFrame(long nanos) {
        SurfaceHolder h = holder;
        if (!running || h == null) { running = false; return; }
        if (needConfig) {
            needConfig = false;
            cfg = Store.load(this);
            if ("ninguna".equals(cfg.shape) || "recipiente".equals(cfg.mode)) { cfg.shape = "anillo"; cfg.mode = "fijo"; cfg.size = 19; cfg.nshapes = 1; }   // el juego necesita el anillo
            cfg.clock = 1;
            savedBest = Store.prefs(this).getInt(KEY_BEST, 0);
            if (active == null || "fija".equals(cfg.estetica)) active = "aleatoria".equals(cfg.estetica) ? Aesthetics.random(cfg, rnd, Store.ban(this)) : cfg;
            applyActive(); applyPending = false;
        }
        sim.allowFish = false; sim.gameMode = true;   // en la app Juego: se juega, sin pez
        if (applyPending) { applyPending = false; applyActive(); }
        long now = SystemClock.uptimeMillis();
        sim.frame(lastFrame == 0 ? 16.67f : now - lastFrame);
        lastFrame = now;
        if (sim.best > savedBest) { savedBest = sim.best; Store.prefs(this).edit().putInt(KEY_BEST, savedBest).apply(); }
        if (sim.digitRecordChanged) { sim.digitRecordChanged = false; Store.saveDigitRecords(this, sim); }
        if (sim.hapticGoal) { sim.hapticGoal = false; sim.hapticBounce = 0; vibrate(60, 255); }        // acierto: vibración larga
        else if (sim.hapticBounce > 0) { int a = sim.hapticBounce; sim.hapticBounce = 0; vibrate(12, Math.max(40, a)); }   // rebote: toque corto
        Canvas c = null;
        try {
            c = h.getSurface().lockHardwareCanvas();
            if (c != null) renderer.draw(c, sim.pixels, Math.min(100, active.glow + (int) (sim.flash * 35)));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { h.getSurface().unlockCanvasAndPost(c); } catch (Exception ignored) {}
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    // ---- táctil: 3 toques con 1 dedo = hilo, con 2 dedos = pez; arrastrar = jalar / revolver ----
    private long downT; private float downX, downY; private int fingers; private boolean moved;
    private void onTouch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downT = SystemClock.uptimeMillis(); downX = e.getX(); downY = e.getY(); fingers = 1; moved = false;
                sim.touchDown(e.getX(), e.getY());
                np = 0; strokeOk = !sim.dragging();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                fingers = Math.max(fingers, e.getPointerCount()); break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(e.getX() - downX, e.getY() - downY) > 40) moved = true;
                if (strokeOk && fingers == 1 && np < stroke.length - 1) { stroke[np++] = e.getX(); stroke[np++] = e.getY(); }
                sim.touchMove(e.getX(), e.getY()); break;
            case MotionEvent.ACTION_UP:
                sim.touchUp();
                if (!moved && SystemClock.uptimeMillis() - downT < 350) {
                    boolean used = sim.screenTap(fingers, SystemClock.uptimeMillis(), downX, downY);
                    if (!used && fingers >= 2 && active != null) { active = Aesthetics.random(cfg != null ? cfg : active, rnd, Store.ban(this)); applyPending = true; }   // dos dedos: otra combinación
                } else if (moved && strokeOk && fingers == 1 && active != null && HeartRecognizer.isHeart(stroke, np / 2)) {
                    String label = Store.addFavorite(this, active); sim.heartT = 1.6f;                    // corazón: guardar esta estética
                    android.widget.Toast.makeText(this, "♥ Guardada: " + label, android.widget.Toast.LENGTH_SHORT).show();
                }
                break;
            case MotionEvent.ACTION_CANCEL: sim.touchUp(); break;
        }
    }

    private android.os.Vibrator vib;
    private long lastVib;
    private void vibrate(int ms, int amp) {
        long now = SystemClock.uptimeMillis();
        if (now - lastVib < 45) return;      // no saturar con rebotes seguidos
        lastVib = now;
        try {
            if (vib == null) vib = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) vib.vibrate(android.os.VibrationEffect.createOneShot(ms, Math.max(1, Math.min(255, amp))));
        } catch (Exception ignored) {}
    }
    private long lastShake;
    @Override
    public void onSensorChanged(SensorEvent e) {
        int type = e.sensor.getType();
        if (type == Sensor.TYPE_ACCELEROMETER) {
            if (taps.feed(e.values[0], e.values[1], e.values[2], SystemClock.uptimeMillis())) sim.tap(SystemClock.uptimeMillis());
            if (sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) != null) return;
        }
        float x = e.values[0], y = e.values[1];
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        switch (rot) {
            case Surface.ROTATION_90: { float t = x; x = -y; y = t; break; }
            case Surface.ROTATION_180: { x = -x; y = -y; break; }
            case Surface.ROTATION_270: { float t = x; x = y; y = -t; break; }
        }
        if (type == Sensor.TYPE_LINEAR_ACCELERATION) {
            long now = SystemClock.uptimeMillis();
            if (Math.hypot(x, y) > 6 && now - lastShake > 120) { lastShake = now; sim.shake(x, y); }
        } else {
            sim.setGravity(x, y);
        }
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
}
