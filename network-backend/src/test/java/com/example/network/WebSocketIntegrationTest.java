package com.example.network;

import com.example.network.entity.ChatRoom;
import com.example.network.entity.Friendship;
import com.example.network.entity.User;
import com.example.network.entity.enums.FriendShipStatus;
import com.example.network.entity.enums.UserRole;
import com.example.network.entity.request.DirectMessageRequest;
import com.example.network.repository.ChatRoomRepository;
import com.example.network.repository.FriendshipRepository;
import com.example.network.repository.RoomMemberRepository;
import com.example.network.repository.UserRepository;
import com.example.network.security.JwtUtil;
import com.example.network.service.DirectMessageService;
import com.example.network.service.MessageService;
import com.example.network.service.RoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private RoomService roomService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private DirectMessageService directMessageService;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private RoomMemberRepository roomMemberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String wsUrl;
    private String tokenAlice;
    private String tokenBob;
    private Long roomId;

    @BeforeEach
    void setUp() {
        wsUrl = "ws://localhost:" + port + "/ws";
        ensureUser("ws_alice", "ws_alice@example.com");
        ensureUser("ws_bob", "ws_bob@example.com");

        if (friendshipRepository.findBetweenUsers("ws_alice", "ws_bob").isEmpty()) {
            Friendship f = new Friendship();
            f.setRequester("ws_alice");
            f.setAddressee("ws_bob");
            f.setStatus(FriendShipStatus.ACCEPTED);
            friendshipRepository.save(f);
        }

        if (roomId == null) {
            ChatRoom room = roomService.create("WS Test Room", "ws_alice", List.of("ws_bob"));
            roomId = room.getId();
        } else if (!roomMemberRepository.existsByRoomIdAndUsername(roomId, "ws_bob")) {
            roomService.addMember(roomId, "ws_alice", "ws_bob");
        }

        tokenAlice = jwtUtil.generateToken("ws_alice", UserRole.USER);
        tokenBob = jwtUtil.generateToken("ws_bob", UserRole.USER);
    }

    private void ensureUser(String username, String email) {
        if (userRepository.findByUsername(username).isEmpty()) {
            User u = new User();
            u.setUsername(username);
            u.setEmail(email);
            u.setPassword(passwordEncoder.encode("pass123456"));
            u.setRole(UserRole.USER);
            userRepository.save(u);
        }
    }

    private WebSocketStompClient createClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new SimpleMessageConverter());
        return client;
    }

    private StompSessionHandlerAdapter sessionHandler(CompletableFuture<String> received) {
        return new StompSessionHandlerAdapter() {
            @Override
            public void handleException(StompSession session, StompCommand command, StompHeaders headers, byte[] payload, Throwable exception) {
                received.completeExceptionally(exception);
            }

            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                received.completeExceptionally(exception);
            }
        };
    }

    @Test
    @DisplayName("Kết nối /ws không có JWT bị từ chối")
    void connectWithoutJwtRejected() {
        WebSocketStompClient client = createClient();
        CompletableFuture<StompSession> future = client.connectAsync(
                wsUrl, new WebSocketHttpHeaders(), new StompSessionHandlerAdapter() {});
        assertThrows(ExecutionException.class, () -> future.get(5, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Kết nối /ws với JWT hợp lệ thành công")
    void connectWithValidJwtSucceeds() throws Exception {
        WebSocketStompClient client = createClient();
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + tokenAlice);

        StompSession session = client.connectAsync(
                wsUrl, new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);

        assertTrue(session.isConnected());
        session.disconnect();
    }

    @Test
    @DisplayName("Subscribe /topic/room.{id} nhận được tin nhắn phòng sau khi commit")
    void receiveRoomMessageOverWebSocket() throws Exception {
        WebSocketStompClient client = createClient();
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + tokenBob);

        CompletableFuture<String> received = new CompletableFuture<>();
        StompSession session = client.connectAsync(
                wsUrl, new WebSocketHttpHeaders(), headers, sessionHandler(received))
                .get(5, TimeUnit.SECONDS);
        session.subscribe("/topic/room." + roomId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders h) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders h, Object payload) {
                received.complete(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });

        // Chờ ngắn để broker hoàn tất đăng ký subscription
        Thread.sleep(200);
        messageService.send(roomId, "ws_alice", "Xin chao room WS", null, null);

        String body = received.get(5, TimeUnit.SECONDS);
        assertTrue(body.contains("Xin chao room WS"));
        assertTrue(body.contains("ws_alice"));
        session.disconnect();
    }

    @Test
    @DisplayName("Subscribe /topic/direct.{username} nhận được tin nhắn riêng sau khi commit")
    void receiveDirectMessageOverWebSocket() throws Exception {
        WebSocketStompClient client = createClient();
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + tokenBob);

        CompletableFuture<String> received = new CompletableFuture<>();
        StompSession session = client.connectAsync(
                wsUrl, new WebSocketHttpHeaders(), headers, sessionHandler(received))
                .get(5, TimeUnit.SECONDS);
        session.subscribe("/topic/direct.ws_bob", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders h) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders h, Object payload) {
                received.complete(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });

        Thread.sleep(200);
        DirectMessageRequest req = new DirectMessageRequest();
        req.setRecipient("ws_bob");
        req.setContent("Xin chao DM WS");
        directMessageService.send("ws_alice", req);

        String body = received.get(5, TimeUnit.SECONDS);
        assertTrue(body.contains("Xin chao DM WS"));
        assertTrue(body.contains("ws_alice"));
        session.disconnect();
    }
}
