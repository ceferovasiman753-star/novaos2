package app.nova.island;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.TextView;

class Assist {
    private final Context c;
    private final WindowManager wm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final SharedPreferences.OnSharedPreferenceChangeListener changed;
    private final Runnable fade;
    private TextView dot;
    private FrameLayout menu;
    private WindowManager.LayoutParams p;
    private float downX, downY;
    private int startX, startY;
    private boolean moved;

    Assist(Context context, WindowManager manager) {
        c = context;
        wm = manager;
        fade = () -> { if (dot != null) dot.animate().alpha(0.4f); };
        changed = (s, k) -> { if ("assist".equals(k)) sync(); };
        prefs().registerOnSharedPreferenceChangeListener(changed);
        sync();
    }

    private SharedPreferences prefs() { return c.getSharedPreferences("zone", 0); }

    private int dp(int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private WindowManager.LayoutParams params(int size) {
        return new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    private void sync() {
        boolean want = prefs().getBoolean("assist", false);
        if (!want) {
            remove(false);
        } else if (dot == null) {
            dot = new TextView(c);
            dot.setText("◉");
            dot.setTextSize(28);
            dot.setTextColor(Color.WHITE);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(Glass.of(c, 27));
            p = params(dp(54));
            p.gravity = Gravity.TOP | Gravity.START;
            p.y = dp(350);
            dot.setOnTouchListener((v, e) -> touch(e));
            wm.addView(dot, p);
            h.postDelayed(fade, 3000);
        }
    }

    // Перетаскивание: кнопка прилипает к ближайшему краю
    private boolean touch(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            h.removeCallbacks(fade);
            dot.setAlpha(1);
            downX = e.getRawX();
            downY = e.getRawY();
            startX = p.x;
            startY = p.y;
            moved = false;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
            moved = moved || Math.hypot(dx, dy) > dp(8);
            if (moved) {
                p.x = startX + (int) dx;
                p.y = startY + (int) dy;
                wm.updateViewLayout(dot, p);
            }
        } else {
            if (moved) {
                int w = c.getResources().getDisplayMetrics().widthPixels;
                p.x = p.x + p.width / 2 < w / 2 ? 0 : w - p.width;
                wm.updateViewLayout(dot, p);
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                open();
            }
            h.postDelayed(fade, 3000);
        }
        return true;
    }

    private void item(GridLayout grid, String text, String cmd) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> {
            close();
            h.postDelayed(() -> Glass.root(c, cmd), 350);
        });
        GridLayout.LayoutParams l = new GridLayout.LayoutParams();
        l.width = dp(92);
        l.height = dp(92);
        grid.addView(t, l);
    }

    private void open() {
        if (menu != null) return;
        menu = new FrameLayout(c);
        menu.setOnClickListener(v -> close());
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(3);
        grid.setPadding(dp(10), dp(10), dp(10), dp(10));
        grid.setBackground(Glass.of(c, 36));
        menu.setBackgroundColor(0x88000000);
        item(grid, "🔔\nУведомления", "cmd statusbar expand-notifications");
        item(grid, "📸\nСнимок", "input keyevent 120");
        item(grid, "🔒\nБлок", "input keyevent 223");
        item(grid, "◀\nНазад", "input keyevent 4");
        item(grid, "⬤\nДомой", "input keyevent 3");
        item(grid, "▢\nНедавние", "input keyevent 187");
        item(grid, "🔉\nТише", "input keyevent 25");
        item(grid, "⚙\nНастройки", "am start -a android.settings.SETTINGS");
        item(grid, "🔊\nГромче", "input keyevent 24");
        item(grid, "⏺\nЗапись 30с", "screenrecord --time-limit 30 /sdcard/Movies/nova_$(date +%s).mp4");
        item(grid, "🌙\nТемнота", "cmd uimode night | grep -q yes && cmd uimode night no || cmd uimode night yes");
        item(grid, "🧹\nОчистить", "am kill-all");
        menu.addView(grid, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        wm.addView(menu, Glass.blur(params(-1)));
        grid.setScaleX(0.4f);
        grid.setScaleY(0.4f);
        menu.setAlpha(0);
        menu.animate().alpha(1).setDuration(200);
        grid.animate().scaleX(1).scaleY(1).setDuration(300);
    }

    private void close() {
        if (menu == null) return;
        wm.removeView(menu);
        menu = null;
    }

    void remove(boolean forever) {
        if (forever) prefs().unregisterOnSharedPreferenceChangeListener(changed);
        close();
        h.removeCallbacks(fade);
        if (dot != null) wm.removeView(dot);
        dot = null;
    }
}
