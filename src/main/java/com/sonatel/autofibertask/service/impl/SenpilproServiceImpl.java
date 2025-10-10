package com.sonatel.autofibertask.service.impl;



import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.autofibertask.model.EvolutionDemande;
import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproInterventionDto;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;
import com.sonatel.autofibertask.model.dto.SyncResultDto;
import com.sonatel.autofibertask.repository.InterventionRepository;
import com.sonatel.autofibertask.service.SenpilproService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SenpilproServiceImpl implements SenpilproService {

    @Autowired
    private final RestTemplate restTemplate;
    private final InterventionRepository interventionRepository;

    @Value("${senpilpro.base-url}")
    private String baseUrl;

    @Value("${senpilpro.keycloak-url}")
    private String keycloakUrl;

    @Value("${senpilpro.client-id}")
    private String clientId;

    @Value("${senpilpro.client-secret}")
    private String clientSecret;

    @Value("${senpilpro.username}")
    private String username;

    @Value("${senpilpro.password}")
    private String password;

    private static final Map<String, String> TACHE_TYPE_MAP = Map.of(
            "Survey+Installation", "INSTALLATION",
            "Installation", "INSTALLATION",
            "Survey", "SURVEY",
            "Déploiement", "DEPLOIEMENT"
    );

    /**
     * Récupère un token d'accès Keycloak
     */
    public String getAccessToken() {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
            params.add("grant_type", "password");
            params.add("client_id", clientId);
            params.add("client_secret", clientSecret);
            params.add("username", username);
            params.add("password", password);

            HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(params, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(keycloakUrl, request, Map.class);

            return (String) response.getBody().get("access_token");

        } catch (Exception e) {
            log.error("❌ Erreur récupération token Keycloak", e);
            throw new RuntimeException("Échec récupération token: " + e.getMessage(), e);
        }
    }








    private SenpilproInterventionDto formatInterventionForSenpilpro(Intervention intervention) {
        String tache = intervention.getTache() != null ? intervention.getTache() : "";
        String type = TACHE_TYPE_MAP.getOrDefault(tache, "INTERVENTION");

        return SenpilproInterventionDto.builder()
                .subcontractTeamName(intervention.getIntervenant())
                .dateLimiteIntervention(formatDate(LocalDate.now().plusDays(7)))
                .legacyId(intervention.getNdem())
                .type(type)
                .zone(intervention.getZone())
                .tacheTechnicien(tache)
                .build();
    }
    private SenpilproSubscriptionDto formatInterventionForSenpilproNouvell(Intervention i) {
        return SenpilproSubscriptionDto.builder()
                .legacyId(safeString(i.getNdem()))
                .creationDate(parseDate(i.getDateEnr()))
                .phoneNumber(safeString(i.getNewNd()))
                .name(safeString(i.getNom()))
                .contactNumber(safeString(i.getContactMobile()))
                .offer(safeString(i.getCommandeClient()))
                .customerSegment(safeString(i.getSegment()))
                .loadingDate(parseDate(i.getDateEnr()))
                .customerAddress(safeString(i.getAdresseInst()))
                .validationDate(parseDate(i.getDateVal()))
                .validationAuthor(safeString(i.getLoginEnr()))
                .zone(safeString(i.getZone()))
                .viacc(safeString(i.getViacc()))
                .dateKro(parseDate(i.getDateKro()))
                .commentaire1Rotl(safeString(i.getCommentaire1Rotl()))
                .motifCommentRotl(safeString(i.getMotifCommentRotl()))
                .coper(safeString(i.getCoper()))
                .subcontractTeamName(safeString(i.getIntervenant()))
                .build();
    }
    private String safeString(String value) {
        return (value != null) ? value : "";
    }

    private String parseDate(LocalDateTime date) {
        if (date == null) return null;
        return date.format(DateTimeFormatter.ISO_DATE_TIME);
    }
    private String parseDate(String date) {
        if (date == null || date.isEmpty()) return null;
        try {
            LocalDateTime dt = LocalDateTime.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
            return dt.format(DateTimeFormatter.ISO_DATE_TIME);
        } catch (Exception e) {
            return null;
        }
    }

    private String formatDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }



//@Override
// public Optional<SenpilproSubscriptionDto> affecter(Intervention intervention) {
//return Optional.empty();
//    }

    @Override
    public Optional<SenpilproSubscriptionDto> affecter(Intervention intervention) {
        try {
            // 🧱 Validation basique
            if (intervention == null || intervention.getNdem() == null || intervention.getNdem().trim().isEmpty()) {
                log.warn("⚠️ Intervention ou NDEM nul(le), affectation ignorée");
                return Optional.empty();
            }

            String ndem = intervention.getNdem();
            log.info("🎯 Tentative d’affectation de l’intervention NDEM={} vers SenpilPro", ndem);

            // 🔍 Vérification / sauvegarde locale
            Intervention local = interventionRepository.findByNdem(ndem)
                    .orElseGet(() -> {
                        log.info("ℹ️ Intervention non trouvée localement, sauvegarde en base...");
                        return interventionRepository.save(intervention);
                    });

            // 🔎 Vérification côté SenpilPro
            SenpilproSubscriptionDto external = getSubscription(local.getNdem());

            if (external != null) {
                String status = external.getStatus();
                if (status != null && !"VA".equalsIgnoreCase(status)) {
                    log.warn("⚠️ Intervention NDEM={} déjà existante dans SenpilPro (status = {}), affectation ignorée.",
                            local.getNdem(), status);
                    return Optional.empty();
                }
            }

            // 🚀 Envoi unique vers SenpilPro
            boolean sent = syncInterventionToSenpilproUnique(local);

            if (sent) {
                log.info("✅ Intervention NDEM={} affectée avec succès dans SenpilPro", local.getNdem());

                // 🔁 Mise à jour locale
                local.setEvolutionDemande(EvolutionDemande.ASSIGNED_SENPIL);
                interventionRepository.save(local);

                // 📦 Récupération du DTO à jour côté SenpilPro
                SenpilproSubscriptionDto updated = getSubscription(local.getNdem());
                if (updated != null) {
                    log.info("📦 Données SenpilPro récupérées pour NDEM={} (status={})",
                            updated.getLegacyId(), updated.getStatus());
                }

                return Optional.ofNullable(updated);

            } else {
                log.warn("⚠️ Échec de l’envoi de l’intervention NDEM={} vers SenpilPro", local.getNdem());
                return Optional.empty();
            }

        } catch (Exception e) {
            log.error("❌ Erreur lors de l’affectation de l’intervention NDEM={} : {}",
                    intervention != null ? intervention.getNdem() : "null", e.getMessage(), e);
            return Optional.empty();
        }
    }


    //    @Override
//    public void create(Intervention intervention) {}
@Override
public SyncResultDto create(Intervention intervention) {
    try {
        log.info("📤 Création d'une nouvelle intervention (NDEM={})", intervention.getNdem());

        // 🔍 Vérifier si une intervention avec ce NDEM existe déjà
        Optional<Intervention> existingOpt = interventionRepository.findByNdem(intervention.getNdem());
        Intervention saved;

        if (existingOpt.isPresent()) {
            // ⚠️ Si elle existe déjà, on ne la recrée pas
            saved = existingOpt.get();
            log.warn("⚠️ Intervention déjà existante en base : NDEM={}", saved.getNdem());
        } else {
            // 💾 Sauvegarde locale
            saved = interventionRepository.save(intervention);
            log.info("✅ Nouvelle intervention enregistrée localement : NDEM={}", saved.getNdem());
        }

        // 🚀 Synchronisation vers SenpilPro
        int synced = syncInterventionToSenpilpro(saved);
        log.info("✅ Intervention synchronisée avec SenpilPro (NDEM={}, Synced={})", saved.getNdem(), synced);

        // 🔁 Mise à jour du statut après synchro
        saved.setEvolutionDemande(EvolutionDemande.CREATED_SENPIL);
        interventionRepository.save(saved);

        // ✅ Retourne le résultat complet
        return SyncResultDto.builder()
                .success(true)
                .updatedCount(synced)
                .updatedIds(List.of(saved.getId()))
                .build();

    } catch (Exception e) {
        log.error("❌ Erreur lors de la création de l'intervention dans SenpilPro : {}", e.getMessage(), e);
        return SyncResultDto.builder()
                .success(false)
                .build();
    }
}


    /**
     * Récupère une souscription par legacyId (NDEM)
     */
    @Override
    public SenpilproSubscriptionDto getSubscription(String ndem) {
        String token = getAccessToken();

        String url = baseUrl + "/services/senpilprosubscriptions/api/v1/subscriptions";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<SenpilproSubscriptionDto[]> response = restTemplate.exchange(
                    url + "?legacyId.equals=" + ndem,
                    HttpMethod.GET,
                    request,
                    SenpilproSubscriptionDto[].class
            );

            SenpilproSubscriptionDto[] results = response.getBody();

            if (results != null && results.length > 0) {
                return results[0];
            }

            return null;

        } catch (Exception e) {
            log.error("❌ Erreur pour legacyId {}", ndem, e);
            return null;
        }
    }


    public int syncInterventionToSenpilpro(Intervention intervention) {
        try {
            String token = getAccessToken();
            String url = baseUrl + "/services/senpilprosubscriptions/api/v1/subscriptions/bulk-save";

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            SenpilproSubscriptionDto payload = formatInterventionForSenpilproNouvell(intervention);

            // ✅ le endpoint bulk-save attend un tableau JSON
            List<SenpilproSubscriptionDto> body = List.of(payload);
            HttpEntity<List<SenpilproSubscriptionDto>> request = new HttpEntity<>(body, headers);

            log.info("📤 Envoi vers SenpilPro : {}", new ObjectMapper().writeValueAsString(body));

            restTemplate.postForEntity(url, request, Void.class);

            log.info("✅ Intervention NDEM={} envoyée avec succès à SenpilPro", intervention.getNdem());
            return 1;

        } catch (HttpClientErrorException e) {
            log.error("❌ Erreur HTTP {} lors de l'envoi de l'intervention NDEM={} : {}",
                    e.getStatusCode(), intervention.getNdem(), e.getResponseBodyAsString());
            return 0;
        } catch (Exception e) {
            log.error("❌ Erreur lors de l'envoi de l'intervention NDEM={} : {}",
                    intervention.getNdem(), e.getMessage());
            return 0;
        }
    }

    public boolean syncInterventionToSenpilproUnique(Intervention intervention) {
        try {
            SenpilproInterventionDto dto = formatInterventionForSenpilpro(intervention);

            String token = getAccessToken();
            String url = baseUrl + "/services/senpilprosubscriptions/api/v1/interventions/bulk-save";

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<List<SenpilproInterventionDto>> request = new HttpEntity<>(List.of(dto), headers);
            restTemplate.postForEntity(url, request, Void.class);

            log.info("✅ Intervention envoyée à SenpilPro avec succès : NDEM={}", intervention.getNdem());
            return true;

        } catch (Exception e) {
            log.error("❌ Erreur lors de l'envoi de l'intervention NDEM={} à Senpilpro : {}",
                    intervention.getNdem(), e.getMessage(), e);
            return false;
        }
    }

}
