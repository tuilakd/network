package com.example.network.logging;

import com.example.network.entity.RequestLog;
import com.example.network.repository.RequestLogRepository;
import com.example.network.security.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter ghi nhật ký request HTTP (method, URL, IP, user, mã HTTP, thời gian xử lý)
 * vào cơ sở dữ liệu. Bỏ qua OPTIONS, /favicon.ico và các request GET thành công (< 400).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class RequestLoggingFilter extends OncePerRequestFilter {

    private final RequestLogRepository logRepository;
    private final JwtUtil jwtUtil;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/favicon.ico".equals(path) || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
        } finally {
            int status = response.getStatus();
            boolean skip = "GET".equalsIgnoreCase(request.getMethod()) && status < 400;
            if (!skip) {
                saveLog(request, status, System.currentTimeMillis() - start);
            }
        }
    }

    private void saveLog(HttpServletRequest request, int status, long durationMs) {
        try {
            RequestLog log = new RequestLog();
            log.setMethod(request.getMethod());
            String url = request.getRequestURI();
            if (request.getQueryString() != null && !request.getQueryString().isEmpty()) {
                url += "?" + request.getQueryString();
            }
            if (url.length() > 255) {
                url = url.substring(0, 255);
            }
            log.setUrl(url);
            log.setIp(request.getRemoteAddr());
            log.setUsername(extractUsername(request));
            log.setStatus(status);
            log.setDurationMs(durationMs);
            logRepository.save(log);
        } catch (Exception ignored) {
            // lỗi ghi log không được làm hỏng request
        }
    }

    private String extractUsername(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (jwtUtil.isValid(token)) {
                return jwtUtil.extractUsername(token);
            }
        }
        return "anonymous";
    }
}