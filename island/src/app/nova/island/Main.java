package app.nova.island;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class Main extends Activity {
    @Override protected void onResume() {
        super.onResume();
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } else if (!Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners").contains(getPackageName())) {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } else {
            settings();
        }
    }

    private void settings() {
        SharedPreferences z = getSharedPreferences("zone", 0);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 48);
        TextView info = new TextView(this);
        info.setText("Зона пункта управления. Белая полоска двигается сразу. Откройте центр, потянув по ней вниз.");
        box.addView(info);
        check(box, z, "Слева (иначе справа)", "left");
        check(box, z, "Сделать зону невидимой", "hide");
        slider(box, z, "Отступ сверху", "y", 150, 0, 650);
        slider(box, z, "Отступ от края", "x", 0, 0, 300);
        slider(box, z, "Ширина", "w", 10, 6, 200);
        slider(box, z, "Высота", "h", 100, 10, 400);
        check(box, z, "Двойной стук по задней крышке", "tap");
        check(box, z, "Стук делает скриншот (иначе фонарик)", "tapShot");
        slider(box, z, "Сила стука (меньше = чувствительнее)", "tapk", 25, 8, 70);
        check(box, z, "Плавающая кнопка (AssistiveTouch)", "assist");
        CheckBox glow = new CheckBox(this);
        glow.setText("Светящиеся края при уведомлениях");
        glow.setChecked(z.getBoolean("glow", true));
        glow.setOnCheckedChangeListener((v, on) -> z.edit().putBoolean("glow", on).apply());
        box.addView(glow);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void check(LinearLayout box, SharedPreferences z, String name, String key) {
        CheckBox b = new CheckBox(this);
        b.setText(name);
        b.setChecked(z.getBoolean(key, false));
        b.setOnCheckedChangeListener((v, on) -> z.edit().putBoolean(key, on).apply());
        box.addView(b);
    }

    private void slider(LinearLayout box, SharedPreferences z, String name, String key,
                        int start, int min, int max) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setPadding(0, 40, 0, 0);
        box.addView(t);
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
