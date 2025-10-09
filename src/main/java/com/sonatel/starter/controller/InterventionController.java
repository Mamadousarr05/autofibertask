package com.sonatel.starter.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.starter.model.dto.*;
import com.sonatel.starter.model.request.*;
import com.sonatel.starter.repository.InterventionRepository;
import com.sonatel.starter.service.ElasticsearchService;
import com.sonatel.starter.service.InterventionDataService;
import com.sonatel.starter.service.InterventionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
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

    private final InterventionRepository interventionRepository;
    private final InterventionService interventionService;

    @Autowired
    private ElasticsearchService elasticsearchImportService;

    @Autowired
    private InterventionDataService interventionDataService;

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

    // ===== Update depuis Senpilpro =====
    @PatchMapping("/update-from-senpilpro")
    public ResponseEntity<Map<String, String>> updateFromSenpilpro() {
        log.info("🔄 Démarrage de la mise à jour depuis Senpilpro (asynchrone)");

        CompletableFuture.runAsync(() -> {
            try {
                SyncResultDto result = interventionDataService.updateVAInterventionsFromSenpilproBatch();
                log.info("✅ Mise à jour terminée : {} interventions mises à jour", result.getUpdatedCount());
            } catch (Exception e) {
                log.error("❌ Mise à jour échouée : {}", e.getMessage(), e);
            }
        });

        Map<String, String> response = new HashMap<>();
        response.put("message", "Mise à jour lancée en arrière-plan");
        response.put("status", "processing");
        return ResponseEntity.accepted().body(response);
    }

    // ===== CRUD Endpoints =====

    @PostMapping
    @Operation(summary = "Créer une nouvelle intervention")
    public ResponseEntity<APIResponse<InterventionResponse>> createIntervention(
            @Valid @RequestBody InterventionCreateRequest request) {

        log.info("POST /api/v1/interventions - NDEM: {}", request.getNdem());

        InterventionResponse response = interventionService.createIntervention(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(APIResponse.success("Intervention créée avec succès", response));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer une intervention par ID")
    public ResponseEntity<APIResponse<InterventionResponse>> getInterventionById(@PathVariable Long id) {
        log.info("GET /api/v1/interventions/{}", id);

        InterventionResponse response = interventionService.getInterventionById(id);
        return ResponseEntity.ok(APIResponse.success(response));
    }

    @GetMapping("/ndem/{ndem}")
    @Operation(summary = "Récupérer une intervention par NDEM")
    public ResponseEntity<APIResponse<InterventionResponse>> getInterventionByNdem(@PathVariable String ndem) {
        log.info("GET /api/v1/interventions/ndem/{}", ndem);

        InterventionResponse response = interventionService.getInterventionByNdem(ndem);
        return ResponseEntity.ok(APIResponse.success(response));
    }

    @GetMapping
    @Operation(summary = "Récupérer toutes les interventions")
    public ResponseEntity<APIResponse<List<InterventionResponse>>> getAllInterventions() {
        log.info("GET /api/v1/interventions");
        List<InterventionResponse> responses = interventionService.getAllInterventions();
        return ResponseEntity.ok(APIResponse.success(responses));
    }

    @GetMapping("/paginated")
    @Operation(summary = "Récupérer les interventions avec pagination")
    public ResponseEntity<APIResponse<PaginatedResponse<InterventionResponse>>> getInterventionsPaginated(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) int size,
            @RequestParam(defaultValue = "actionDateEdf") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        log.info("GET /api/v1/interventions/paginated - page: {}, size: {}", page, size);
        PaginatedResponse<InterventionResponse> response =
                interventionService.getInterventionsPaginated(page, size, sortBy, sortDir);
        return ResponseEntity.ok(APIResponse.success(response));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Mettre à jour une intervention")
    public ResponseEntity<APIResponse<InterventionResponse>> updateIntervention(
            @PathVariable Long id,
            @Valid @RequestBody InterventionUpdateRequest request) {

        log.info("PATCH /api/v1/interventions/{}", id);
        InterventionResponse response = interventionService.updateIntervention(id, request);
        return ResponseEntity.ok(APIResponse.success("Intervention mise à jour avec succès", response));
    }

    @PatchMapping("/bulk")
    @Operation(summary = "Mettre à jour plusieurs interventions en masse")
    public ResponseEntity<APIResponse<SyncResultDto>> updateAllInterventions(
            @Valid @RequestBody BulkUpdateRequest request) {

        log.info("PATCH /api/v1/interventions/bulk - {} interventions",
                request.getInterventionIds().size());

        SyncResultDto result = interventionService.updateAllInterventions(request);
        return ResponseEntity.ok(APIResponse.success("Mise à jour en masse effectuée avec succès", result));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une intervention")
    public ResponseEntity<APIResponse<Void>> deleteIntervention(@PathVariable Long id) {
        log.info("DELETE /api/v1/interventions/{}", id);
        interventionService.deleteIntervention(id);
        return ResponseEntity.ok(APIResponse.success("Intervention supprimée avec succès", null));
    }

    // ===== Business Endpoints =====

    @GetMapping("/today")
    @Operation(summary = "Récupérer les interventions du jour")
    public ResponseEntity<APIResponse<List<InterventionResponse>>> getTodayInterventions() {
        log.info("GET /api/v1/interventions/today");
        return ResponseEntity.ok(APIResponse.success(interventionService.getTodayInterventions()));
    }

    @GetMapping("/today/programmable")
    @Operation(summary = "Récupérer les interventions programmables du jour")
    public ResponseEntity<APIResponse<List<InterventionResponse>>> getTodayProgrammableInterventions() {
        log.info("GET /api/v1/interventions/today/programmable");
        return ResponseEntity.ok(APIResponse.success(interventionService.getTodayProgrammableInterventions()));
    }

    @GetMapping("/segment")
    @Operation(summary = "Récupérer les interventions par marché (B2B ou B2C)")
    public ResponseEntity<APIResponse<List<InterventionResponse>>> getInterventionsByMarche(
            @RequestParam @Parameter(description = "Type de marché: b2b ou b2c") String type,
            @RequestParam(defaultValue = "0") @Min(0) int skip,
            @RequestParam(defaultValue = "100") @Min(1) int limit) {

        log.info("GET /api/v1/interventions/segment - type: {}", type);

        if (!type.equalsIgnoreCase("b2b") && !type.equalsIgnoreCase("b2c")) {
            return ResponseEntity.badRequest()
                    .body(APIResponse.error("Le paramètre 'type' doit être 'b2b' ou 'b2c'"));
        }

        return ResponseEntity.ok(APIResponse.success(interventionService.getInterventionsByMarche(type, skip, limit)));
    }

    @GetMapping("/panier")
    @Operation(summary = "Récupérer les interventions pour le panier prestataire")
    public ResponseEntity<APIResponse<List<InterventionResponse>>> getPanierInterventions(
            @RequestParam @Parameter(description = "Type: CAP, PPOE, PPGP ou PRESTATAIRE") String type,
            @RequestParam @Parameter(description = "Marché: B2B ou B2C") String marche) {
        log.info("GET /api/v1/interventions/panier - type: {}, marché: {}", type, marche);
        return ResponseEntity.ok(APIResponse.success(interventionService.getPanierInterventions(type, marche)));
    }

    @GetMapping("/stats/today")
    @Operation(summary = "Récupérer les statistiques par intervenant pour aujourd'hui")
    public ResponseEntity<APIResponse<Map<String, StatsResponse>>> getStatsByIntervenant() {
        log.info("GET /api/v1/interventions/stats/today");
        return ResponseEntity.ok(APIResponse.success(interventionService.getStatsByIntervenant()));
    }

    // ===== Zone & Intervenant Management =====

    @PatchMapping("/zone/update")
    @Operation(summary = "Mettre à jour la zone de plusieurs interventions")
    public ResponseEntity<APIResponse<Integer>> updateZone(@Valid @RequestBody ZoneUpdateRequest request) {
        log.info("PATCH /api/v1/interventions/zone/update - {} -> {}", request.getAncienneZone(), request.getNouvelleZone());
        int updated = interventionService.updateZone(request.getAncienneZone(), request.getNouvelleZone());
        return ResponseEntity.ok(APIResponse.success(updated));
    }

    @PatchMapping("/intervenant/by-zone")
    @Operation(summary = "Mettre à jour l'intervenant pour une zone donnée")
    public ResponseEntity<APIResponse<Integer>> updateIntervenantByZone(@Valid @RequestBody IntervenantByZoneRequest request) {
        log.info("PATCH /api/v1/interventions/intervenant/by-zone - zone: {}, intervenant: {}", request.getZone(), request.getNouvelIntervenant());
        int updated = interventionService.updateIntervenantByZone(request.getZone(), request.getNouvelIntervenant());
        return ResponseEntity.ok(APIResponse.success(updated));
    }

    @PatchMapping("/creation-date/today")
    @Operation(summary = "Mettre à jour toutes les dates de création à aujourd'hui")
    public ResponseEntity<APIResponse<Integer>> updateAllCreationDatesToToday() {
        log.info("PATCH /api/v1/interventions/creation-date/today");
        int updated = interventionService.updateAllCreationDatesToToday();
        return ResponseEntity.ok(APIResponse.success(updated));
    }

    // ===== Exception Handler =====
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<APIResponse<Void>> handleIllegalArgument(IllegalArgumentException ex) {
        log.error("Erreur de validation: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(APIResponse.error(ex.getMessage()));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<Map<String, String>> clearAll() {
        interventionRepository.deleteAllInBatch();
        Map<String, String> response = new HashMap<>();
        response.put("message", "Toutes les interventions et leurs steps ont été supprimées.");
        response.put("status", "success");
        return ResponseEntity.ok(response);
    }
}
