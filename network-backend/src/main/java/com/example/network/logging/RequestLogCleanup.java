package com.example.network.logging;

import com.example.network.repository.RequestLogRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
public class RequestLogCleanup {

    private final RequestLogRepository logRepository;
    private volatile int retentionDays;
    private volatile int maxRows;

    public RequestLogCleanup(RequestLogRepository logRepository,
                             @Value("${app.log.retention-days:30}") int retentionDays,
                             @Value("${app.log.max-rows:10000}") int maxRows) {
        this.logRepository = logRepository;
        this.retentionDays = Math.max(1, retentionDays);
        this.maxRows = Math.max(0, maxRows);
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeOldLogs() {
        int deletedByAge = logRepository.deleteOlderThan(LocalDateTime.now().minusDays(retentionDays));
        int deletedBySize = trimToMaxRows();
        log.info("Đã xóa {} log cũ (> {} ngày) và {} log vượt quá giới hạn {} dòng",
                deletedByAge, retentionDays, deletedBySize, maxRows);
    }

    @Transactional
    public int purgeOlderThanDays(int days) {
        int safeDays = Math.max(1, days);
        int deleted = logRepository.deleteOlderThan(LocalDateTime.now().minusDays(safeDays));
        log.info("Dọn log thủ công: đã xóa {} bản ghi cũ hơn {} ngày", deleted, safeDays);
        return deleted;
    }

    @Transactional
    public int trimToMaxRows() {
        if (maxRows <= 0) {
            return 0;
        }
        Long cutoffId = logRepository.findCutoffId(maxRows - 1);
        if (cutoffId == null) {
            return 0;
        }
        return logRepository.deleteByIdLessThan(cutoffId);
    }

    public int getRetentionDays() {
        return retentionDays;
    }

    public void setRetentionDays(int retentionDays) {
        this.retentionDays = Math.max(1, retentionDays);
    }

    public int getMaxRows() {
        return maxRows;
    }

    public void setMaxRows(int maxRows) {
        this.maxRows = Math.max(0, maxRows);
    }
}