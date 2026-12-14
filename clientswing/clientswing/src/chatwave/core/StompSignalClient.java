package chatwave.core;

import javax.swing.SwingUtilities;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Kết nối WebSocket STOMP tới /ws chỉ để nhận TÍN HIỆU "có tin mới" (không phân tích nội dung tin).
 * Khi mất kết nối, tự động kết nối lại với backoff tăng dần và nhường việc làm mới cho polling.
 */
public class StompSignalClient {

    public interface SignalListener {
        void onSignal();
    }

    public interface ConnectionListener {
        void onConnectionChanged(boolean connected);
    }

    static final class StompFrame {
        final String command;
        final Map<String, String> headers;
        final String body;

        StompFrame(String command, Map<String, String> headers, String body) {
            this.command = command;
            this.headers = headers;
            this.body = body;
        }
    }

    private final String wsUrl;
    private final String host;
    private final String token;
    private final String username;
    private final SignalListener signalListener;
    private final ConnectionListener connectionListener;

    private final HttpClient httpClient;
    private final Random random = new Random();
    private final Set<Long> desiredRooms = new HashSet<Long>();
    private final Set<Long> subscribedRooms = new HashSet<Long>();

    private ScheduledExecutorService scheduler;
    private volatile WebSocket webSocket;
    private volatile boolean running = false;
    private volatile boolean connected = false;
    private volatile boolean authFailed = false;
    private int retryDelayMs = 1000;

    private ScheduledFuture<?> pingTask;
    private ScheduledFuture<?> reconnectTask;
    private ScheduledFuture<?> debounceTask;

    public StompSignalClient(String baseUrl, String token, String username,
                             SignalListener signalListener,
                             ConnectionListener connectionListener) {
        this.wsUrl = buildWsUrl(baseUrl);
        String h = URI.create(this.wsUrl).getHost();
        this.host = (h != null && !h.isEmpty()) ? h : "localhost";
        this.token = token;
        this.username = username == null ? "" : username;
        this.signalListener = signalListener;
        this.connectionListener = connectionListener;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public static String buildWsUrl(String baseUrl) {
        String b = baseUrl == null ? "" : baseUrl.trim();
        while (b.endsWith("/")) {
            b = b.substring(0, b.length() - 1);
        }
        if (b.startsWith("https://")) {
            b = "wss://" + b.substring(8);
        } else if (b.startsWith("http://")) {
            b = "ws://" + b.substring(7);
        } else if (!b.startsWith("ws://") && !b.startsWith("wss://")) {
            b = "ws://" + b;
        }
        return b + "/ws";
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        if (token == null || token.trim().isEmpty()) {
            log("Không thể khởi động STOMP vì thiếu token JWT.");
            return;
        }
        running = true;
        authFailed = false;
        retryDelayMs = 1000;
        scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "chatwave-stomp");
                t.setDaemon(true);
                return t;
            }
        });
        connect();
    }

    public synchronized void stop() {
        running = false;
        cancelTask(pingTask);
        cancelTask(reconnectTask);
        cancelTask(debounceTask);
        pingTask = null;
        reconnectTask = null;
        debounceTask = null;

        WebSocket ws = this.webSocket;
        this.webSocket = null;
        if (ws != null) {
            try {
                ws.sendText("DISCONNECT\n\n\0", true);
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "Đăng xuất");
            } catch (Exception ignore) {
                // bỏ qua lỗi khi đang đóng
            }
        }
        setConnected(false);
        subscribedRooms.clear();

        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
        log("Đã đóng kết nối STOMP.");
    }

    public boolean isConnected() {
        return connected;
    }

    public synchronized void syncRooms(Collection<Long> roomIds) {
        desiredRooms.clear();
        if (roomIds != null) {
            desiredRooms.addAll(roomIds);
        }
        if (!connected || webSocket == null) {
            return;
        }

        // Hủy đăng ký các phòng không còn tham gia
        List<Long> toRemove = new ArrayList<Long>();
        for (Long id : subscribedRooms) {
            if (!desiredRooms.contains(id)) {
                toRemove.add(id);
            }
        }
        for (Long id : toRemove) {
            sendFrame("UNSUBSCRIBE\nid:sub-room-" + id + "\n\n\0");
            subscribedRooms.remove(id);
        }

        // Đăng ký các phòng mới
        for (Long id : desiredRooms) {
            if (!subscribedRooms.contains(id)) {
                sendFrame("SUBSCRIBE\nid:sub-room-" + id + "\ndestination:/topic/room." + id + "\n\n\0");
                subscribedRooms.add(id);
            }
        }
    }

    private synchronized void connect() {
        if (!running || authFailed) {
            return;
        }
        log("Đang kết nối WebSocket STOMP tới " + wsUrl);
        try {
            httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create(wsUrl), new Listener())
                    .whenComplete((ws, err) -> {
                        if (err != null) {
                            log("Kết nối STOMP thất bại: " + err.getMessage());
                            handleDisconnect();
                        }
                    });
        } catch (Exception e) {
            log("Lỗi khởi tạo kết nối STOMP: " + e.getMessage());
            handleDisconnect();
        }
    }

    private synchronized void onWsOpen(WebSocket ws) {
        if (!running) {
            try { ws.sendClose(WebSocket.NORMAL_CLOSURE, "Đã dừng"); } catch (Exception ignore) {}
            return;
        }
        this.webSocket = ws;
        String connectFrame = "CONNECT\n"
                + "accept-version:1.2\n"
                + "host:" + host + "\n"
                + "heart-beat:0,0\n"
                + "Authorization:Bearer " + token + "\n\n\0";
        ws.sendText(connectFrame, true);
        ws.request(1);
    }

    private synchronized void handleFrame(StompFrame f) {
        if (!running) {
            return;
        }
        if ("CONNECTED".equals(f.command)) {
            log("Đã kết nối STOMP thành công.");
            retryDelayMs = 1000;
            subscribedRooms.clear();
            setConnected(true);

            // Đăng ký kênh tin nhắn riêng của chính mình
            if (!username.isEmpty()) {
                sendFrame("SUBSCRIBE\nid:sub-direct\ndestination:/topic/direct." + username + "\n\n\0");
            }
            // Đăng ký các phòng hiện có
            syncRooms(new ArrayList<Long>(desiredRooms));
            startPingLoop();
        } else if ("MESSAGE".equals(f.command)) {
            triggerSignalDebounced();
        } else if ("ERROR".equals(f.command)) {
            String msg = f.headers.getOrDefault("message", "");
            if (msg.isEmpty() && f.body != null) {
                msg = f.body;
            }
            log("Nhận frame ERROR từ STOMP: " + msg);
            if (isAuthFailure(msg)) {
                authFailed = true;
                log("Dừng thử kết nối lại STOMP do lỗi xác thực token (chuyển sang polling dự phòng).");
                stop();
            } else {
                handleDisconnect();
            }
        }
    }

    private void triggerSignalDebounced() {
        if (!running || signalListener == null || scheduler == null) {
            return;
        }
        synchronized (this) {
            cancelTask(debounceTask);
            debounceTask = scheduler.schedule(new Runnable() {
                public void run() {
                    if (!running) {
                        return;
                    }
                    SwingUtilities.invokeLater(new Runnable() {
                        public void run() {
                            if (running && signalListener != null) {
                                signalListener.onSignal();
                            }
                        }
                    });
                }
            }, 150, TimeUnit.MILLISECONDS);
        }
    }

    private synchronized void startPingLoop() {
        cancelTask(pingTask);
        if (scheduler == null || !running) {
            return;
        }
        pingTask = scheduler.scheduleAtFixedRate(new Runnable() {
            public void run() {
                WebSocket ws = webSocket;
                if (running && connected && ws != null) {
                    try {
                        ws.sendPing(ByteBuffer.wrap("ping".getBytes(StandardCharsets.UTF_8)));
                    } catch (Exception e) {
                        log("Lỗi gửi WebSocket ping: " + e.getMessage());
                    }
                }
            }
        }, 25, 25, TimeUnit.SECONDS);
    }

    private synchronized void handleDisconnect() {
        cancelTask(pingTask);
        pingTask = null;
        webSocket = null;
        subscribedRooms.clear();
        setConnected(false);

        if (!running || authFailed || scheduler == null) {
            return;
        }
        if (reconnectTask != null && !reconnectTask.isDone()) {
            return;
        }
        int jitter = random.nextInt(400);
        int delay = Math.min(retryDelayMs, 30000) + jitter;
        retryDelayMs = Math.min(retryDelayMs * 2, 30000);
        log("Mất kết nối STOMP. Sẽ thử kết nối lại sau " + delay + "ms...");
        reconnectTask = scheduler.schedule(new Runnable() {
            public void run() {
                connect();
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private void sendFrame(String frame) {
        WebSocket ws = this.webSocket;
        if (ws != null) {
            try {
                ws.sendText(frame, true);
            } catch (Exception e) {
                log("Lỗi gửi frame STOMP: " + e.getMessage());
            }
        }
    }

    private void setConnected(final boolean state) {
        if (this.connected == state) {
            return;
        }
        this.connected = state;
        if (connectionListener != null) {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    connectionListener.onConnectionChanged(state);
                }
            });
        }
    }

    private static boolean isAuthFailure(String msg) {
        if (msg == null) {
            return false;
        }
        String lower = msg.toLowerCase();
        return lower.contains("token") || lower.contains("thiếu token")
                || lower.contains("hết hạn") || lower.contains("401") || lower.contains("403");
    }

    private static void cancelTask(ScheduledFuture<?> task) {
        if (task != null) {
            task.cancel(false);
        }
    }

    private static void log(String msg) {
        System.out.println("[STOMP] " + msg);
    }

    /**
     * Tách toàn bộ frame hoàn chỉnh (kết thúc bằng '\0') khỏi buffer,
     * bỏ qua các đoạn heartbeat chỉ gồm '\r' hoặc '\n'. Phần chưa đủ '\0' được giữ lại trong buffer.
     */
    static List<StompFrame> drainFrames(StringBuilder buffer) {
        List<StompFrame> frames = new ArrayList<StompFrame>();
        int start = 0;
        int nulIdx;
        while ((nulIdx = buffer.indexOf("\0", start)) >= 0) {
            String raw = buffer.substring(start, nulIdx);
            start = nulIdx + 1;
            StompFrame parsed = parseSingleFrame(raw);
            if (parsed != null) {
                frames.add(parsed);
            }
        }
        if (start > 0) {
            buffer.delete(0, start);
        }
        // Nếu phần còn lại chỉ là ký tự xuống dòng heartbeat, dọn bớt cho gọn bộ nhớ
        if (buffer.length() > 0 && buffer.toString().trim().isEmpty()) {
            buffer.setLength(0);
        }
        return frames;
    }

    private static StompFrame parseSingleFrame(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null; // heartbeat (\n hoặc \r\n)
        }
        String normalized = raw.replace("\r\n", "\n");
        String[] lines = normalized.split("\n", -1);
        int idx = 0;
        while (idx < lines.length && lines[idx].isEmpty()) {
            idx++;
        }
        if (idx >= lines.length) {
            return null;
        }
        String command = lines[idx++].trim();
        Map<String, String> headers = new HashMap<String, String>();
        while (idx < lines.length && !lines[idx].isEmpty()) {
            String line = lines[idx++];
            int colon = line.indexOf(':');
            if (colon > 0) {
                headers.put(line.substring(0, colon).trim(), line.substring(colon + 1).trim());
            }
        }
        StringBuilder body = new StringBuilder();
        if (idx < lines.length && lines[idx].isEmpty()) {
            idx++;
        }
        for (int i = idx; i < lines.length; i++) {
            if (i > idx) {
                body.append('\n');
            }
            body.append(lines[i]);
        }
        return new StompFrame(command, headers, body.toString());
    }

    private final class Listener implements WebSocket.Listener {
        private final StringBuilder textBuffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            onWsOpen(webSocket);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            textBuffer.append(data);
            if (last) {
                List<StompFrame> frames = drainFrames(textBuffer);
                for (StompFrame frame : frames) {
                    handleFrame(frame);
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            log("Kết nối WebSocket đã đóng (" + statusCode + "): " + reason);
            handleDisconnect();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            log("Lỗi WebSocket: " + (error != null ? error.getMessage() : "không rõ"));
            handleDisconnect();
        }
    }
}
