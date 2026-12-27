package app.nova.island;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.service.dreams.DreamService;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;

public class Earth extends DreamService {
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setFullscreen(true);
        setInteractive(false);
        setScreenBright(false);
        setContentView(new Space(this));
    }

    // Упрощённые контуры материков: пары долгота, широта
    static final float[][] LAND = {
        // Африка
        {-17,15,-10,30,10,37,32,31,43,12,51,11,40,-5,35,-22,20,-35,12,-17,9,4,-8,5},
        // Евразия
        {-9,37,-2,49,10,55,12,66,28,71,70,73,110,76,170,68,142,54,122,39,121,23,105,10,98,8,88,22,78,8,68,24,57,25,48,30,43,13,35,28,36,36,27,37,23,38,14,45,3,42},
        // Северная Америка
        {-168,66,-130,70,-95,70,-80,73,-55,52,-75,38,-81,25,-97,26,-88,16,-80,9,-105,22,-124,40,-140,60},
        // Южная Америка
        {-80,9,-60,10,-35,-6,-40,-22,-58,-35,-68,-55,-75,-45,-70,-18,-81,-5},
        // Австралия
        {114,-22,130,-12,143,-11,153,-28,146,-39,131,-32,115,-35}
    };

    static class Space extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final long start = SystemClock.uptimeMillis();
        private final float[] stars = new float[240];

        Space(Context c) {
            super(c);
            Random r = new Random(7);
            for (int i = 0; i < stars.length; i++) stars[i] = r.nextFloat();
        }

        private static float ease(float t) {
            t = Math.max(0, Math.min(1, t));
            return t * t * (3 - 2 * t);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = (SystemClock.uptimeMillis() - start) % 30000 / 1000f;
            // 0-8 с: вся Земля, 8-16: ближе, 16-26: ещё ближе, 26-30: назад
            float zoom = 1 + 1.4f * ease((s - 6) / 6) + 4f * ease((s - 15) / 8)
                    - 5.4f * ease((s - 26) / 4);
            double lon0 = Math.toRadians(-40 + 89.9f * ease(s / 12) - 89.9f * ease((s - 26) / 4));
            double lat0 = Math.toRadians(10 + 30.4f * ease(s / 12) - 30.4f * ease((s - 26) / 4));
            float cx = w / 2, cy = h * 0.58f, R = w * 0.4f * zoom;

            c.drawColor(0xFF000000);
            p.setShader(null);
            p.setColor(0x99FFFFFF);
            for (int i = 0; i < stars.length; i += 2)
                c.drawCircle(stars[i] * w, stars[i + 1] * h, 1.5f, p);

            p.setShader(new RadialGradient(cx - R * 0.3f, cy - R * 0.3f, R * 1.4f,
                    0xFF2F7FD0, 0xFF04162E, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R, p);
            p.setShader(null);
            p.setColor(0xFF2E7D4F);
            for (float[] land : LAND) {
                path.rewind();
                boolean any = false, first = true;
                for (int i = 0; i < land.length; i += 2) {
                    int j = (i + 2) % land.length;
                    float dl = land[j] - land[i];
                    for (int k = 0; k < 8; k++) {
                        double lon = Math.toRadians(land[i] + dl * k / 8) - lon0;
                        double lat = Math.toRadians(land[i + 1] + (land[j + 1] - land[i + 1]) * k / 8);
                        double x = Math.cos(lat) * Math.sin(lon);
                        double y = Math.cos(lat0) * Math.sin(lat)
                                - Math.sin(lat0) * Math.cos(lat) * Math.cos(lon);
                        double z = Math.sin(lat0) * Math.sin(lat)
                                + Math.cos(lat0) * Math.cos(lat) * Math.cos(lon);
                        if (z < 0) {
                            double n = Math.max(1e-6, Math.hypot(x, y));
                            x /= n;
                            y /= n;
                        } else any = true;
                        float px = cx + (float) x * R, py = cy - (float) y * R;
                        if (first) path.moveTo(px, py);
                        else path.lineTo(px, py);
                        first = false;
                    }
                }
                path.close();
                if (any) c.drawPath(path, p);
            }
            // Огонёк Баку появляется при приближении
            float near = ease((s - 14) / 4) - ease((s - 26) / 2);
            if (near > 0) {
                p.setColor(0xFFFFD54F);
                p.setAlpha((int) (255 * near));
                c.drawCircle(cx, cy, 10 + 4 * (float) Math.sin(s * 4), p);
                p.setTextSize(w * 0.045f);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("Баку", cx, cy + w * 0.08f, p);
            }
            // Часы чуть сдвигаются, чтобы не было следов на экране
            float shift = (System.currentTimeMillis() / 60000 % 5) * 8;
            p.setColor(0xFFFFFFFF);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(w * 0.22f);
            c.drawText(new SimpleDateFormat("HH:mm").format(new Date()), w / 2, h * 0.17f + shift, p);
            p.setTextSize(w * 0.045f);
            c.drawText(new SimpleDateFormat("EEEE, d MMMM").format(new Date()), w / 2, h * 0.21f + shift, p);
            postInvalidateDelayed(33);
        }
    }
}
