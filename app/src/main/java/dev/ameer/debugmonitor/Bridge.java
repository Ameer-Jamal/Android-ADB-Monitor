package dev.ameer.debugmonitor;

import android.os.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;
import org.json.*;

// Only these fixed operations cross the app-private Binder. No arbitrary shell input.
public final class Bridge extends Binder {
    static final String ID = "dev.ameer.debugmonitor.Bridge";
    static final int READ = 1, USB_OFF = 2, USB_ON = 3, WIFI_OFF = 4, WIFI_ON = 5;
    public Bridge() {
        attachInterface(null, ID);
    }
    @Override
    protected boolean onTransact(int code, Parcel in, Parcel out, int flags)
        throws RemoteException {
        if (code == 16777115) {
            System.exit(0);
            return true;
        }
        if (code < READ || code > WIFI_ON)
            return super.onTransact(code, in, out, flags);
        in.enforceInterface(ID);
        try {
            if (code != READ) {
                String key = code <= USB_ON ? "adb_enabled" : "adb_wifi_enabled";
                String value = code == USB_ON || code == WIFI_ON ? "1" : "0";
                run("/system/bin/cmd", "settings", "put", "global", key, value);
            }
            String result = sample().toString();
            out.writeNoException();
            out.writeString(result);
        } catch (Exception e) {
            out.writeException(new IllegalStateException("Status unavailable"));
        }
        return true;
    }

    private static String run(String... args) throws IOException {
        java.lang.Process p = new ProcessBuilder(args).redirectErrorStream(true).start();
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String s;
            while ((s = r.readLine()) != null)
                if (b.length() < 262144)
                    b.append(s).append('\n');
        } finally {
            p.destroy();
        }
        return b.toString().trim();
    }
    private static int flag(String key) {
        try {
            String s = run("/system/bin/cmd", "settings", "get", "global", key);
            return s.equals("1") ? 1 : s.equals("0") ? 0 : -1;
        } catch (Exception unavailable) {
            return -1;
        }
    }
    private static int usbState() {
        try {
            String s = run("/system/bin/dumpsys", "-t", "2", "usb");
            boolean attached = false;
            for (String line : s.split("\n")) {
                switch (line.trim()) {
                    case "connected=false":
                        return 0;
                    case "connected=true":
                        attached = true;
                        break;
                    case "configured=true":
                        return attached ? 2 : -1;
                    case "configured=false":
                        return attached ? 1 : -1;
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }
    private static void paired(JSONObject data) throws Exception {
        Object binder = Class.forName("android.os.ServiceManager")
                            .getMethod("getService", String.class)
                            .invoke(null, "adb");
        Class<?> api = Class.forName("android.debug.IAdbManager");
        Object service = Class.forName("android.debug.IAdbManager$Stub")
                             .getMethod("asInterface", IBinder.class)
                             .invoke(null, binder);
        try {
            data.put("port", (int) api.getMethod("getAdbWirelessPort").invoke(service));
        } catch (Exception ignored) {
        }
        Object entries = api.getMethod("getPairedDevices").invoke(service);
        if (entries instanceof Map)entries=((Map<?,?>)entries).values().toArray();
        JSONArray devices = new JSONArray();
        for (int i = 0; i < Array.getLength(entries); i++) {
            Object d = Array.get(entries, i);
            try {
                d = d.getClass().getField("device").get(d);
            } catch (NoSuchFieldException older) {
            }
            if (d == null)
                continue;
            String name = String.valueOf(d.getClass().getField("name").get(d))
                              .replaceAll("[\\p{Cntrl}\\p{Cf}]", "")
                              .trim();
            boolean active = d.getClass().getField("connected").getBoolean(d);
            devices.put(new JSONObject()
                    .put("name",
                        name.isEmpty() ? "Unnamed device"
                                       : name.substring(0, Math.min(name.length(), 80)))
                    .put("active", active));
        }
        data.put("paired", devices);
    }
    static JSONObject sample() throws Exception {
        JSONObject data = new JSONObject()
                              .put("usb", flag("adb_enabled"))
                              .put("wifi", flag("adb_wifi_enabled"))
                              .put("cable", usbState());
        try {
            paired(data);
        } catch (Exception ignored) {
        }
        int port = data.optInt("port", -1), legacy = -1;
        try {
            legacy = Integer.parseInt(run("/system/bin/getprop", "service.adb.tcp.port"));
        } catch (Exception ignored) {
        }
        data.put("legacy", legacy);
        try {
            for (NetworkInterface it : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!it.getName().startsWith("wlan") || !it.isUp())
                    continue;
                for (InetAddress ip : Collections.list(it.getInetAddresses()))
                    if (ip instanceof Inet4Address)
                        data.put("local", ip.getHostAddress());
            }
        } catch (Exception ignored) {
        }
        if (port > 0 || legacy > 0) {
            Set<String> peers = new TreeSet<>();
            boolean complete = true;
            for (String file : new String[] {"/proc/net/tcp", "/proc/net/tcp6"}) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String ip = Sockets.peer(line, port);
                        if (ip != null)
                            peers.add(ip);
                        if (legacy > 0 && legacy != port) {
                            ip = Sockets.peer(line, legacy);
                            if (ip != null)
                                peers.add(ip + " (legacy)");
                        }
                    }
                } catch (IOException inaccessible) {
                    complete = false;
                }
            }
            data.put("peers", new JSONArray(peers)).put("complete", complete);
        }
        return data;
    }
}
