package app.nova.island;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class Nova extends Activity {
    private LinearLayout box;
    private SharedPreferences z;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        z = getSharedPreferences("zone", 0);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 96);

        title("NovaOS: настрой всё под себя", 24);
        title("Цвет стекла", 16);
        LinearLayout colors = new LinearLayout(this);
        for (int color : new int[] {0xFFFFFF, 0x0A84FF, 0xBF5AF2, 0xFF375F, 0xFF9F0A, 0x30D158}) {
            Button c = new Button(this);
            c.setBackgroundColor(0xFF000000 | color);
            c.setOnClickListener(v -> z.edit().putInt("accent", color).apply());
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, 120, 1);
            l.setMargins(8, 8, 8, 8);
            colors.addView(c, l);
        }
        box.addView(colors);
        slider("Плотность стекла", "glass", 100, 40, 200);
        slider("Размер значков", "isize", 60, 40, 72);
        slider("Скругление значков", "round", 23, 0, 50);
        slider("Значков в ряду", "cols", 4, 3, 6);
        slider("Длительность анимаций рабочего стола, %", "speed", 100, 50, 200);
        slider("Стиль анимаций: мягкий, пружинный, резкий", "style", 0, 0, 2);
        button("Зона центра, стук, AssistiveTouch", new Intent(this, Main.class));

        title("Автор: Asiman", 20);
        link("Telegram-канал", "https://t.me/asiman_developer");
        link("Написать в Telegram", "https://t.me/asiman_dev");
        link("TikTok", "https://www.tiktok.com/@asiman.dev");
        link("Instagram", "https://www.instagram.com/asiman.dev");

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void title(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setPadding(0, 40, 0, 8);
        box.addView(t);
    }

    private void button(String s, Intent i) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(v -> {
            try {
                startActivity(i);
            } catch (Exception ignored) { }
        });
        box.addView(b);
    }

    private void link(String s, String url) {
        button(s, new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    private void slider(String name, String key, int start, int min, int max) {
        title(name, 16);
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(z.getInt(key, start));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int v, boolean user) {
                if (user) z.edit().putInt(key, v).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        box.addView(s);
    }
}
