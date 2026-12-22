package dev.ameer.debugmonitor;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import org.json.*;

public final class Watch extends Service {
    Monitor m;
    NotificationManager nm;
    Set<String> previous;
    String last;
    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
    @Override
    public void onCreate() {
        super.onCreate();
        m = (Monitor) getApplication();
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(
            new NotificationChannel("watch", "Monitor status", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(
            new NotificationChannel("new", "New connections", NotificationManager.IMPORTANCE_HIGH));
        m.service = this;
        startForeground(1, status());
        m.connect();
        m.publish();
    }
    Notification.Builder base(String channel) {
        return new Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.status)
            .setContentIntent(m.pending())
            .setVisibility(Notification.VISIBILITY_SECRET);
    }
    Notification status() {
        PendingIntent stop = PendingIntent.getService(
            this, 1, new Intent(this, Watch.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        return base("watch")
            .setContentTitle(m.summary())
            .setContentText(m.detail())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null, "Stop", stop).build())
            .build();
    }
    void update() {
        String label = m.summary() + m.detail();
        if (!label.equals(last)) {
            last = label;
            nm.notify(1, status());
        }
        if (m.data == null) {
            previous = null;
            return;
        }
        Set<String> now = new TreeSet<>();
        JSONArray devices = m.data.optJSONArray("paired"), peers = m.data.optJSONArray("peers");
        if (devices != null)
            for (int i = 0; i < devices.length(); i++) {
                JSONObject d = devices.optJSONObject(i);
                if (d.optBoolean("active"))
                    now.add("Wi-Fi ADB · " + d.optString("name"));
            }
        if (peers != null)
            for (int i = 0; i < peers.length(); i++) now.add("ADB socket · " + peers.optString(i));
        if (m.data.optInt("cable") == 2 && m.data.optInt("usb") == 1)
            now.add("USB configured with debugging on");
        if (previous != null) {
            Set<String> added = new TreeSet<>(now);
            added.removeAll(previous);
            if (!added.isEmpty()) {
                String text = String.join("\n", added);
                nm.notify(2,
                    base("new")
                        .setContentTitle("New debugging activity")
                        .setContentText(text)
                        .setStyle(new Notification.BigTextStyle().bigText(text))
                        .setAutoCancel(true)
                        .build());
            }
        }
        previous = now;
    }
    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "stop".equals(i.getAction()))
            stopSelf();
        return START_NOT_STICKY;
    }
    @Override
    public void onDestroy() {
        m.service = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        m.publish();
        super.onDestroy();
    }
}
