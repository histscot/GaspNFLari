package com.gaspari.gridiron.nfl;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Home-screen widget: conference standings, or the next playoff matchups during the postseason. */
public class GridironWidget extends AppWidgetProvider {
    private static final String PREFS = "gridiron_widget";
    private static final String ACTION_NEXT = "com.gaspari.gridiron.nfl.WIDGET_NEXT_PAGE";

    static void store(Context c, String json) {
        prefs(c).edit().putString("data", json).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, GridironWidget.class))) draw(c, m, id);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        draw(c, m, id);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (int id : ids) e.remove("page" + id);
        e.apply();
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (ACTION_NEXT.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
            prefs(c).edit().putInt("page" + id, prefs(c).getInt("page" + id, 0) + 1).apply();
            draw(c, AppWidgetManager.getInstance(c), id);
            return;
        }
        super.onReceive(c, intent);
    }

    private static void draw(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int w = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        m.updateAppWidget(id, build(c, id, prefs(c).getString("data", null), prefs(c).getInt("page" + id, 0),
                w > 0 ? w : 320, h > 0 ? h : 320));
    }

    /** Builds the widget for a given size in dp. */
    static RemoteViews build(Context c, int id, String json, int page, int widthDp, int heightDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_root);
        Intent open = new Intent(c, MainActivity.class);
        v.setOnClickPendingIntent(R.id.widget_root,
                PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        v.removeAllViews(R.id.widget_body);
        v.setViewVisibility(R.id.widget_next, View.GONE);
        v.setViewVisibility(R.id.widget_message, View.GONE);
        if (json == null) {
            message(v, "Open the app once to load your league.");
            return v;
        }
        try {
            JSONObject d = new JSONObject(json);
            Map<String, Bitmap> logos = decode(d.getJSONObject("logos"));
            v.setTextViewText(R.id.widget_title, d.getString("title"));
            v.setTextViewText(R.id.widget_subtitle, d.getString("subtitle") + " · " + d.getString("universe"));
            logo(v, R.id.widget_league_logo, logos, d.getString("leagueLogo"));
            String mode = d.getString("mode");
            int pages = 1;
            if ("playoffs".equals(mode)) pages = playoffs(c, v, d.getJSONArray("games"), logos, page, heightDp);
            else if ("champion".equals(mode)) champion(c, v, d.getJSONObject("champion"), logos);
            else pages = standings(c, v, d.getJSONArray("confs"), logos, page, widthDp, heightDp);
            if (pages > 1) {
                v.setViewVisibility(R.id.widget_next, View.VISIBLE);
                v.setTextViewText(R.id.widget_next, (Math.floorMod(page, pages) + 1) + "/" + pages + "  \u203A");
                Intent next = new Intent(c, GridironWidget.class).setAction(ACTION_NEXT)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                v.setOnClickPendingIntent(R.id.widget_next,
                        PendingIntent.getBroadcast(c, id, next, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
        } catch (JSONException e) {
            message(v, "Open the app to refresh this widget.");
        }
        return v;
    }

    /** Two conferences side by side when there is room, one at a time when narrow. As many teams as fit. */
    private static int standings(Context c, RemoteViews v, JSONArray confs, Map<String, Bitmap> logos,
                                 int page, int widthDp, int heightDp) throws JSONException {
        if (confs.length() == 0) {
            message(v, "No standings yet.");
            return 1;
        }
        int perPage = widthDp >= 250 ? 2 : 1;
        int pages = (confs.length() + perPage - 1) / perPage;
        int first = Math.floorMod(page, pages) * perPage;
        // 74dp = padding, header and conference heading; each team row is 19dp
        int fit = Math.max(1, (heightDp - 74) / 19);
        for (int i = first; i < first + perPage; i++) {
            RemoteViews col = new RemoteViews(c.getPackageName(), R.layout.widget_column);
            if (i >= confs.length()) {
                col.setTextViewText(R.id.widget_conf_name, "");
            } else {
                JSONObject conf = confs.getJSONObject(i);
                JSONArray rows = conf.getJSONArray("rows");
                int shown = Math.min(fit, rows.length());
                col.setTextViewText(R.id.widget_conf_name, conf.getString("name")
                        + (shown < rows.length() ? "  \u00B7  top " + shown : ""));
                for (int r = 0; r < shown; r++) {
                    JSONObject t = rows.getJSONObject(r);
                    RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.widget_row);
                    boolean in = r < conf.getInt("cut");
                    row.setTextViewText(R.id.widget_rank, String.valueOf(r + 1));
                    row.setTextColor(R.id.widget_rank, Color.parseColor(in ? "#4ADE80" : "#7C8AA0"));
                    logo(row, R.id.widget_logo, logos, t.getString("logo"));
                    row.setTextViewText(R.id.widget_abbr, t.getString("abbr"));
                    row.setTextViewText(R.id.widget_record, t.getString("rec"));
                    col.addView(R.id.widget_rows, row);
                }
            }
            v.addView(R.id.widget_body, col);
            if (perPage == 1) break;
        }
        return pages;
    }

    /** The next couple of matchups; more of them when the widget is tall. */
    private static int playoffs(Context c, RemoteViews v, JSONArray games, Map<String, Bitmap> logos,
                                int page, int heightDp) throws JSONException {
        if (games.length() == 0) {
            message(v, "No playoff games waiting.");
            return 1;
        }
        int fit = Math.max(1, (heightDp - 56) / 66);
        int perPage = Math.min(fit, 4);
        int pages = (games.length() + perPage - 1) / perPage;
        int first = Math.floorMod(page, pages) * perPage;
        RemoteViews list = new RemoteViews(c.getPackageName(), R.layout.widget_list);
        for (int i = first; i < Math.min(first + perPage, games.length()); i++) {
            JSONObject g = games.getJSONObject(i);
            RemoteViews card = new RemoteViews(c.getPackageName(), R.layout.widget_matchup);
            JSONObject away = g.getJSONObject("away");
            JSONObject home = g.getJSONObject("home");
            card.setTextViewText(R.id.widget_round, g.getString("label"));
            card.setTextViewText(R.id.widget_at, g.getBoolean("neutral") ? "vs" : "at");
            side(card, away, logos, R.id.widget_away_logo, R.id.widget_away_name, R.id.widget_away_info, R.id.widget_away_bar);
            side(card, home, logos, R.id.widget_home_logo, R.id.widget_home_name, R.id.widget_home_info, R.id.widget_home_bar);
            list.addView(R.id.widget_list, card);
        }
        v.addView(R.id.widget_body, list);
        return pages;
    }

    private static void side(RemoteViews card, JSONObject t, Map<String, Bitmap> logos,
                             int logoId, int nameId, int infoId, int barId) throws JSONException {
        logo(card, logoId, logos, t.getString("logo"));
        card.setTextViewText(nameId, t.getString("abbr"));
        int seed = t.getInt("seed");
        card.setTextViewText(infoId, (seed > 0 ? "#" + seed + " \u00B7 " : "") + t.getString("rec"));
        card.setInt(barId, "setBackgroundColor", Color.parseColor(t.getString("color")));
    }

    private static void champion(Context c, RemoteViews v, JSONObject champ, Map<String, Bitmap> logos)
            throws JSONException {
        RemoteViews view = new RemoteViews(c.getPackageName(), R.layout.widget_champion);
        logo(view, R.id.widget_champ_logo, logos, champ.getString("logo"));
        view.setTextViewText(R.id.widget_champ_line, champ.getString("line"));
        v.addView(R.id.widget_body, view);
    }

    private static void message(RemoteViews v, String text) {
        v.setViewVisibility(R.id.widget_message, View.VISIBLE);
        v.setTextViewText(R.id.widget_message, text);
    }

    private static Map<String, Bitmap> decode(JSONObject logos) throws JSONException {
        Map<String, Bitmap> out = new HashMap<>();
        JSONArray names = logos.names();
        for (int i = 0; names != null && i < names.length(); i++) {
            String key = names.getString(i);
            byte[] png = Base64.decode(logos.getString(key), Base64.DEFAULT);
            Bitmap b = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (b != null) out.put(key, b);
        }
        return out;
    }

    private static void logo(RemoteViews v, int viewId, Map<String, Bitmap> logos, String key) {
        Bitmap b = logos.get(key);
        if (b != null) v.setImageViewBitmap(viewId, b);
    }
}
