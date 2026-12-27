package app.nova.island;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.*;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

class ControlCenter implements SensorEventListener {
    private final Context c;
    private final WindowManager wm;
    private final View handle;
    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout shade;
    private LinearLayout box;
    private boolean torch;
    private float downY;
    private long lastShake, lastToggle;

    private final CameraManager.TorchCallback torchState = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) {
            if (id.equals("0")) torch = on;
        }
    };

    private WindowManager.LayoutParams hp;
    private final Assist assist;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (s, k) -> {
        place();
        relayout();
    };

    private void relayout() { wm.updateViewLayout(handle, hp); }

    private SharedPreferences prefs() { return c.getSharedPreferences("zone", 0); }

    // Место и размер зоны берутся из настроек приложения
    private void place() {
        SharedPreferences z = prefs();
        hp.gravity = Gravity.TOP | (z.getBoolean("left", false) ? Gravity.START : Gravity.END);
        hp.x = dp(z.getInt("x", 0));
        hp.y = dp(z.getInt("y", 150));
        hp.width = dp(z.getInt("w", 10));
        hp.height = dp(z.getInt("h", 100));
        handle.setBackground(round(z.getBoolean("hide", false) ? 0 : 0x88FFFFFF, 3));
    }

    ControlCenter(Context context, WindowManager manager) {
        c = context;
        wm = manager;
        handle = new View(c);
        handle.setOnTouchListener((v, e) -> {
            float dy = e.getRawY() - downY;
            if (e.getAction() == MotionEvent.ACTION_DOWN) downY = e.getRawY();
            else if (e.getAction() == MotionEvent.ACTION_MOVE && dy > dp(5)) {
                build();
                progress(Math.min(1, dy / dp(200)));
            } else if (e.getAction() != MotionEvent.ACTION_MOVE && shade != null) {
                settle(dy > dp(60));
            }
            return true;
        });
        assist = new Assist(context, manager);
        hp = params(dp(10), dp(100));
        place();
        wm.addView(handle, hp);
        prefs().registerOnSharedPreferenceChangeListener(changed);
        c.getSystemService(CameraManager.class).registerTorchCallback(torchState, h);
        SensorManager s = c.getSystemService(SensorManager.class);
        s.registerListener(this, s.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_GAME);
    }

    // Два резких встряхивания подряд включают или выключают фонарик
    @Override public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1], z = e.values[2];
        backTap(x, y, z);
        if (x * x + y * y + z * z < 700) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastShake > 250 && now - lastShake < 900 && now - lastToggle > 1500) {
            flashlight();
            lastToggle = now;
        }
        if (now - lastShake > 250) lastShake = now;
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    private void flashlight() {
        try {
            c.getSystemService(CameraManager.class).setTorchMode("0", !torch);
        } catch (Exception ignored) { }
    }

    private int dp(int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private WindowManager.LayoutParams params(int w, int ht) {
        return new WindowManager.LayoutParams(w, ht,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    private static void root(String cmd) {
        new Thread(() -> {
            try {
                new ProcessBuilder("su", "-c", cmd).start().waitFor();
            } catch (Exception ignored) { }
        }).start();
    }

    private LinearLayout line(LinearLayout parent, int height) {
        LinearLayout l = new LinearLayout(c);
        parent.addView(l, new LinearLayout.LayoutParams(-1, height));
        return l;
    }

    private void add(LinearLayout parent, View v, int w, int ht, float weight) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, ht, weight);
        l.setMargins(dp(6), dp(6), dp(6), dp(6));
        parent.addView(v, l);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(0xCC2C2C2E, 26));
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        add(parent, l, 0, -1, 1);
        return l;
    }

    private TextView circle(String icon, int color) {
        TextView t = new TextView(c);
        t.setText(icon);
        t.setTextSize(18);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(color, 40));
        return t;
    }

    // Переключатель: при нажатии меняет цвет, панель остаётся открытой
    private void toggle(LinearLayout row, String icon, int color, boolean start,
                        java.util.function.Consumer<Boolean> action) {
        boolean[] on = {start};
        TextView t = circle(icon, start ? color : 0x55FFFFFF);
        t.setOnClickListener(v -> {
            on[0] = !on[0];
            t.setBackground(round(on[0] ? color : 0x55FFFFFF, 40));
            action.accept(on[0]);
        });
        add(row, t, 0, -1, 1);
    }

    private long lastBright, lastTap, lastPair;
    private float px, py, pz;

    // cmd display принимает яркость от 0 до 1
    private void brightness(float v) {
        long now = SystemClock.uptimeMillis();
        if (now - lastBright < 150) return;
        lastBright = now;
        root("settings put system screen_brightness_mode 0; cmd display set-brightness "
                + Math.max(0.02f, v));
    }

    // Стук по крышке: резкий толчок по оси Z, дважды подряд
    private void backTap(float x, float y, float z) {
        float dz = Math.abs(z - pz), side = Math.abs(x - px) + Math.abs(y - py);
        px = x;
        py = y;
        pz = z;
        SharedPreferences set = prefs();
        if (!set.getBoolean("tap", false) || !c.getSystemService(PowerManager.class).isInteractive()) return;
        if (dz < set.getInt("tapk", 25) / 10f || side > dz * 1.2f) return;
        long now = SystemClock.uptimeMillis(), gap = now - lastTap;
        if (gap < 100) return;
        lastTap = now;
        if (gap > 450 || now - lastPair < 1500) return;
        lastPair = now;
        if (set.getBoolean("tapShot", false)) root("input keyevent 120");
        else flashlight();
    }

    private boolean isOn(String key) {
        return Settings.Global.getInt(c.getContentResolver(), key, 0) != 0;
    }

    private MediaController media() {
        for (MediaController m : c.getSystemService(MediaSessionManager.class)
                .getActiveSessions(new ComponentName(c, Island.class))) return m;
        return null;
    }

    private void player(LinearLayout row, String icon, java.util.function.Consumer<MediaController> action) {
        TextView t = circle(icon, 0);
        t.setOnClickListener(v -> {
            MediaController m = media();
            if (m != null) action.accept(m);
        });
        add(row, t, 0, -1, 1);
    }

    // Вертикальный ползунок, как в iPhone
    private class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final String icon;
        private final java.util.function.Consumer<Float> live, done;
        private float value;

        Bar(String icon, float value, java.util.function.Consumer<Float> live,
            java.util.function.Consumer<Float> done) {
            super(c);
            this.icon = icon;
            this.value = value;
            this.live = live;
            this.done = done;
        }

        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), ht = getHeight();
            clip.rewind();
            clip.addRoundRect(0, 0, w, ht, dp(26), dp(26), Path.Direction.CW);
            g.clipPath(clip);
            g.drawColor(0xCC2C2C2E);
            p.setColor(Color.WHITE);
            g.drawRect(0, ht * (1 - value), w, ht, p);
            p.setTextSize(dp(22));
            p.setTextAlign(Paint.Align.CENTER);
            g.drawText(icon, w / 2, ht - dp(18), p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            value = Math.max(0, Math.min(1, 1 - e.getY() / getHeight()));
            live.accept(value);
            if (e.getAction() == MotionEvent.ACTION_UP) done.accept(value);
            invalidate();
            return true;
        }
    }

    private void build() {
        if (shade != null) return;
        shade = new FrameLayout(c);
        shade.setBackgroundColor(0xB3000000);
        shade.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downY = e.getRawY();
            if (e.getAction() == MotionEvent.ACTION_UP) settle(false); // тап или свайп вверх
            return true;
        });
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClickable(true);

        LinearLayout top = line(box, dp(152));
        LinearLayout net = card(top);
        LinearLayout n1 = line(net, dp(68)), n2 = line(net, dp(68));
        toggle(n1, "📶", 0xFF0A84FF, isOn("wifi_on"), on -> root("svc wifi " + (on ? "enable" : "disable")));
        toggle(n1, "ᛒ", 0xFF0A84FF, isOn("bluetooth_on"),
                on -> root("cmd bluetooth_manager " + (on ? "enable" : "disable")));
        toggle(n2, "⇅", 0xFF30D158, isOn("mobile_data"), on -> root("svc data " + (on ? "enable" : "disable")));
        toggle(n2, "✈", 0xFFFF9F0A, isOn("airplane_mode_on"),
                on -> root("cmd connectivity airplane-mode " + (on ? "enable" : "disable")));

        LinearLayout music = card(top);
        TextView title = circle("Музыка", 0);
        title.setTextSize(13);
        title.setSingleLine();
        MediaController m = media();
        if (m != null && m.getMetadata() != null)
            title.setText(m.getMetadata().getText(android.media.MediaMetadata.METADATA_KEY_TITLE));
        add(music, title, -1, 0, 1);
        LinearLayout keys = line(music, dp(64));
        player(keys, "⏮", x -> x.getTransportControls().skipToPrevious());
        player(keys, "⏯", x -> {
            PlaybackState s = x.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) x.getTransportControls().pause();
            else x.getTransportControls().play();
        });
        player(keys, "⏭", x -> x.getTransportControls().skipToNext());

        LinearLayout middle = line(box, dp(170));
        AudioManager am = c.getSystemService(AudioManager.class);
        int stream = AudioManager.STREAM_MUSIC, max = am.getStreamMaxVolume(stream);
        add(middle, new Bar("☀", Settings.System.getInt(c.getContentResolver(), "screen_brightness", 128) / 255f,
                this::brightness, v -> { lastBright = 0; brightness(v); }), 0, -1, 1);
        add(middle, new Bar("🔊", am.getStreamVolume(stream) / (float) max,
                v -> am.setStreamVolume(stream, Math.round(v * max), 0), v -> { }), 0, -1, 1);

        LinearLayout bottom = line(box, dp(76));
        toggle(bottom, "🔦", 0xFF0A84FF, torch, on -> flashlight());
        toggle(bottom, "📷", 0x55FFFFFF, false, on -> {
            settle(false);
            c.startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        toggle(bottom, "✂", 0x55FFFFFF, false, on -> {
            settle(false);
            h.postDelayed(() -> root("input keyevent 120"), 600);
        });
        toggle(bottom, "🔒", 0x55FFFFFF, false, on -> {
            settle(false);
            root("input keyevent 223");
        });

        shade.addView(box, new FrameLayout.LayoutParams(dp(320), -2, Gravity.CENTER));
        wm.addView(shade, params(-1, -1));
        progress(0);
    }

    // Прозрачность, сдвиг и масштаб идут параллельно и следуют за пальцем
    private void progress(float t) {
        shade.animate().cancel();
        box.animate().cancel();
        shade.setAlpha(t);
        box.setTranslationY(-dp(160) * (1 - t));
        box.setScaleX(0.8f + 0.2f * t);
        box.setScaleY(0.8f + 0.2f * t);
    }

    private void settle(boolean open) {
        if (shade == null) return;
        FrameLayout old = shade;
        LinearLayout panel = box;
        if (!open) shade = null;
        panel.animate().translationY(open ? 0 : -dp(160)).scaleX(open ? 1 : 0.8f)
                .scaleY(open ? 1 : 0.8f).setDuration(280);
        old.animate().alpha(open ? 1 : 0).setDuration(280)
                .withEndAction(open ? null : () -> wm.removeView(old));
    }

    void remove() {
        assist.remove(true);
        prefs().unregisterOnSharedPreferenceChangeListener(changed);
        c.getSystemService(SensorManager.class).unregisterListener(this);
        c.getSystemService(CameraManager.class).unregisterTorchCallback(torchState);
        if (shade != null) wm.removeView(shade);
        shade = null;
        wm.removeView(handle);
    }
}
