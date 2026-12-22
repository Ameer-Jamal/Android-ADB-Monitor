package dev.ameer.debugmonitor;

public final class SocketsTest {
    public static void main(String[] args) {
        String ipv4 = "0: 0100007F:1F90 0B0200C0:C001 01";
        String ipv6 = "1: 00000000000000000000000000000000:1F90 ";
        assert "192.0.2.11".equals(Sockets.peer(ipv4, 8080));
        assert "192.0.2.11".equals(
            Sockets.peer(ipv6 + "0000000000000000FFFF00000B0200C0:C001 01", 8080));
        assert "0:0:0:0:0:0:0:1".equals(
            Sockets.peer(ipv6 + "00000000000000000000000001000000:C001 01", 8080));
        assert Sockets.peer(ipv4, 8081) == null;
        assert Sockets.peer(ipv4.replace(" 01", " 0A"), 8080) == null;
        assert Sockets.peer(ipv4.replace(" 01", " 06"), 8080) == null;
        assert Sockets.peer("  sl  local_address rem_address st", 8080) == null;
        assert Sockets.peer("0: x:1F90 ? 01", 8080) == null;
        assert Sockets.peer(ipv4, -1) == null;
        System.out.println("Socket tests passed");
    }
}
