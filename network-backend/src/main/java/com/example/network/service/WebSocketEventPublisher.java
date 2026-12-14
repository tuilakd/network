package com.example.network.service;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Helper phát sự kiện WebSocket sau khi transaction DB đã commit thành công,
 * tránh trường hợp client nhận thông báo nhưng dữ liệu chưa kịp lưu hoặc bị rollback.
 */
@Component
@RequiredArgsConstructor
public class WebSocketEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public void publishAfterCommit(String destination, Object payload) {
        Runnable task = () -> messagingTemplate.convertAndSend(destination, payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }
}
