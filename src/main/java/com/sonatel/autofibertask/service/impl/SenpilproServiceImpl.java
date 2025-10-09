package com.sonatel.autofibertask.service.impl;



import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproInterventionDto;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;
import com.sonatel.autofibertask.service.SenpilproService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SenpilproServiceImpl implements SenpilproService {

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



@Override

    public void affecter(Intervention intervention) {

    }
    @Override
    public void create(Intervention intervention) {}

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

}
