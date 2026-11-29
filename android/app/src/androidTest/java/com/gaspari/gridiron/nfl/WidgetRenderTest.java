package com.gaspari.gridiron.nfl;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Parcel;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WidgetRenderTest {
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private void walk(View v, int x, int y, int w, int h, StringBuilder bad, int[] count) {
        if (v.getVisibility() != View.VISIBLE) return;
        int left = x + v.getLeft(), top = y + v.getTop();
        String id = v.getId() > 0 ? app.getResources().getResourceEntryName(v.getId()) : "";
        if (id.equals("widget_rank")) count[1]++;
        if (id.equals("widget_round")) count[2]++;
        if (v instanceof TextView && ((TextView) v).getText().length() > 0) {
            TextView t = (TextView) v;
            count[0]++;
            android.text.Layout l = t.getLayout();
            boolean cut = false;
            if (l != null) for (int i = 0; i < l.getLineCount(); i++) cut |= l.getEllipsisCount(i) > 0;
            if (cut) bad.append("[shortened ").append(id).append(" '").append(t.getText()).append("']");
            if (l != null && l.getHeight() > t.getHeight() + 1) bad.append("[squashed ").append(id).append(" ").append(l.getHeight()).append(">").append(t.getHeight()).append("]");
            if (left + t.getWidth() > w + 1 || top + t.getHeight() > h + 1 || t.getWidth() == 0 || t.getHeight() == 0)
                bad.append("[off-widget ").append(id).append(" '").append(t.getText()).append("']");
        }
        if (v instanceof android.widget.ImageView && id.endsWith("_logo") && ((android.widget.ImageView) v).getDrawable() == null)
            bad.append("[no image ").append(id).append("]");
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), left, top, w, h, bad, count);
        }
    }

    @Test
    public void providerIsRegistered() {
        boolean found = false;
        for (AppWidgetProviderInfo i : AppWidgetManager.getInstance(app).getInstalledProviders())
            found |= i.provider.getPackageName().equals(app.getPackageName());
        assertTrue("widget provider installed", found);
    }

    @Test
    public void rendersEveryStateAndSize() throws Exception {
        int[][] sizes = {{340, 400}, {340, 250}, {250, 150}};
        for (String name : new String[]{"preseason", "week5", "po0", "po3", "champion", "empty"}) {
            String json = null;
            if (!name.equals("empty")) {
                InputStream in = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(name + ".json");
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
                json = b.toString("UTF-8");
            }
            for (int[] s : sizes) {
                RemoteViews rv = GridironWidget.build(app, 1, json, 0, s[0], s[1]);
                Parcel p = Parcel.obtain();
                rv.writeToParcel(p, 0);
                Log.i("WIDGETTEST", name + " " + s[0] + "x" + s[1] + " parcel bytes " + p.dataSize());
                p.recycle();
                final String file = name + "-" + s[0] + "x" + s[1] + ".png";
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    float d = app.getResources().getDisplayMetrics().density;
                    int w = Math.round(s[0] * d), h = Math.round(s[1] * d);
                    View view = rv.apply(app, new FrameLayout(app));
                    view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                    view.layout(0, 0, w, h);
                    TextView title = view.findViewById(R.id.widget_title);
                    assertNotNull(title);
                    StringBuilder bad = new StringBuilder();
                    int[] count = new int[3];
                    walk(view, 0, 0, w, h, bad, count);
                    Log.i("WIDGETTEST", "LAYOUT " + file + " texts=" + count[0] + " rows=" + count[1] + " cards=" + count[2]
                            + " problems=" + (bad.length() == 0 ? "none" : bad.toString()));
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    view.draw(new Canvas(bmp));
                    try (FileOutputStream out = new FileOutputStream(new File(app.getExternalFilesDir(null), file))) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                    } catch (IOException e) {
                        throw new AssertionError(e);
                    }
                });
            }
        }
    }
}
