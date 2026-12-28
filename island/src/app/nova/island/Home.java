package app.nova.island;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

public class Home extends Activity {
    private LinearLayout pages;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        build();
    }

    // Обновляем список после установки приложений и проигрываем появление
    @Override protected void onRestart() {
        super.onRestart();
        build();
    }

    private void build() {
        int width = getResources().getDisplayMetrics().widthPixels;
        android.content.SharedPreferences z = getSharedPreferences("zone", 0);
        int cols = z.getInt("cols", 4), size = z.getInt("isize", 60), style = z.getInt("style", 0);
        long time = 350L * z.getInt("speed", 100) / 100;
        android.view.animation.Interpolator curve = style == 1
                ? new android.view.animation.OvershootInterpolator(2)
                : new DecelerateInterpolator(style == 2 ? 4 : 2);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        pages = new LinearLayout(this);
        scroll.addView(pages);
        float[] down = new float[1];
        int[] page = new int[1];
        // Листание по страницам
        scroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_MOVE && down[0] == 0) down[0] = e.getRawX();
            if (e.getAction() != MotionEvent.ACTION_UP) return false;
            float dx = down[0] == 0 ? 0 : e.getRawX() - down[0];
            down[0] = 0;
            if (dx < -dp(40)) page[0] = Math.min(pages.getChildCount() - 1, page[0] + 1);
            if (dx > dp(40)) page[0] = Math.max(0, page[0] - 1);
            scroll.post(() -> scroll.smoothScrollTo(page[0] * width, 0));
            return true;
        });
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort((x, y) -> x.loadLabel(getPackageManager()).toString()
                .compareToIgnoreCase(y.loadLabel(getPackageManager()).toString()));
        GridLayout grid = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % (cols * 5) == 0) {
                grid = new GridLayout(this);
                grid.setColumnCount(cols);
                pages.addView(grid, new LinearLayout.LayoutParams(width, -1));
            }
            ResolveInfo r = apps.get(i);
            Intent open = new Intent(Intent.ACTION_MAIN)
                    .setClassName(r.activityInfo.packageName, r.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            View icon = icon(r, open, r.loadLabel(getPackageManager()).toString());
            grid.addView(icon, new LinearLayout.LayoutParams(width / cols, dp(size + 48)));
            // Значки появляются волной: сдвиг, масштаб и прозрачность вместе
            icon.setAlpha(0);
            icon.setScaleX(1.3f);
            icon.setScaleY(1.3f);
            icon.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(i % (cols * 5) * time / 30)
                    .setDuration(time).setInterpolator(curve);
        }

        LinearLayout dock = new LinearLayout(this);
        dock.setBackground(Glass.of(this, 32));
        dock(dock, new Intent(Intent.ACTION_DIAL));
        dock(dock, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
        dock(dock, new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")));
        dock(dock, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, dp(92));
        l.setMargins(dp(10), 0, dp(10), dp(10));
        root.addView(dock, l);
        setContentView(root);
    }

    private void dock(LinearLayout dock, Intent i) {
        ResolveInfo r = getPackageManager().resolveActivity(i, 0);
        if (r == null) r = getPackageManager().resolveActivity(new Intent(Settings.ACTION_SETTINGS), 0);
        dock.addView(icon(r, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), null),
                new LinearLayout.LayoutParams(0, -1, 1));
    }

    private View icon(ResolveInfo r, Intent open, String name) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        ImageView image = new ImageView(this);
        image.setImageDrawable(r.loadIcon(getPackageManager()));
        image.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * getSharedPreferences("zone", 0).getInt("round", 23) / 100f);
            }
        });
        image.setClipToOutline(true);
        android.content.SharedPreferences z = getSharedPreferences("zone", 0);
        int side = Math.min(dp(z.getInt("isize", 60)),
                getResources().getDisplayMetrics().widthPixels / z.getInt("cols", 4) - dp(8));
        box.addView(image, new LinearLayout.LayoutParams(side, side));
        if (name != null) {
            TextView t = new TextView(this);
            t.setText(name);
            t.setTextSize(12);
            t.setTextColor(Color.WHITE);
            t.setShadowLayer(4, 0, 1, Color.BLACK);
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        // Значок «проседает» под пальцем, приложение вырастает из него
        box.setOnTouchListener((v, e) -> {
            boolean pressed = e.getAction() == MotionEvent.ACTION_DOWN;
            if (pressed || e.getAction() == MotionEvent.ACTION_UP
                    || e.getAction() == MotionEvent.ACTION_CANCEL) {
                image.animate().scaleX(pressed ? 0.85f : 1).scaleY(pressed ? 0.85f : 1).setDuration(120);
            }
            return false;
        });
        box.setOnClickListener(v -> {
            try {
                startActivity(open, ActivityOptions.makeScaleUpAnimation(
                        image, 0, 0, image.getWidth(), image.getHeight()).toBundle());
            } catch (Exception ignored) { }
        });
        box.setOnLongClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + r.activityInfo.packageName)));
            return true;
        });
        return box;
    }

    @Override public void onBackPressed() { }
}
