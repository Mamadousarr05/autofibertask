package com.sonatel.autofibertask.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssignTaskConsumer {

    private final ObjectMapper objectMapper;
    private final InterventionService interventionService;

    @KafkaListener(topics = "test", groupId = "my-group")
    public void listen(String message) {
        try {
            Map<String, Object> single = objectMapper.readValue(message, new TypeReference<Map<String, Object>>() {});
            interventionService.processIntervention(single);
        } catch (Exception e) {
            log.error("❌ Erreur lors du traitement du message Kafka", e);
        }
    }
}
