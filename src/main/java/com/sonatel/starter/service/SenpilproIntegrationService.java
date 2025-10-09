package com.sonatel.starter.service;



import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.starter.model.Intervention;
import com.sonatel.starter.model.dto.SenpilproInterventionDto;
import com.sonatel.starter.model.dto.SenpilproSubscriptionDto;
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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SenpilproIntegrationService {

    @Autowired
    private final RestTemplate restTemplate;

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

    /**
     * Récupère les souscriptions depuis Senpilpro
     */
    public List<SenpilproSubscriptionDto> fetchExternalSubscriptions() {
        String token = getAccessToken();

        String url = baseUrl + "/services/senpilprosubscriptions/api/v1/subscriptions";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<SenpilproSubscriptionDto[]> response = restTemplate.exchange(
                    url + "?sort=id,desc&size=15000",
                    HttpMethod.GET,
                    request,
                    SenpilproSubscriptionDto[].class
            );

            return Arrays.asList(response.getBody());

        } catch (Exception e) {
            log.error("❌ Erreur appel Senpilpro", e);
            throw new RuntimeException("Erreur appel Senpilpro: " + e.getMessage(), e);
        }
    }

    /**
     * Récupère une souscription par legacyId (NDEM)
     */
    public SenpilproSubscriptionDto fetchSubscriptionByNdem(String ndem) {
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

    /**
     * 🔄 Récupère plusieurs souscriptions SenpilPro en une seule requête batchée
     */
    public List<SenpilproSubscriptionDto> fetchSubscriptionsByNdemBatch(List<String> ndems) {
        if (ndems == null || ndems.isEmpty()) {
            log.warn("⚠️ Aucun NDEM fourni pour fetchSubscriptionsByNdemBatch");
            return Collections.emptyList();
        }

        String token = getAccessToken();

        String joined = String.join(",", ndems);
        String url = baseUrl + "/services/senpilprosubscriptions/api/v1/subscriptions?legacyId.in=" + joined;

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<SenpilproSubscriptionDto[]> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    request,
                    SenpilproSubscriptionDto[].class
            );

            SenpilproSubscriptionDto[] results = response.getBody();
            if (results == null || results.length == 0) {
                log.warn("⚠️ Aucun résultat renvoyé par SenpilPro pour {}", joined);
                return Collections.emptyList();
            }

            log.info("✅ {} souscriptions récupérées pour batch {}", results.length, ndems.size());
            return Arrays.asList(results);

        } catch (Exception e) {
            log.error("❌ Erreur fetchSubscriptionsByNdemBatch ({}): {}", joined, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Affecte une intervention vers Senpilpro
     */
    public void affectInterventionById(Long interventionId) {
        // Implémenter l'affectation d'une intervention
        log.info("Affectation intervention {} vers Senpilpro", interventionId);
    }

    /**
     * Synchronise plusieurs interventions vers Senpilpro
     */
    public int syncInterventionsToSenpilpro(List<Intervention> interventions) {
        List<Intervention> eligible = interventions.stream()
                .filter(i -> i.getIntervenant() != null
                        && !i.getIntervenant().equals("CAP")
                        && !i.getIntervenant().equals("Prestataire suivant le Zoning"))
                .collect(Collectors.toList());

        if (eligible.isEmpty()) {
            log.info("ℹ️ Aucune intervention éligible pour Senpilpro");
            return 0;
        }

        List<SenpilproInterventionDto> formatted = eligible.stream()
                .map(this::formatInterventionForSenpilpro)
                .collect(Collectors.toList());

        String token = getAccessToken();
        String url = baseUrl + "/services/senpilprosubscriptions/api/v1/interventions/bulk-save";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<List<SenpilproInterventionDto>> request = new HttpEntity<>(formatted, headers);

        try {
            restTemplate.postForEntity(url, request, Void.class);
            log.info("✅ {} interventions envoyées à Senpilpro", formatted.size());
            return formatted.size();

        } catch (Exception e) {
            log.error("❌ Erreur Senpilpro", e);
            return 0;
        }
    }

    /**
     * Synchronise une seule intervention vers Senpilpro
     */
    public boolean syncInterventionToSenpilproUnique(Intervention intervention) {
        try {
//            if (intervention == null) {
//                log.warn("⚠️ Intervention nulle, synchronisation ignorée");
//                return false;
//            }
//
//            String intervenant = intervention.getIntervenant();
//
//            // 🧱 Vérification sans risque de NullPointerException
//            if (intervenant == null) {
//                log.warn("⚠️ Intervention sans intervenant — envoi ignoré : NDEM={}", intervention.getNdem());
//                return false;
//            }
//
//            if ("CAP".equalsIgnoreCase(intervenant) ||
//                    "Prestataire suivant le Zoning".equalsIgnoreCase(intervenant)) {
//                log.warn("⚠️ Intervention non éligible à l’envoi SenpilPro : NDEM={}, Intervenant={}",
//                        intervention.getNdem(), intervenant);
//                return false;
//            }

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

}
