package com.sonatel.autofibertask.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.autofibertask.model.dto.*;
import com.sonatel.autofibertask.service.ElasticsearchService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/interventions")
@RequiredArgsConstructor
@Validated
@Slf4j
@Tag(name = "Interventions", description = "API de gestion des interventions EDF")
public class InterventionController {



    @Autowired
    private ElasticsearchService elasticsearchImportService;



    // ===== Import depuis Elasticsearch =====
    @PostMapping("/external-data/import")
    public ResponseEntity<Map<String, String>> importData() {
        log.info("🚀 Démarrage de l'import depuis Elasticsearch");

        CompletableFuture.runAsync(() -> {
            try {
                ImportResultDto result = elasticsearchImportService.importExternalDataWithScrollkafka();
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> resultMap = mapper.convertValue(result, new TypeReference<Map<String, Object>>() {});
                log.info("✅ Import terminé : {}", resultMap);
            } catch (Exception e) {
                log.error("❌ Import échoué : {}", e.getMessage(), e);
            }
        });

        Map<String, String> response = new HashMap<>();
        response.put("message", "Import lancé en arrière-plan");
        response.put("status", "processing");
        return ResponseEntity.accepted().body(response);
    }

}
