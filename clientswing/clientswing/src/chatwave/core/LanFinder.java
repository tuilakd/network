package chatwave.core;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

/**
 * Tự động tìm server ChatWave trong cùng mạng LAN qua UDP Broadcast (cổng 8888).
 */
public final class LanFinder {

    public static final int DISCOVERY_PORT = 8888;
    private static final String DISCOVER_MSG = "CHATWAVE_DISCOVER";
    private static final String RESPONSE_PREFIX = "CHATWAVE_SERVER|";

    private LanFinder() {}

    /**
     * Tìm URL server LAN. Trả về null nếu không tìm thấy.
     */
    public static String discover(int timeoutMs) {
        // 1. Ưu tiên kiểm tra chính máy hiện tại (localhost:8080)
        if (isPortOpen("127.0.0.1", 8080, 300)) {
            return "http://localhost:8080";
        }

        // 2. Gửi UDP Broadcast ra toàn mạng LAN
        DatagramSocket socket = null;
        try {
            socket = new DatagramSocket();
            socket.setBroadcast(true);
            socket.setSoTimeout(Math.max(400, timeoutMs));

            byte[] sendData = DISCOVER_MSG.getBytes(StandardCharsets.UTF_8);

            // Gửi tới địa chỉ broadcast chung 255.255.255.255
            trySend(socket, sendData, InetAddress.getByName("255.255.255.255"));

            // Gửi thêm tới broadcast riêng của từng card mạng đang bật (tránh sót trên Wi-Fi / Hotspot)
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (ni.isLoopback() || !ni.isUp()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress broadcast = ia.getBroadcast();
                    if (broadcast != null) {
                        trySend(socket, sendData, broadcast);
                    }
                }
            }

            // Chờ gói tin phản hồi từ server
            byte[] recvBuf = new byte[256];
            DatagramPacket recvPacket = new DatagramPacket(recvBuf, recvBuf.length);
            socket.receive(recvPacket);

            String reply = new String(recvPacket.getData(), 0, recvPacket.getLength(), StandardCharsets.UTF_8).trim();
            if (reply.startsWith(RESPONSE_PREFIX)) {
                String portStr = reply.substring(RESPONSE_PREFIX.length()).trim();
                int port = Integer.parseInt(portStr);
                String ip = recvPacket.getAddress().getHostAddress();
                return "http://" + ip + ":" + port;
            }
        } catch (Exception ignored) {
            // Hết thời gian chờ hoặc không có server LAN phản hồi
        } finally {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        }
        return null;
    }

    private static void trySend(DatagramSocket socket, byte[] data, InetAddress addr) {
        try {
            socket.send(new DatagramPacket(data, data.length, addr, DISCOVERY_PORT));
        } catch (Exception ignored) {}
    }

    private static boolean isPortOpen(String host, int port, int timeoutMs) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}