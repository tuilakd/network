package com.example.network.service;

import com.example.network.repository.ChatMessageRepository;
import com.example.network.repository.DirectMessageRepository;
import com.example.network.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Tác vụ định kỳ dọn dẹp file ảnh / ghi âm mồ côi trong thư mục uploads
 * (không còn được tham chiếu bởi tin nhắn nhóm, tin nhắn riêng hay ảnh đại diện).
 */
@Slf4j
@Component
public class OrphanFileCleanup {

    private static final String FILE_URL_PREFIX = "/api/files/";

    private final ChatMessageRepository chatMessageRepository;
    private final DirectMessageRepository directMessageRepository;
    private final UserProfileRepository userProfileRepository;
    private final Path uploadLocation;
    private final long graceHours;

    public OrphanFileCleanup(ChatMessageRepository chatMessageRepository,
                             DirectMessageRepository directMessageRepository,
                             UserProfileRepository userProfileRepository,
                             @Value("${app.upload.dir:./uploads}") String uploadDir,
                             @Value("${app.upload.orphan-grace-hours:24}") long graceHours) {
        this.chatMessageRepository = chatMessageRepository;
        this.directMessageRepository = directMessageRepository;
        this.userProfileRepository = userProfileRepository;
        this.uploadLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.graceHours = graceHours;
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void scheduledPurge() {
        int deleted = purgeOrphanFiles();
        if (deleted > 0) {
            log.info("Đã dọn {} file mồ côi trong thư mục {}", deleted, uploadLocation);
        }
    }

    public int purgeOrphanFiles() {
        if (!Files.exists(uploadLocation) || !Files.isDirectory(uploadLocation)) {
            return 0;
        }

        Set<String> referenced = new HashSet<>();
        collectFileNames(chatMessageRepository.findAllAttachmentUrls(), referenced);
        collectFileNames(directMessageRepository.findAllAttachmentUrls(), referenced);
        collectFileNames(userProfileRepository.findAllAvatarUrls(), referenced);

        Instant cutoff = Instant.now().minus(Math.max(graceHours, 0), ChronoUnit.HOURS);
        int deletedCount = 0;

        try (Stream<Path> stream = Files.list(uploadLocation)) {
            for (Path path : stream.toList()) {
                if (!Files.isRegularFile(path)) {
                    continue;
                }
                String fileName = path.getFileName().toString();
                if (referenced.contains(fileName)) {
                    continue;
                }
                try {
                    Instant lastModified = Files.getLastModifiedTime(path).toInstant();
                    if (lastModified.isBefore(cutoff) && Files.deleteIfExists(path)) {
                        deletedCount++;
                    }
                } catch (IOException e) {
                    log.warn("Không thể kiểm tra hoặc xóa file mồ côi {}: {}", fileName, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Lỗi khi quét thư mục uploads để dọn file mồ côi: {}", e.getMessage());
        }
        return deletedCount;
    }

    private void collectFileNames(List<String> urls, Set<String> out) {
        if (urls == null) {
            return;
        }
        for (String url : urls) {
            if (url != null && url.startsWith(FILE_URL_PREFIX)) {
                String name = url.substring(FILE_URL_PREFIX.length()).trim();
                if (!name.isEmpty()) {
                    out.add(name);
                }
            }
        }
    }
}
