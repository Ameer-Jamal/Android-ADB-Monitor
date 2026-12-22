package dev.ameer.debugmonitor;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public final class Widget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        Monitor m = (Monitor) c.getApplicationContext();
        m.once = true;
        draw(m);
        m.connect();
    }
    static void draw(Monitor m) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(m);
        ComponentName name = new ComponentName(m, Widget.class);
        if (mgr.getAppWidgetIds(name).length == 0)
            return;
        RemoteViews v = new RemoteViews(m.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.summary, m.summary());
        v.setTextViewText(R.id.detail, m.detail());
        v.setTextViewText(R.id.time,
            m.data == null
                ? "Tap to open"
                : "Checked " + android.text.format.DateFormat.format("MMM d, HH:mm", m.checked)
                    + "  ·  Tap to open");
        v.setOnClickPendingIntent(R.id.card, m.pending());
        mgr.updateAppWidget(name, v);
    }
}
