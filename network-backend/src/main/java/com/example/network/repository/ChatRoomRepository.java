package com.example.network.repository;

import com.example.network.entity.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    boolean existsByName(String name);
    List<ChatRoom> findByCreatedBy(String createdBy);
}