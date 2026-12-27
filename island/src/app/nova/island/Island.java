package app.nova.island;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.service.notification.*;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import android.media.session.MediaController;

public class Island extends NotificationListenerService {
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout root, buttons;
    private ControlCenter center;
    private TextView label, play;
    private WindowManager.LayoutParams p;
    private ValueAnimator anim;
    private MediaController media;
    private PendingIntent alertIntent;
    private String alert = "", shown = "";
    private long alertUntil;
    private boolean expanded, charging, low;

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (AudioManager.RINGER_MODE_CHANGED_ACTION.equals(i.getAction())) {
                if (isInitialStickyBroadcast()) return;
                int m = i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, 2);
                flash(m == 0 ? "🔕 Без звука" : m == 1 ? "📳 Вибрация" : "🔔 Звук", null);
                return;
            }
            int level = i.getIntExtra("level", 100);
            boolean plug = i.getIntExtra("plugged", 0) != 0;
            if (plug && !charging) flash("⚡ Зарядка " + level + "%", null);
            if (!plug && level <= 15 && !low) flash("🪫 Осталось " + level + "%", null);
            charging = plug;
            low = level <= 15;
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() { update(); h.postDelayed(this, 700); }
    };

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView text(int size) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(String s, Runnable r) {
        TextView t = text(26);
        t.setText(s);
        t.setOnClickListener(v -> { if (media != null) r.run(); });
        buttons.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        return t;
    }

    private boolean playing() {
        return media != null && media.getPlaybackState() != null
                && media.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
    }

    @Override public void onListenerConnected() {
        if (root != null || !android.provider.Settings.canDrawOverlays(this)) return;
        wm = getSystemService(WindowManager.class);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setCornerRadius(dp(28));
        root.setBackground(bg);
        label = text(13);
        label.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(label, new LinearLayout.LayoutParams(-1, 0, 1));
        buttons = new LinearLayout(this);
        root.addView(buttons, new LinearLayout.LayoutParams(-1, dp(56)));
        button("⏮", () -> media.getTransportControls().skipToPrevious());
        play = button("⏯", () -> {
            if (playing()) media.getTransportControls().pause();
            else media.getTransportControls().play();
        });
        button("⏭", () -> media.getTransportControls().skipToNext());
        buttons.setVisibility(View.GONE);
        label.setOnClickListener(v -> open());
        label.setOnLongClickListener(v -> {
            if (media != null) { expanded = !expanded; shown = null; update(); }
            return true;
        });
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_OUTSIDE && expanded) {
                expanded = false; shown = null; update();
            }
            return false;
        });
        p = new WindowManager.LayoutParams(dp(40), dp(30),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        p.y = getResources().getDimensionPixelSize(id) + dp(2);
        root.setVisibility(View.GONE);
        wm.addView(root, p);
        center = new ControlCenter(this, wm);
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        registerReceiver(events, f);
        h.post(tick);
    }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        Notification n = s.getNotification();
        if (s.isOngoing() || s.getPackageName().equals(getPackageName())
                || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0
                || Notification.CATEGORY_TRANSPORT.equals(n.category)) return;
        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title != null) flash("● " + title, n.contentIntent);
    }

    private void flash(String s, PendingIntent open) {
        if (root == null) return;
        Glow.show(this, wm);
        alert = s;
        alertIntent = open;
        alertUntil = SystemClock.uptimeMillis() + 4000;
        expanded = false;
        update();
    }

    private void open() {
        boolean isAlert = SystemClock.uptimeMillis() < alertUntil;
        PendingIntent i = isAlert ? alertIntent : media == null ? null : media.getSessionActivity();
        try {
            if (i != null) {
                ActivityOptions o = ActivityOptions.makeBasic();
                if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                i.send(this, 0, null, null, null, null, o.toBundle());
            } else if (!isAlert && media != null) {
                Intent l = getPackageManager().getLaunchIntentForPackage(media.getPackageName());
                if (l != null) startActivity(l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        } catch (PendingIntent.CanceledException ignored) { }
        expanded = false;
        alertUntil = 0;
        update();
    }

    private void update() {
        if (root == null) return;
        media = null;
        String s = "";
        for (MediaController c : getSystemService(MediaSessionManager.class)
                .getActiveSessions(new ComponentName(this, Island.class))) {
            PlaybackState st = c.getPlaybackState();
            MediaMetadata d = c.getMetadata();
            if (st == null || d == null) continue;
            if (st.getState() != PlaybackState.STATE_PLAYING
                    && st.getState() != PlaybackState.STATE_PAUSED) continue;
            media = c;
            CharSequence t = d.getText(MediaMetadata.METADATA_KEY_TITLE);
            CharSequence a = d.getText(MediaMetadata.METADATA_KEY_ARTIST);
            s = "♫  " + (t == null ? "" : t);
            if (expanded && a != null) s += "\n" + a;
            break;
        }
        if (media == null) expanded = false;
        play.setText(playing() ? "❚❚" : "▶");
        if (SystemClock.uptimeMillis() < alertUntil) s = alert;
        if (!s.equals(shown)) show(s);
    }

    // Анимация всегда стартует с текущего размера, поэтому её можно прервать
    private void show(String s) {
        shown = s;
        if (anim != null) anim.cancel();
        boolean on = !s.isEmpty();
        if (on) {
            label.setMaxLines(expanded ? 2 : 1);
            label.setText(s);
            root.setVisibility(View.VISIBLE);
        }
        buttons.setVisibility(expanded ? View.VISIBLE : View.GONE);
        int w = p.width, ht = p.height;
        int toW = expanded ? dp(320) : on ? dp(220) : dp(40);
        int toH = expanded ? dp(124) : dp(30);
        float a = root.getAlpha();
        anim = ValueAnimator.ofFloat(0, 1).setDuration(450);
        anim.setInterpolator(new OvershootInterpolator(1.1f));
        anim.addUpdateListener(x -> {
            float t = (float) x.getAnimatedValue();
            p.width = Math.round(w + (toW - w) * t);
            p.height = Math.round(ht + (toH - ht) * t);
            root.setAlpha(Math.max(0, Math.min(1, a + ((on ? 1 : 0) - a) * t)));
            wm.updateViewLayout(root, p);
        });
        anim.start();
        if (!on) h.postDelayed(() -> {
            if (root != null && "".equals(shown)) root.setVisibility(View.GONE);
        }, 460);
    }

    @Override public void onListenerDisconnected() { remove(); }
    @Override public void onDestroy() { remove(); super.onDestroy(); }

    private void remove() {
        if (root == null) return;
        h.removeCallbacksAndMessages(null);
        if (anim != null) anim.cancel();
        unregisterReceiver(events);
        wm.removeView(root);
        center.remove();
        root = null;
        shown = "";
    }
}
