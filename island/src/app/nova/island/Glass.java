package app.nova.island;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.Toast;

class Glass {
    // «Жидкое стекло»: полупрозрачный блик по диагонали и светлая кромка
    static GradientDrawable of(Context c, int radius) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0x70FFFFFF, 0x26FFFFFF, 0x18FFFFFF, 0x45FFFFFF});
        g.setCornerRadius(radius * d);
        g.setStroke(Math.round(1.2f * d), 0x99FFFFFF);
        return g;
    }

    // Настоящее размытие, если прошивка его поддерживает
    static WindowManager.LayoutParams blur(WindowManager.LayoutParams p) {
        p.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        p.setBlurBehindRadius(60);
        return p;
    }

    static void root(Context c, String cmd) {
        new Thread(() -> {
            int code = -1;
            try {
                code = new ProcessBuilder("su", "-c", cmd).start().waitFor();
            } catch (Exception ignored) { }
            if (code != 0) new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c,
                    "Нет root: Magisk → Superuser → Nova Island", Toast.LENGTH_LONG).show());
        }).start();
    }
}
