package dev.ameer.debugmonitor;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public final class Main extends Activity {
    static final int BG = 0xff091218, CARD = 0xff12232d, WHITE = 0xffedf5f8, GRAY = 0xffaac0cc,
                     GREEN = 0xff69e7bb, GOLD = 0xffffcd83;
    Monitor m;
    TextView bridge, usb, wifi, cable, address, clients, known, watch, stamp, peers;
    LinearLayout column;
    int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
    GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setLineSpacing(dp(2), 1);
        if (bold)
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    LinearLayout box(int layout) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(layout);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    void gap(LinearLayout v, int d) {
        v.addView(new View(this), 1, dp(d));
    }
    void left(LinearLayout l, View v) {
        l.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
    }
    TextView button(String s, Runnable action) {
        TextView v = text(s, 14, GREEN, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(48));
        v.setMinWidth(dp(78));
        v.setPadding(dp(12), 0, dp(12), 0);
        v.setBackground(round(0xff1a373b, 15));
        v.setOnClickListener(b -> action.run());
        return v;
    }
    LinearLayout card() {
        LinearLayout v = box(1);
        v.setPadding(dp(18), dp(16), dp(18), dp(16));
        v.setBackground(round(CARD, 22));
        gap(column, 12);
        column.addView(v, -1, -2);
        return v;
    }
    void channel(boolean wireless) {
        LinearLayout c = card(), row = box(0);
        left(row, text(wireless ? "Wireless debugging" : "USB debugging", 18, WHITE, true));
        TextView toggle = button("—", () -> change(wireless));
        row.addView(toggle);
        c.addView(row, -1, -2);
        gap(c, 5);
        TextView info = text("", 14, GRAY, false);
        c.addView(info);
        if (wireless) {
            wifi = toggle;
            address = info;
            info.setTextIsSelectable(true);
        } else {
            usb = toggle;
            cable = info;
        }
    }
    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        m = (Monitor) getApplication();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        column = box(1);
        column.setPadding(dp(18), dp(20), dp(18), dp(32));
        scroll.addView(column, -1, -2);
        setContentView(scroll);
        LinearLayout top = box(0);
        left(top, text("Debug Monitor", 26, WHITE, true));
        top.addView(button("Refresh", m::connect));
        column.addView(top, -1, -2);
        gap(column, 10);
        bridge = button("", this::access);
        column.addView(bridge, -1, -2);
        channel(false);
        channel(true);
        LinearLayout c = card();
        c.addView(text("Connected now", 18, WHITE, true));
        gap(c, 10);
        clients = text("", 15, GREEN, true);
        c.addView(clients);
        gap(c, 6);
        peers = text("", 14, GRAY, false);
        peers.setTextIsSelectable(true);
        c.addView(peers);
        gap(c, 17);
        c.addView(text("Paired devices", 16, WHITE, true));
        gap(c, 6);
        known = text("", 14, GRAY, false);
        c.addView(known);
        gap(column, 15);
        watch = button("", this::toggleWatch);
        column.addView(watch, -1, -2);
        gap(column, 8);
        stamp = text("", 12, GRAY, false);
        stamp.setGravity(Gravity.CENTER);
        column.addView(stamp, -1, -2);
        gap(column, 12);
        column.addView(button("Developer options", () -> {
            try {
                startActivity(
                    new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            } catch (Exception e) {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
            }
        }), -1, -2);
    }
    @Override
    protected void onStart() {
        super.onStart();
        m.screen = this;
        render();
        m.connect();
    }
    @Override
    protected void onStop() {
        if (m.screen == this) {
            m.screen = null;
            m.queued = 0;
        }
        super.onStop();
    }
    void access() {
        try {
            if (!Shizuku.pingBinder()) {
                Intent i =
                    getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
                if (i != null)
                    startActivity(i);
                else
                    Toast.makeText(this, "Install and start Shizuku first", Toast.LENGTH_LONG)
                        .show();
            } else if (!m.allowed())
                Shizuku.requestPermission(8);
            else
                m.connect();
        } catch (Exception unavailable) {
            m.offline("Reconnect Shizuku");
        }
    }
    void change(boolean wireless) {
        if (m.data == null) {
            access();
            return;
        }
        String key = wireless ? "wifi" : "usb";
        int old = m.data.optInt(key, -1);
        if (old < 0)
            return;
        String verb = old == 1 ? "Turn off" : "Turn on";
        new AlertDialog.Builder(this)
            .setTitle(verb + (wireless ? " wireless" : " USB") + " debugging?")
            .setMessage(old == 1 ? "Active debugging connections on this transport may drop. "
                                   + "Shizuku may need restarting."
                    : wireless   ? "Only use wireless debugging on a trusted network. Android may "
                                   + "ask you to approve Wi-Fi access."
                               : "Authorized computers can debug this phone when connected by USB.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton(verb,
                (d, w) -> {
                    if (m.data != null && m.data.optInt(key, -1) == old)
                        m.read(wireless ? (old == 1 ? Bridge.WIFI_OFF : Bridge.WIFI_ON)
                                        : (old == 1 ? Bridge.USB_OFF : Bridge.USB_ON));
                })
            .show();
    }
    void toggleWatch() {
        Intent i = new Intent(this, Watch.class);
        if (m.service != null) {
            stopService(i);
            return;
        }
        if (m.data == null) {
            access();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
            return;
        }
        startForegroundService(i);
    }
    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] result) {
        super.onRequestPermissionsResult(code, names, result);
        if (code == 2 && result.length > 0 && result[0] == 0 && m.service == null)
            toggleWatch();
    }
    void badge(TextView t, String key) {
        String s = m.flag(key);
        t.setText(s);
        boolean on = s.equals("On");
        t.setTextColor(on ? BG : GRAY);
        t.setBackground(round(on ? GREEN : 0xff243741, 15));
        t.setEnabled(!s.equals("Unknown"));
        t.setContentDescription((key.equals("wifi") ? "Wireless" : "USB") + " debugging " + s);
    }
    void render() {
        bridge.setText(m.data == null ? m.state + "  ›" : "●   Shizuku connected");
        bridge.setTextColor(m.data == null ? GOLD : GREEN);
        badge(usb, "usb");
        badge(wifi, "wifi");
        watch.setText(m.service == null ? "Start connection alerts" : "Stop connection alerts");
        JSONObject d = m.data;
        if (d == null) {
            cable.setText("Awaiting access");
            address.setText("Awaiting access");
            clients.setText("Status unavailable");
            known.setText("Unknown");
            peers.setText("Grant Shizuku access to check this phone.");
            stamp.setText("Monitoring requires Shizuku");
            return;
        }
        int port = d.optInt("port", -1), legacy = d.optInt("legacy", -1);
        int physical = d.optInt("cable", -1);
        cable.setText(physical == 0 ? "No USB data link"
                : physical == 1     ? "Cable attached · USB not configured"
                : physical == 2     ? "USB configured · Computer identity unavailable"
                                    : "USB link unknown");
        String endpoint = port > 0
            ? d.optString("local", "Wi-Fi port ") + (d.has("local") ? ":" : "") + port
            : d.optInt("wifi") == 0 ? "Wireless debugging is off"
                                    : "No listening port reported";
        address.setText(endpoint + (legacy > 0 ? "\nLegacy TCP port " + legacy : ""));
        JSONArray paired = d.optJSONArray("paired"), ips = d.optJSONArray("peers");
        StringBuilder live = new StringBuilder(), saved = new StringBuilder(),
                      links = new StringBuilder();
        if (paired != null)
            for (int i = 0; i < paired.length(); i++) {
                JSONObject item = paired.optJSONObject(i);
                String name = item.optString("name");
                boolean active = item.optBoolean("active");
                if (active)
                    live.append(name).append("\n");
                saved.append(active ? "●   " : "○   ")
                    .append(name)
                    .append(active ? "  ·  Active" : "")
                    .append("\n");
            }
        clients.setText(live.length() > 0 ? live.toString().trim()
                : paired == null          ? "Wi-Fi clients unknown"
                                          : "No active paired Wi-Fi clients");
        known.setText(paired == null  ? "Pairing list unavailable"
                : saved.length() == 0 ? "None paired"
                                      : saved.toString().trim());
        if (ips != null)
            for (int i = 0; i < ips.length(); i++) {
                String ip = ips.optString(i);
                links.append(ip);
                if (ip.equals(d.optString("local")) || ip.startsWith("127.")
                    || ip.equals("0:0:0:0:0:0:0:1"))
                    links.append("  ·  This phone");
                links.append("\n");
            }
        if (links.length() > 0)
            peers.setText("ADB socket addresses\n" + links.toString().trim()
                + "\nAddresses may include unauthenticated sockets.");
        else
            peers.setText(port <= 0 && legacy <= 0 ? "No ADB network port reported"
                    : d.optBoolean("complete")     ? "No established ADB sockets"
                                                   : "Socket details unavailable");
        stamp.setText("Checked " + android.text.format.DateFormat.format("HH:mm:ss", m.checked)
            + (m.service == null ? "  ·  Alerts off" : "  ·  Alerts on"));
    }
}
