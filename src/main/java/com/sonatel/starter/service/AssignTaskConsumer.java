package com.sonatel.starter.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.starter.model.EvolutionDemande;
import com.sonatel.starter.model.Intervention;
import com.sonatel.starter.model.dto.SenpilproInterventionDto;
import com.sonatel.starter.model.dto.SenpilproSubscriptionDto;
import com.sonatel.starter.model.dto.SyncResultDto;
import com.sonatel.starter.repository.InterventionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssignTaskConsumer {
    @Autowired
    private final InterventionRepository interventionRepository;
    private final InterventionDataService interventionDataService;
    private final SenpilproIntegrationService senpilproIntegrationService;
    private final ObjectMapper objectMapper; // ✅ Injecté par Spring Boot automatiquement

    @KafkaListener(topics = "test", groupId = "my-group")
    public void listen(String message) {
        //log.info("📥 Message reçu depuis Kafka: {}", message);
        try {
            // Si message = un seul objet JSON { ... }
                Map<String, Object> single = objectMapper.readValue(message, new TypeReference<Map<String, Object>>() {});
                processIntervention(single);


        } catch (Exception e) {
            log.error("❌ Erreur lors du traitement du message Kafka", e);
        }
    }
//    public void processIntervention(Map<String, Object> source) {
//        try {
//            String ndem = String.valueOf(source.get("NDEM"));
//
//            if (ndem == null || ndem.trim().isEmpty()) {
//                log.warn("⚠️ Intervention ignorée : pas de NDEM ({})", source);
//                return;
//            }
//
//            Optional<Intervention> existingOpt = interventionRepository.findByNdem(ndem);
//
//            if (existingOpt.isPresent()) {
////                // 🔄 Mise à jour
////                Intervention intervention = existingOpt.get();
////
////                intervention.setEtat(getString(source, "ETAT"));
////
////                interventionRepository.save(intervention);
////                log.info("📝 Intervention mise à jour : NDEM={}", ndem);
//            } else {
//                // ➕ Création nouvelle
//                Intervention intervention = mapToIntervention(source);
//                intervention.setEvolutionDemande(EvolutionDemande.CREATED_LOCAL);
//                interventionRepository.save(intervention);
//                log.info("✅ Nouvelle intervention insérée : NDEM={}", ndem);
//               // interventionDataService.nouvelleInterventionUniqueToSenpilpro(intervention);
//               // interventionDataService.affectationInterventionUniqueToSenpilpro(intervention);
//
//
//            }
//
//        } catch (Exception e) {
//            log.error("❌ Erreur lors du traitement de la demande : {}", e.getMessage(), e);
//        }
//    }

public void processIntervention(Map<String, Object> source) {
    try {
        String ndem = String.valueOf(source.get("NDEM"));
        if (ndem == null || ndem.trim().isEmpty()) {
            log.warn("⚠️ Intervention ignorée : pas de NDEM ({})", source);
            return;
        }

        Optional<Intervention> existingOpt = interventionRepository.findByNdem(ndem);
        Intervention intervention;

        if (existingOpt.isPresent()) {
           // log.info("ℹ️ Intervention déjà existante : NDEM={}", ndem);
            return;
        }

        // ➕ Création locale
        intervention = mapToIntervention(source);
        intervention.setEvolutionDemande(EvolutionDemande.CREATED_LOCAL);
        intervention.setTentativesAffectation(0); // initialiser à 0
        interventionRepository.save(intervention);
        log.info("✅ Nouvelle intervention insérée localement : NDEM={}", ndem);

        // Étape 2️⃣ : Création dans Senpil
        try {
            interventionDataService.nouvelleInterventionUniqueToSenpilpro(intervention);
            intervention.setEvolutionDemande(EvolutionDemande.CREATED_SENPIL);
            interventionRepository.save(intervention);
            log.info("📤 Intervention envoyée à SenpilPro : NDEM={}", ndem);

            // Étape 3️⃣ : Lancer le retry d’affectation (asynchrone)
            interventionDataService.tenterAffectationAvecRetryAsync(intervention);

            // ⚠️ Pas de variable 'affectee' ici : le retry est asynchrone
            // Il mettra à jour/supprimera l’intervention en arrière-plan

            // Étape 4️⃣ : Vérification du statut distant Senpil
            SenpilproSubscriptionDto senpilData = senpilproIntegrationService.fetchSubscriptionByNdem(ndem);
            if (senpilData != null) {
                intervention.setStatus(senpilData.getStatus());

                if (senpilData.getStatus() != null && !"VA".equalsIgnoreCase(senpilData.getStatus())) {
                    intervention.setEvolutionDemande(EvolutionDemande.CLOSED);
                    log.info("✅ Intervention close dans Senpil : NDEM={} (status={})", ndem, senpilData.getStatus());
                } else {
                    log.info("ℹ️ Intervention encore active dans Senpil : NDEM={} (status={})", ndem, senpilData.getStatus());
                }

                interventionRepository.save(intervention);
            } else {
                log.warn("⚠️ Aucune donnée trouvée dans Senpil pour NDEM={}", ndem);
            }

        } catch (Exception senpilError) {
            log.error("⚠️ Erreur lors de l’envoi/affectation SenpilPro pour NDEM {} : {}", ndem, senpilError.getMessage());
        }

    } catch (Exception e) {
        log.error("❌ Erreur lors du traitement de la demande : {}", e.getMessage(), e);
    }
}


    private Intervention mapToIntervention(Map<String, Object> source) {
        // ✅ Récupérer l'intervenant avec logique Jambars

        // ✅ Déterminer la tâche (cas spécial CAP)
        String tache = getString(source, "TACHE");


        return Intervention.builder()
                .ndem(String.valueOf(source.get("NDEM")))
                .etat(getString(source, "ETAT"))
                .zone(getString(source, "ZONE"))
                .zoneUppercase(getString(source, "ZONE"))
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
                .intervenant(getString(source, "INTERVENANT")) // ✅ Utiliser l'intervenant déterminé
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

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? String.valueOf(value) : null;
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

}
