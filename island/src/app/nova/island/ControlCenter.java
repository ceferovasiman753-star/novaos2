package app.nova.island;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

class ControlCenter {
    private final Context c;
    private final WindowManager wm;
    private final View handle;
    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout shade;
    private boolean torch;

    private final CameraManager.TorchCallback torchState = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) {
            if (id.equals("0")) torch = on;
        }
    };

    ControlCenter(Context context, WindowManager manager) {
        c = context;
        wm = manager;
        handle = new View(c);
        handle.setBackground(round(0x66FFFFFF, 4));
        handle.setOnClickListener(v -> open());
        WindowManager.LayoutParams p = params(dp(8), dp(90));
        p.gravity = Gravity.TOP | Gravity.END;
        p.y = dp(150);
        wm.addView(handle, p);
        c.getSystemService(CameraManager.class).registerTorchCallback(torchState, h);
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

    private boolean isOn(String key) {
        return Settings.Global.getInt(c.getContentResolver(), key, 0) != 0;
    }

    private void tile(LinearLayout row, String text, boolean on, Runnable action) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Color.WHITE);
        t.setBackground(round(on ? 0xFF0A84FF : 0x55FFFFFF, 22));
        t.setOnClickListener(v -> {
            action.run();
            close();
        });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(76), 1);
        l.setMargins(dp(5), dp(5), dp(5), dp(5));
        row.addView(t, l);
    }

    private LinearLayout row(LinearLayout box) {
        LinearLayout r = new LinearLayout(c);
        box.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private SeekBar slider(LinearLayout box, String name, int max, int value) {
        TextView t = new TextView(c);
        t.setText(name);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(14), dp(12), 0, 0);
        box.addView(t);
        SeekBar s = new SeekBar(c);
        s.setMax(max);
        s.setProgress(value);
        box.addView(s, new LinearLayout.LayoutParams(-1, dp(44)));
        return s;
    }

    private interface Change { void to(int value); }

    private static SeekBar.OnSeekBarChangeListener on(Change live, Change done) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (user) live.to(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { done.to(s.getProgress()); }
        };
    }

    private void open() {
        if (shade != null) return;
        shade = new FrameLayout(c);
        shade.setBackgroundColor(0x99000000);
        shade.setOnClickListener(v -> close());
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(16));
        box.setBackground(round(0xEE1C1C1E, 32));
        box.setClickable(true);

        boolean wifi = isOn("wifi_on"), bt = isOn("bluetooth_on"), data = isOn("mobile_data");
        LinearLayout a = row(box);
        tile(a, "Wi-Fi", wifi, () -> root("svc wifi " + (wifi ? "disable" : "enable")));
        tile(a, "Bluetooth", bt, () -> root("cmd bluetooth_manager " + (bt ? "disable" : "enable")));
        tile(a, "Интернет", data, () -> root("svc data " + (data ? "disable" : "enable")));
        LinearLayout b = row(box);
        tile(b, "🔦 Фонарик", torch, () -> {
            try {
                c.getSystemService(CameraManager.class).setTorchMode("0", !torch);
            } catch (Exception ignored) { }
        });
        tile(b, "📸 Снимок", false, () -> h.postDelayed(() -> root("input keyevent 120"), 600));
        tile(b, "🔒 Блок", false, () -> root("input keyevent 223"));

        AudioManager am = c.getSystemService(AudioManager.class);
        int music = AudioManager.STREAM_MUSIC;
        slider(box, "Громкость", am.getStreamMaxVolume(music), am.getStreamVolume(music))
                .setOnSeekBarChangeListener(on(v -> am.setStreamVolume(music, v, 0), v -> { }));
        int now = Settings.System.getInt(c.getContentResolver(), "screen_brightness", 128);
        slider(box, "Яркость", 255, now).setOnSeekBarChangeListener(on(v -> { },
                v -> root("settings put system screen_brightness_mode 0; "
                        + "settings put system screen_brightness " + Math.max(5, v))));

        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(dp(330), -2, Gravity.CENTER);
        shade.addView(box, l);
        wm.addView(shade, params(-1, -1));
        // Масштаб, сдвиг и прозрачность идут параллельно
        box.setScaleX(0.7f);
        box.setScaleY(0.7f);
        box.setTranslationX(dp(90));
        shade.setAlpha(0);
        shade.animate().alpha(1).setDuration(250);
        box.animate().scaleX(1).scaleY(1).translationX(0).setDuration(380);
    }

    private void close() {
        if (shade == null) return;
        FrameLayout old = shade;
        shade = null;
        old.animate().alpha(0).setDuration(200).withEndAction(() -> wm.removeView(old));
    }

    void remove() {
        c.getSystemService(CameraManager.class).unregisterTorchCallback(torchState);
        if (shade != null) wm.removeView(shade);
        shade = null;
        wm.removeView(handle);
    }
}
