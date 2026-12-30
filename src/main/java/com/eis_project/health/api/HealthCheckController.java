package com.eis_project.health.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
public class HealthCheckController {

    private final JdbcTemplate jdbcTemplate;

    @Value("${monitoring.health-token:}")
    private String expectedToken;

    @GetMapping
    public ResponseEntity<Map<String, String>> health(
            @RequestHeader(value = "X-Health-Token", required = false) String requestToken) {

        // 1. 전용 헬스체크 토큰 검증 (토큰 미설정 또는 불일치 시 401 반환)
        if (!isValidToken(requestToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("status", "UNAUTHORIZED"));
        }

        // 2. MSSQL 연결 정상 여부 확인 (가벼운 고정 쿼리)
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result != null && result == 1) {
                return ResponseEntity.ok(Map.of("status", "UP"));
            }
        } catch (Exception e) {
            // 내부 DB 에러 상세는 클라이언트 응답에 노출하지 않고 서버 로그에만 기록
            log.error("Health check DB verification failed", e);
        }

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "DOWN"));
    }

    private boolean isValidToken(String requestToken) {
        if (expectedToken == null || expectedToken.isBlank() || requestToken == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                requestToken.getBytes(StandardCharsets.UTF_8)
        );
    }
}