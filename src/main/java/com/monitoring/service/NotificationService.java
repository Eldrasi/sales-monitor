package com.monitoring.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class NotificationService {

    @Value("${app.monitoring.webhook-url}")
    private String webhookUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    public void sendNotification(String monitorName, boolean salesExist, boolean wasTriggered) {
        String message;

        if (wasTriggered) {
            message = String.format("✅ *%s*: Продажи возобновились! Триггер снят.", monitorName);
        } else {
            message = String.format("🚨 *%s*: ВНИМАНИЕ! Продажи отсутствуют!", monitorName);
        }

        try {
            Map<String, String> chatMessage = new HashMap<>();
            chatMessage.put("text", message);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, String>> request = new HttpEntity<>(chatMessage, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Уведомление отправлено: {}", message);
            } else {
                log.error("Ошибка отправки уведомления: {}", response.getStatusCode());
            }

        } catch (Exception e) {
            log.error("Ошибка при отправке уведомления: {}", e.getMessage());
        }
    }
}