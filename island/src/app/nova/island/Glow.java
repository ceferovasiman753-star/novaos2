package app.nova.island;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;

class Glow extends View {
    private static Glow current;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix turn = new Matrix();
    private SweepGradient colors;
    private float t;

    private Glow(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
    }

    @Override protected void onDraw(Canvas g) {
        float w = getWidth(), ht = getHeight(), d = getResources().getDisplayMetrics().density;
        if (colors == null) {
            colors = new SweepGradient(w / 2, ht / 2, new int[] {0xFF0A84FF, 0xFFBF5AF2,
                    0xFFFF375F, 0xFFFF9F0A, 0xFF30D158, 0xFF0A84FF}, null);
            p.setShader(colors);
        }
        turn.setRotate(t * 720, w / 2, ht / 2);
        colors.setLocalMatrix(turn);
        float fade = Math.min(1, Math.min(t * 6, (1 - t) * 4));
        // Три слоя: широкий слабый и узкий яркий дают свечение
        for (int i = 3; i >= 1; i--) {
            p.setStrokeWidth(i * i * 2.5f * d);
            p.setAlpha((int) (fade * 255 / (i * 1.3f)));
            g.drawRoundRect(0, 0, w, ht, 32 * d, 32 * d, p);
        }
    }

    static void show(Context c, WindowManager wm) {
        if (current != null || !c.getSharedPreferences("zone", 0).getBoolean("glow", true)) return;
        Glow v = new Glow(c);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.alpha = 0.8f; // иначе Android не пропустит касания сквозь слой
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        wm.addView(v, lp);
        current = v;
        ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(2600);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(x -> {
            v.t = (float) x.getAnimatedValue();
            v.invalidate();
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) {
                wm.removeView(v);
                current = null;
            }
        });
        a.start();
    }
}
