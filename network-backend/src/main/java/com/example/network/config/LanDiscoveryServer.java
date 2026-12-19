package com.example.network.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

/**
 * Lắng nghe UDP Broadcast trên cổng 8888 để client trong mạng LAN tự tìm thấy server.
 */
@Slf4j
@Component
public class LanDiscoveryServer {

    public static final int DISCOVERY_PORT = 8888;
    private static final String DISCOVER_MSG = "CHATWAVE_DISCOVER";
    private static final String RESPONSE_PREFIX = "CHATWAVE_SERVER|";

    @Value("${server.port:8080}")
    private int httpPort;

    private volatile boolean running = false;
    private DatagramSocket socket;
    private Thread thread;

    @PostConstruct
    public void start() {
        running = true;
        thread = new Thread(this::listenLoop, "lan-discovery-server");
        thread.setDaemon(true);
        thread.start();
    }

    private void listenLoop() {
        try {
            socket = new DatagramSocket(DISCOVERY_PORT);
            socket.setBroadcast(true);
            log.info("LAN Discovery đang lắng nghe UDP cổng {} (HTTP port: {})", DISCOVERY_PORT, httpPort);

            byte[] buf = new byte[256];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                socket.receive(packet);

                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                if (DISCOVER_MSG.equals(msg)) {
                    byte[] reply = (RESPONSE_PREFIX + httpPort).getBytes(StandardCharsets.UTF_8);
                    DatagramPacket out = new DatagramPacket(reply, reply.length, packet.getAddress(), packet.getPort());
                    socket.send(out);
                    log.debug("Đã phản hồi discovery tới {}:{}", packet.getAddress().getHostAddress(), packet.getPort());
                }
            }
        } catch (SocketException e) {
            if (running) {
                log.warn("Không thể mở UDP cổng {} cho LAN Discovery: {}", DISCOVERY_PORT, e.getMessage());
            }
        } catch (Exception e) {
            if (running) {
                log.error("Lỗi trong LanDiscoveryServer", e);
            }
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        if (thread != null) {
            thread.interrupt();
        }
    }
}