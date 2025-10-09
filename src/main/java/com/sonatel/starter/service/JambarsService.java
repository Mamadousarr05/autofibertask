package com.sonatel.starter.service;

import com.sonatel.starter.model.dto.JambarsAuthResponse;
import com.sonatel.starter.model.dto.PrestataireDto;
import com.sonatel.starter.model.dto.PrestataireMatch;
import com.sonatel.starter.model.request.JambarsAuthRequest;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.core5.ssl.SSLContextBuilder;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;


import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class JambarsService {

    @Value("${jambars.gateway.url}")
    private String gatewayUrl;

    @Value("${jambars.auth.username}")
    private String username;

    @Value("${jambars.auth.password}")
    private String password;

    @Value("${jambars.auth.application}")
    private String application;

    private RestTemplate restTemplate;
    private String cachedToken;
    private List<PrestataireDto> cachedPrestataires;

    @PostConstruct
    public void init() {
        this.restTemplate = createInsecureRestTemplate();
        // Charger les prestataires au démarrage
        refreshPrestataireCache();
    }




    private RestTemplate createInsecureRestTemplate() {
        try {
            // 🔓 Construit un SSLContext qui fait confiance à tout
            SSLContext sslContext = SSLContextBuilder.create()
                    .loadTrustMaterial((X509Certificate[] chain, String authType) -> true)
                    .build();

            SSLConnectionSocketFactory sslSocketFactory =
                    new SSLConnectionSocketFactory(sslContext, NoopHostnameVerifier.INSTANCE);

            // 🔗 Registry avec notre factory SSL
            PoolingHttpClientConnectionManager connectionManager =
                    PoolingHttpClientConnectionManagerBuilder.create()
                            .setSSLSocketFactory(sslSocketFactory)
                            .build();

            CloseableHttpClient httpClient = HttpClients.custom()
                    .setConnectionManager(connectionManager)
                    .evictIdleConnections(TimeValue.ofSeconds(30))
                    .build();

            HttpComponentsClientHttpRequestFactory factory =
                    new HttpComponentsClientHttpRequestFactory(httpClient);
            factory.setConnectTimeout((int) Timeout.ofSeconds(30).toMilliseconds());
            factory.setReadTimeout((int) Timeout.ofSeconds(30).toMilliseconds());

            return new RestTemplate(factory);
        } catch (Exception e) {
            throw new RuntimeException("Erreur création RestTemplate", e);
        }
    }


    /**
     * Récupère un token d'authentification depuis Jambars
     */
    public String getToken() {
        if (cachedToken != null) {
            return cachedToken;
        }

        try {
            String authUrl = gatewayUrl + "/auth/login";

            JambarsAuthRequest authRequest = new JambarsAuthRequest();
            authRequest.setUsername(username);
            authRequest.setPassword(password);
            authRequest.setApplication(application);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<JambarsAuthRequest> request = new HttpEntity<>(authRequest, headers);

            ResponseEntity<JambarsAuthResponse> response = restTemplate.postForEntity(
                    authUrl,
                    request,
                    JambarsAuthResponse.class
            );

            if (response.getBody() != null && response.getBody().getData() != null) {
                cachedToken = response.getBody().getData().getAccessToken();
                log.info("✅ Token Jambars récupéré avec succès");
                return cachedToken;
            }

            throw new RuntimeException("Token response body is null");

        } catch (Exception e) {
            log.error("❌ Erreur récupération token Jambars : {}", e.getMessage());
            throw new RuntimeException("Échec récupération token Jambars", e);
        }
    }

    /**
     * Récupère la liste des prestataires avec leurs zones
     */
    public List<PrestataireDto> getPrestataires() {
        if (cachedPrestataires != null && !cachedPrestataires.isEmpty()) {
            return cachedPrestataires;
        }

        try {
            String token = getToken();
            String prestataireUrl = gatewayUrl + "/prestapay/sous-traitants/with-zones";

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<List<PrestataireDto>> response = restTemplate.exchange(
                    prestataireUrl,
                    HttpMethod.GET,
                    request,
                    new ParameterizedTypeReference<List<PrestataireDto>>() {}
            );

            cachedPrestataires = response.getBody() != null ? response.getBody() : new ArrayList<>();
            log.info("✅ {} prestataires chargés depuis Jambars", cachedPrestataires.size());
            return cachedPrestataires;

        } catch (Exception e) {
            log.error("❌ Erreur récupération prestataires : {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Rafraîchit le cache des prestataires
     */
    public void refreshPrestataireCache() {
        log.info("🔄 Rafraîchissement du cache des prestataires...");
        cachedToken = null;
        cachedPrestataires = null;
        getPrestataires();
    }

    /**
     * Recherche un prestataire exact basé sur la zone
     * Étape 1: match exact sur quartiers
     * Étape 2: match exact sur communes
     */
    public PrestataireMatch searchProviderExact(String zone) {
        if (zone == null || zone.trim().isEmpty()) {
            return null;
        }

        String zoneClean = zone.trim().toLowerCase();
        List<PrestataireDto> prestataires = getPrestataires();

        if (prestataires.isEmpty()) {
            log.warn("⚠️ Aucun prestataire chargé, impossible de rechercher");
            return null;
        }

        // Étape 1 : match exact sur quartiers
        for (PrestataireDto presta : prestataires) {
            if (presta.getQuartiers() != null) {
                for (String quartier : presta.getQuartiers()) {
                    if (quartier != null && zoneClean.equals(quartier.trim().toLowerCase())) {
                        log.debug("✅ Prestataire trouvé (quartier) : {} pour zone {}", presta.getNom(), quartier);
                        return PrestataireMatch.builder()
                                .nom(presta.getNom())
                                .zone(quartier)
                                .type("quartier")
                                .build();
                    }
                }
            }
        }

        // Étape 2 : match exact sur communes
        for (PrestataireDto presta : prestataires) {
            if (presta.getCommunes() != null) {
                for (String commune : presta.getCommunes()) {
                    if (commune != null && zoneClean.equals(commune.trim().toLowerCase())) {
                        log.debug("✅ Prestataire trouvé (commune) : {} pour zone {}", presta.getNom(), commune);
                        return PrestataireMatch.builder()
                                .nom(presta.getNom())
                                .zone(commune)
                                .type("commune")
                                .build();
                    }
                }
            }
        }

        log.debug("ℹ️ Aucun prestataire trouvé pour la zone : {}", zone);
        return null;
    }
}

