package com.sonatel.autofibertask.service;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.ImportResultDto;
import com.sonatel.autofibertask.model.dto.PrestataireMatch;
import com.sonatel.autofibertask.repository.InterventionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ElasticsearchService {

    @Autowired
    private final RestTemplate restTemplate;
    private final InterventionRepository interventionRepository;
    private final JambarsService jambarsService; // ✅ Injection du service Jambars
private final  KafkaProducerService kafkaProducerService;



    @Value("${elasticsearch.url}")
    private String elasticsearchUrl;

    @Value("${elasticsearch.username}")
    private String username;

    @Value("${elasticsearch.password}")
    private String password;
    //@Value("${elasticsearch.index}")
    @Value("prod_harmonisation_fibre2")
    private String index;

    @Value("${elasticsearch.scroll-timeout:5m}")
    private String scrollTimeout;

    @Value("${elasticsearch.batch-size:50}")
    private int batchSize;

    /**
     * Importe les données depuis Elasticsearch avec scroll
     */
    public ImportResultDto importExternalDataWithScroll() {
        int imported = 0;
        int skipped = 0;
        int errors = 0;

        try {
            // ✅ Charger les prestataires au début de l'import
            log.info("🔄 Chargement des prestataires depuis Jambars...");
            jambarsService.refreshPrestataireCache();

            // 1. Initialiser la requête scroll
            String scrollUrl = String.format("%s/%s/_search?scroll=%s",
                    elasticsearchUrl, index, scrollTimeout);

            HttpHeaders headers = createHeaders();

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("size", batchSize);
            requestBody.put("query", Map.of("match_all", Map.of()));

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    scrollUrl,
                    HttpMethod.POST,
                    request,
                    Map.class
            );

            String scrollId = (String) response.getBody().get("_scroll_id");
            Map<String, Object> hits = (Map<String, Object>) response.getBody().get("hits");
            List<Map<String, Object>> hitsList = (List<Map<String, Object>>) hits.get("hits");

            // 2. Traiter les données par batch
            while (!hitsList.isEmpty()) {
                log.info("📦 Traitement d'un batch de {} documents", hitsList.size());

                for (Map<String, Object> hit : hitsList) {
                    Map<String, Object> source = (Map<String, Object>) hit.get("_source");

                    try {
                        String ndem = String.valueOf(source.get("NDEM"));
                      // kafkaProducerService.sendMessage(source.toString());
                        Optional<Intervention> existing = interventionRepository.findByNdem(ndem);
                        if (existing.isPresent()) {
                            // Mise à jour si existant
                            Intervention intervention = existing.get();

                            // ✅ Appliquer la logique de prestataire
                            String intervenant = applyPrestataireLogic(source);
                            intervention.setIntervenant(intervenant);

                            // ✅ Cas spécial CAP
                            if ("CAP".equals(intervenant)) {
                                intervention.setTache("Changement de débit");
                            }

                            interventionRepository.save(intervention);
                            log.debug("📝 Intervention mise à jour pour NDEM = {}", ndem);
                            skipped++;
                            continue;
                        }

                        // Création nouvelle intervention
                             Intervention intervention = mapToIntervention(source);
                          interventionRepository.save(intervention);
                        imported++;

                    } catch (Exception e) {
                        log.error("❌ Erreur lors du traitement du NDEM {}: {}",
                                source.get("NDEM"), e.getMessage());
                        errors++;
                    }
                }

                // Pause pour éviter surcharge
                Thread.sleep(500);

                // 3. Requête suivante avec scroll
                String scrollNextUrl = String.format("%s/_search/scroll", elasticsearchUrl);

                Map<String, Object> scrollBody = new HashMap<>();
                scrollBody.put("scroll", scrollTimeout);
                scrollBody.put("scroll_id", scrollId);

                HttpEntity<Map<String, Object>> scrollRequest = new HttpEntity<>(scrollBody, headers);

                ResponseEntity<Map> scrollResponse = restTemplate.exchange(
                        scrollNextUrl,
                        HttpMethod.POST,
                        scrollRequest,
                        Map.class
                );

                scrollId = (String) scrollResponse.getBody().get("_scroll_id");
                hits = (Map<String, Object>) scrollResponse.getBody().get("hits");
                hitsList = (List<Map<String, Object>>) hits.get("hits");
            }

            log.info("✅ Import terminé: {} importés, {} ignorés, {} erreurs", imported, skipped, errors);

            return ImportResultDto.builder()
                    .imported(imported)
                    .skipped(skipped)
                    .errors(errors)
                    .message("Import réussi")
                    .build();

        } catch (Exception e) {
            log.error("❌ Erreur d'importation avec scroll: {}", e.getMessage(), e);
            throw new RuntimeException("Erreur d'importation: " + e.getMessage(), e);
        }
    }

    /**
     * ✅ Récupère les données depuis Elasticsearch et envoie chaque document brut dans Kafka
     */
    public ImportResultDto importExternalDataWithScrollkafka() {
        int imported = 0;
        int errors = 0;

        try {
            log.info("🔄 Début de récupération depuis Elasticsearch");

            String scrollUrl = String.format("%s/%s/_search?scroll=%s",
                    elasticsearchUrl, index, scrollTimeout);

            HttpHeaders headers = createHeaders();
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("size", batchSize);
            requestBody.put("query", Map.of("match_all", Map.of()));

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    scrollUrl, HttpMethod.POST, request, Map.class
            );

            String scrollId = (String) response.getBody().get("_scroll_id");
            Map<String, Object> hits = (Map<String, Object>) response.getBody().get("hits");
            List<Map<String, Object>> hitsList = (List<Map<String, Object>>) hits.get("hits");

            while (hitsList != null && !hitsList.isEmpty()) {
              //  log.info("📦 Récupération d'un batch de {} documents", hitsList.size());

                for (Map<String, Object> hit : hitsList) {
                    try {
                        Map<String, Object> source = (Map<String, Object>) hit.get("_source");

                        // ✅ Publier le document brut dans le topic "interventions"
                        kafkaProducerService.sendMessage(
                                new ObjectMapper().writeValueAsString(source)
                        );

                        imported++;
                    } catch (Exception e) {
                      //  log.error("❌ Erreur lors du traitement d’un document : {}", e.getMessage());
                        errors++;
                    }
                }

                // Pause légère
                Thread.sleep(300);

                // Scroll suivant
                String scrollNextUrl = String.format("%s/_search/scroll", elasticsearchUrl);
                Map<String, Object> scrollBody = new HashMap<>();
                scrollBody.put("scroll", scrollTimeout);
                scrollBody.put("scroll_id", scrollId);

                HttpEntity<Map<String, Object>> scrollRequest = new HttpEntity<>(scrollBody, headers);

                ResponseEntity<Map> scrollResponse = restTemplate.exchange(
                        scrollNextUrl, HttpMethod.POST, scrollRequest, Map.class
                );

                scrollId = (String) scrollResponse.getBody().get("_scroll_id");
                hits = (Map<String, Object>) scrollResponse.getBody().get("hits");
                hitsList = (List<Map<String, Object>>) hits.get("hits");
            }

            log.info("✅ Récupération terminée : {} docs envoyés, {} erreurs", imported, errors);

            return ImportResultDto.builder()
                    .imported(imported)
                    .skipped(0)
                    .errors(errors)
                    .message("Récupération terminée")
                    .build();

        } catch (Exception e) {
            log.error("❌ Erreur globale récupération ES : {}", e.getMessage(), e);
            throw new RuntimeException("Erreur récupération ES : " + e.getMessage(), e);
        }
    }

    private HttpHeaders createHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBasicAuth(username, password);
        return headers;
    }


    /**
     * ✅ Applique la logique de recherche de prestataire
     * - Si INTERVENANT = "Prestataire suivant le Zoning" → recherche par zone
     * - Sinon → retourne l'intervenant tel quel
     */
    private String applyPrestataireLogic(Map<String, Object> source) {
        String intervenant = extractIntervenant(source);
        String zone = getString(source, "ZONE");

        // Si intervenant = "Prestataire suivant le Zoning", chercher le prestataire exact
        if ("Prestataire suivant le Zoning".equals(intervenant)) {
            PrestataireMatch match = jambarsService.searchProviderExact(zone);

            if (match != null) {
                log.debug("🎯 Prestataire trouvé: {} pour zone {} (type: {})",
                        match.getNom(), match.getZone(), match.getType());
                return match.getNom();
            } else {
                log.debug("⚠️ Aucun prestataire trouvé pour zone: {}", zone);
                return null; // Ou return intervenant pour garder "Prestataire suivant le Zoning"
            }
        }

        return intervenant;
    }


    private String extractIntervenant(Map<String, Object> source) {
        Object intervenant = source.get("INTERVENANT");

        if (intervenant instanceof String) {
            return (String) intervenant;
        } else if (intervenant instanceof List) {
            List<?> list = (List<?>) intervenant;
            return list.stream()
                    .map(item -> item instanceof Map ? ((Map<?, ?>) item).get("nom") : item)
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.trim().isEmpty())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
        } else if (intervenant instanceof Map) {
            Object nom = ((Map<?, ?>) intervenant).get("nom");
            return nom != null ? String.valueOf(nom) : "";
        }

        return "";
    }

    private String extractPrestataire(Map<String, Object> source) {
        Object prestataire = source.get("PRESTATAIRE");

        if (prestataire instanceof List) {
            List<?> list = (List<?>) prestataire;
            return list.stream()
                    .filter(p -> p instanceof Map)
                    .map(p -> ((Map<?, ?>) p).get("nom"))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.trim().isEmpty())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
        } else if (prestataire instanceof Map) {
            Object nom = ((Map<?, ?>) prestataire).get("nom");
            return nom != null ? String.valueOf(nom) : "";
        }

        return "";
    }

    private Intervention mapToIntervention(Map<String, Object> source) {
        // ✅ Récupérer l'intervenant avec logique Jambars
        String intervenant = applyPrestataireLogic(source);

        // ✅ Déterminer la tâche (cas spécial CAP)
        String tache = getString(source, "TACHE");
        if ("CAP".equals(intervenant)) {
            tache = "Changement de débit";
            log.debug("🔧 TACHE changée en 'Changement de débit' pour INTERVENANT = CAP");
        }

        return Intervention.builder()
                .ndem(String.valueOf(source.get("NDEM")))
                .etat(getString(source, "ETAT"))
                .zone(getString(source, "ZONE"))
                .zoneUppercase(getString(source, "ZONE"))
                .prestataire(extractPrestataire(source))
                .sens(getString(source, "SENS_"))
                .commentaireRotl(getString(source, "COMMENTAIRE_ROT_L"))
                .marche(getString(source, "MARCHE"))
                .libelleCommentaire(getString(source, "LIBELLE_COMMENTAIRE"))
                .contactMobile(getString(source, "CONTACT_MOBILE"))
                .commandeClient(getString(source, "COMMANDE_CLIENT"))
                .coper(getString(source, "COPER"))
                .tache(tache) // ✅ Utiliser la tâche déterminée
                .newNd(getString(source, "NEW_ND"))
                .adresseInst(getString(source, "ADRESSE_INST"))
                .motifCommentRotl(getString(source, "MOTIF_COMMENT_ROTL"))
                .actionIntervention(getString(source, "ACTION_INTERVENTION"))
                .typeArticle(getString(source, "TYPE_ARTICLE"))
                .segment(getString(source, "SEGMENT"))
                .commentaire1Rotl(getString(source, "COMMENTAIRE1_ROTL"))
                .dateKro(getString(source, "DATE_KRO"))
                .dateVal(getString(source, "DATE_VAL"))
                .dateEnr(getString(source, "DATE_ENR"))
                .nom(buildNomComplet(source))
                .loginEnr(getString(source, "LOGIN_ENR"))
                .intervenant(intervenant) // ✅ Utiliser l'intervenant déterminé
                .creationDate(LocalDateTime.now())
                .viacc(getString(source, "VIACC"))
                .phoneNumber(getString(source, "phoneNumber"))
                .nameClient(getString(source, "nameClient"))
                .contactNumber(getString(source, "contactNumber"))
                .offer(getString(source, "offer"))
                .customerAddress(getString(source, "customerAddress"))
                .customerLatitude(getString(source, "customerLatitude"))
                .customerLongitude(getString(source, "customerLongitude"))
                .status(getString(source, "status"))
                .numeroDemande(getString(source, "numeroDemande"))
                .build();
    }

    /**
     * ✅ Construit le nom complet (NOM + PRENOM)
     */
    private String buildNomComplet(Map<String, Object> source) {
        String nom = getString(source, "NOM");
        String prenom = getString(source, "PRENOM");

        if (nom == null && prenom == null) {
            return null;
        }

        StringBuilder result = new StringBuilder();
        if (nom != null && !nom.trim().isEmpty()) {
            result.append(nom.trim());
        }
        if (prenom != null && !prenom.trim().isEmpty()) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(prenom.trim());
        }

        return result.length() > 0 ? result.toString() : null;
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? String.valueOf(value) : null;
    }
}