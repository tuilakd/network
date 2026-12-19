package com.example.network.controller;

import com.example.network.entity.User;
import com.example.network.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @GetMapping("/search")
    public ResponseEntity<List<Map<String, Object>>> searchUsers(
                @RequestParam(defaultValue = "") String q,
            Authentication auth) {
        String keyword = q.trim();
        if (keyword.length() < 2) {
            return ResponseEntity.ok(Collections.emptyList());
        }
        String me = auth.getName();
        List<Map<String, Object>> result = userRepository
                .findTop10ByUsernameContainingIgnoreCase(keyword)
                .stream()
                .filter(u -> !u.getUsername().equalsIgnoreCase(me))
                .map(this::toSummary)
                .toList();
        return ResponseEntity.ok(result);
    }

    private Map<String, Object> toSummary(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", u.getUsername());
        return m;
    }
}