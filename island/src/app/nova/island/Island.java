package app.nova.island;
import android.animation.ValueAnimator;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.service.notification.NotificationListenerService;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

public class Island extends NotificationListenerService {
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private TextView v;
    private WindowManager.LayoutParams p;
    private ValueAnimator anim;
    private MediaController media;
    private String shown = "";
    private boolean charging;
    private long chargeUntil;

    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            boolean now = i.getIntExtra("plugged", 0) != 0;
            if (now && !charging) chargeUntil = SystemClock.uptimeMillis() + 4000;
            charging = now;
            level = i.getIntExtra("level", 0);
        }
    };
    private int level;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            h.postDelayed(this, 700);
        }
    };

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override public void onListenerConnected() {
        if (v != null || !android.provider.Settings.canDrawOverlays(this)) return;
        wm = getSystemService(WindowManager.class);
        v = new TextView(this);
        v.setTextColor(Color.WHITE);
        v.setTextSize(13);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setCornerRadius(dp(20));
        v.setBackground(bg);
        v.setOnClickListener(x -> {
            if (media == null || media.getPlaybackState() == null) return;
            if (media.getPlaybackState().getState() == PlaybackState.STATE_PLAYING)
                media.getTransportControls().pause();
            else media.getTransportControls().play();
        });
        v.setOnLongClickListener(x -> {
            if (media != null) media.getTransportControls().skipToNext();
            return true;
        });
        p = new WindowManager.LayoutParams(dp(90), dp(30),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        p.y = getResources().getDimensionPixelSize(id) + dp(2); // под чёлкой
        v.setVisibility(View.GONE);
        wm.addView(v, p);
        registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        h.post(tick);
    }

    private void update() {
        media = null;
        String text = "";
        MediaSessionManager m = getSystemService(MediaSessionManager.class);
        for (MediaController c : m.getActiveSessions(new ComponentName(this, Island.class))) {
            PlaybackState s = c.getPlaybackState();
            MediaMetadata d = c.getMetadata();
            if (s == null || d == null) continue;
            boolean play = s.getState() == PlaybackState.STATE_PLAYING;
            if (!play && s.getState() != PlaybackState.STATE_PAUSED) continue;
            media = c;
            CharSequence title = d.getText(MediaMetadata.METADATA_KEY_TITLE);
            text = (play ? "♫  " : "❚❚  ") + (title == null ? "" : title);
            break;
        }
        if (SystemClock.uptimeMillis() < chargeUntil) text = "⚡ " + level + "%";
        if (!text.equals(shown)) show(text);
    }

    // Новая анимация стартует с текущей позиции, прерывая старую (как в iOS)
    private void show(String text) {
        shown = text;
        if (anim != null) anim.cancel();
        boolean open = !text.isEmpty();
        if (open) {
            v.setText(text);
            v.setVisibility(View.VISIBLE);
        }
        int from = p.width, to = open ? dp(220) : dp(40);
        float a = v.getAlpha();
        anim = ValueAnimator.ofFloat(0, 1).setDuration(450);
        anim.setInterpolator(new OvershootInterpolator(1.2f));
        anim.addUpdateListener(x -> {
            float t = (float) x.getAnimatedValue();
            p.width = Math.round(from + (to - from) * t);
            v.setAlpha(Math.max(0, Math.min(1, a + ((open ? 1 : 0) - a) * t)));
            wm.updateViewLayout(v, p);
        });
        anim.start();
        if (!open) h.postDelayed(() -> { if (shown.isEmpty()) v.setVisibility(View.GONE); }, 460);
    }

    @Override public void onListenerDisconnected() { remove(); }
    @Override public void onDestroy() { remove(); super.onDestroy(); }

    private void remove() {
        if (v == null) return;
        h.removeCallbacksAndMessages(null);
        unregisterReceiver(battery);
        wm.removeView(v);
        v = null;
        shown = "";
    }
}
