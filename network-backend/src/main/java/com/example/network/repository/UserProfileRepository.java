package com.example.network.repository;

import com.example.network.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findByUsername(String username);
    boolean existsByUsername(String username);
    void deleteByUsername(String username);

    @Query("SELECT DISTINCT p.avatarUrl FROM UserProfile p WHERE p.avatarUrl IS NOT NULL")
    List<String> findAllAvatarUrls();
}
