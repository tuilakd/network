package chatwave.core;

import chatwave.core.StompSignalClient.StompFrame;
import java.util.List;

/**
 * Kiểm thử độc lập bộ tách frame STOMP (ghép mảnh, nhiều frame trong một đoạn, heartbeat, đổi URL).
 */
public class StompSignalClientTest {
    public static void main(String[] args) {
        // 1. Đổi http/https sang ws/wss
        assertEq("ws://localhost:8080/ws", StompSignalClient.buildWsUrl("http://localhost:8080/"));
        assertEq("wss://chat.example.com/ws", StompSignalClient.buildWsUrl("https://chat.example.com"));

        // 2. Heartbeat thuần (\n, \r\n) bị bỏ qua
        StringBuilder buf = new StringBuilder("\n\r\n");
        List<StompFrame> f0 = StompSignalClient.drainFrames(buf);
        assertEq(0, f0.size());
        assertEq(0, buf.length());

        // 3. Ghép mảnh (chưa có \0 thì giữ nguyên trong buffer, có \0 mới tách)
        buf.append("MESS");
        assertEq(0, StompSignalClient.drainFrames(buf).size());
        buf.append("AGE\ndestination:/topic/room.1\n\n{\"id\":10}\0");
        List<StompFrame> f1 = StompSignalClient.drainFrames(buf);
        assertEq(1, f1.size());
        assertEq("MESSAGE", f1.get(0).command);
        assertEq("/topic/room.1", f1.get(0).headers.get("destination"));
        assertEq("{\"id\":10}", f1.get(0).body);
        assertEq(0, buf.length());

        // 4. Nhiều frame + heartbeat trong cùng một đoạn
        buf.append("\nCONNECTED\nversion:1.2\n\n\0\nMESSAGE\ndestination:/topic/direct.an\n\nhi\0");
        List<StompFrame> f2 = StompSignalClient.drainFrames(buf);
        assertEq(2, f2.size());
        assertEq("CONNECTED", f2.get(0).command);
        assertEq("1.2", f2.get(0).headers.get("version"));
        assertEq("MESSAGE", f2.get(1).command);
        assertEq("/topic/direct.an", f2.get(1).headers.get("destination"));
        assertEq("hi", f2.get(1).body);

        System.out.println("ALL STOMP FRAME PARSER TESTS PASSED!");
    }

    private static void assertEq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Kỳ vọng [" + expected + "] nhưng nhận [" + actual + "]");
        }
    }
}
