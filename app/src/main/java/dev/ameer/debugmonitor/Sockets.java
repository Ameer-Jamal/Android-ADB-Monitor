package dev.ameer.debugmonitor;

import java.net.*;
import java.util.*;

final class Sockets {
    // Linux presents each 32-bit word of /proc/net/tcp{,6} in host byte order.
    static String peer(String line, int port) {
        String[] cols = line.trim().split("\\s+");
        if (port <= 0 || cols.length < 4 || !"01".equals(cols[3]))
            return null;
        try {
            if (Integer.parseInt(cols[1].split(":")[1], 16) != port)
                return null;
            String address = cols[2].split(":")[0];
            if (address.length() != 8 && address.length() != 32)
                return null;
            byte[] bytes = new byte[address.length() / 2];
            for (int i = 0; i < bytes.length; i++) {
                int j = 2 * (i ^ 3);
                bytes[i] = (byte) Integer.parseInt(address.substring(j, j + 2), 16);
            }
            InetAddress ip = InetAddress.getByAddress(bytes);
            return ip.getHostAddress();
        } catch (Exception invalid) {
            return null;
        }
    }
}
