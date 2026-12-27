package app.nova.island;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.BatteryManager;
import android.service.dreams.DreamService;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;

public class Clock extends DreamService {
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setFullscreen(true);
        setInteractive(false);
        setScreenBright(false);
        setContentView(new Face(this));
    }

    static class Face extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Face(Context c) {
            super(c);
            p.setTextAlign(Paint.Align.CENTER);
        }

        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), h = getHeight();
            int level = getContext().getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            Date now = new Date();
            float shift = (System.currentTimeMillis() / 60000 % 7) * 10 - 30;
            float y = h * 0.4f + shift;
            g.drawColor(0xFF000000);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(w * 0.3f);
            g.drawText(new SimpleDateFormat("HH:mm").format(now), w / 2, y, p);
            p.setTextSize(w * 0.05f);
            g.drawText(new SimpleDateFormat("EEEE, d MMMM").format(now), w / 2, y + w * 0.09f, p);
            p.setColor(level <= 15 ? 0xFFFF453A : 0xFF30D158);
            p.setTextSize(w * 0.1f);
            g.drawText("⚡ " + level + "%", w / 2, y + w * 0.3f, p);
            g.drawRect(w * 0.2f, y + w * 0.35f, w * (0.2f + 0.6f * level / 100f), y + w * 0.37f, p);
            postInvalidateDelayed(1000);
        }
    }
}
