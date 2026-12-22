package dev.ameer.debugmonitor;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.concurrent.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public final class Monitor extends Application implements ServiceConnection {
    final Handler main = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final Runnable refresh = () -> read(Bridge.READ);
    Shizuku.UserServiceArgs args;
    IBinder binder;
    Main screen;
    Watch service;
    JSONObject data;
    String state = "Waiting for Shizuku";
    boolean busy, binding, once;
    int queued;
    int generation;
    long checked;
    @Override
    public void onCreate() {
        super.onCreate();
        args = new Shizuku.UserServiceArgs(new ComponentName(this, Bridge.class))
                   .daemon(false)
                   .processNameSuffix("status")
                   .version(1);
        Shizuku.addBinderReceivedListenerSticky(() -> main.post(this::connect));
        Shizuku.addBinderDeadListener(() -> main.post(() -> offline("Shizuku stopped")));
        Shizuku.addRequestPermissionResultListener((code, result) -> main.post(this::connect));
    }
    boolean allowed() {
        try {
            return Shizuku.pingBinder()
                && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException ex) {
            return false;
        }
    }
    void offline(String reason) {
        generation++;
        queued = 0;
        binding = false;
        binder = null;
        busy = false;
        data = null;
        state = reason;
        main.removeCallbacks(refresh);
        publish();
    }
    void connect() {
        if (screen == null && service == null && !once)
            return;
        if (!Shizuku.pingBinder()) {
            offline("Start Shizuku");
            return;
        }
        if (!allowed()) {
            offline("Allow Shizuku access");
            return;
        }
        if (binder != null && binder.isBinderAlive()) {
            read(Bridge.READ);
            return;
        }
        if (binding)
            return;
        binding = true;
        state = "Connecting…";
        publish();
        try {
            Shizuku.bindUserService(args, this);
            main.postDelayed(() -> {
                if (binding)
                    offline("Connection timed out");
            }, 10000);
        } catch (RuntimeException e) {
            offline("Cannot start Shizuku service");
        }
    }
    @Override
    public void onServiceConnected(ComponentName n, IBinder b) {
        binding = false;
        binder = b;
        generation++;
        busy = false;
        read(Bridge.READ);
    }
    @Override
    public void onServiceDisconnected(ComponentName n) {
        offline("Shizuku disconnected");
    }
    void read(int op) {
        main.removeCallbacks(refresh);
        if (busy) {
            if (op != Bridge.READ)
                queued = op;
            return;
        }
        if (screen == null && service == null && !once && op == Bridge.READ)
            return;
        if (binder == null || !allowed()) {
            offline("Reconnect Shizuku");
            return;
        }
        busy = true;
        int token = generation;
        IBinder peer = binder;
        io.execute(() -> {
            Parcel in = Parcel.obtain(), out = Parcel.obtain();
            try {
                in.writeInterfaceToken(Bridge.ID);
                if (!peer.transact(op, in, out, 0))
                    throw new RemoteException();
                out.readException();
                JSONObject sample = new JSONObject(out.readString());
                main.post(() -> {
                    if (token != generation)
                        return;
                    busy = false;
                    data = sample;
                    checked = System.currentTimeMillis();
                    state = "Shizuku connected";
                    once = false;
                    publish();
                    if (queued != 0) {
                        int request = queued;
                        queued = 0;
                        if (screen != null) {
                            read(request);
                            return;
                        }
                    }
                    if (op != Bridge.READ && screen != null) {
                        String key = op <= Bridge.USB_ON ? "usb" : "wifi";
                        int target = (op == Bridge.USB_ON || op == Bridge.WIFI_ON) ? 1 : 0;
                        if (data.optInt(key, -1) != target)
                            android.widget.Toast
                                .makeText(this, "Change not confirmed. Check Developer options.",
                                    android.widget.Toast.LENGTH_LONG)
                                .show();
                    }
                    if (screen != null || service != null)
                        main.postDelayed(refresh,
                            op != Bridge.READ    ? 900
                                : screen != null ? 3500
                                                 : 10000);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (token == generation)
                        offline("Status unavailable");
                });
            } finally {
                out.recycle();
                in.recycle();
            }
        });
    }
    void publish() {
        if (screen != null)
            screen.render();
        if (service != null)
            service.update();
        Widget.draw(this);
    }
    String flag(String key) {
        int v = data == null ? -1 : data.optInt(key, -1);
        return v == 1 ? "On" : v == 0 ? "Off" : "Unknown";
    }
    String summary() {
        return data == null ? state : "USB " + flag("usb") + "    ·    Wi-Fi " + flag("wifi");
    }
    String detail() {
        if (data == null)
            return "Open to check access";
        JSONArray paired = data.optJSONArray("paired");
        int count = 0;
        if (paired != null)
            for (int i = 0; i < paired.length(); i++)
                if (paired.optJSONObject(i).optBoolean("active"))
                    count++;
        String active = paired == null ? "Wi-Fi clients unknown"
                                       : count + " Wi-Fi client" + (count == 1 ? "" : "s");
        if (count == 0 && data.optJSONArray("peers") != null
            && data.optJSONArray("peers").length() > 0)
            active = "ADB socket active";
        int cable = data.optInt("cable", -1);
        return active + "  ·  "
            + (cable < 0         ? "Cable unknown"
                    : cable == 0 ? "USB unplugged"
                                 : "USB attached");
    }
    PendingIntent pending() {
        return PendingIntent.getActivity(this, 0, new Intent(this, Main.class),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
