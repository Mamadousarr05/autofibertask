package com.sonatel.starter.service;




import com.sonatel.starter.model.Intervention;
import com.sonatel.starter.model.InterventionStep;
import com.sonatel.starter.model.dto.ImportResultDto;
import com.sonatel.starter.model.dto.SenpilproSubscriptionDto;
import com.sonatel.starter.model.dto.SyncResultDto;
import com.sonatel.starter.repository.InterventionRepository;
import com.sonatel.starter.repository.InterventionStepRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class InterventionDataService {

    private final InterventionRepository interventionRepository;

    private final ElasticsearchService elasticsearchService;
    private final InterventionStepRepository interventionStepRepository;
    private final SenpilproIntegrationService senpilproService;
   // private final MailService mailService;
   @Value("${batch.size:20}")
   private int batchSize;
    // ===== Import depuis Elasticsearch =====

    public ImportResultDto importExternalDataWithScroll() {
        log.info("🚀 Démarrage import Elasticsearch");
        return elasticsearchService.importExternalDataWithScroll();
    }

    // ===== Nouvelles interventions vers Senpilpro =====

    public SyncResultDto nouvelleInterventionsToSenpilpro() {
        log.info("📤 Envoi des nouvelles interventions vers Senpilpro");

        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<Intervention> interventions = interventionRepository.findByCreationDateBetween(today, tomorrow);

        // Filtrer les interventions éligibles
        List<Intervention> eligible = interventions.stream()
                .filter(i -> (i.getStatus() == null || i.getStatus().isEmpty())
                        && i.getIntervenant() != null
                        && !i.getIntervenant().equals("CAP")
                        && !i.getIntervenant().equals("Prestataire suivant le Zoning"))
                .collect(Collectors.toList());

        log.info("📊 {} interventions éligibles trouvées", eligible.size());

        // TODO: Formater et envoyer vers Senpilpro
        // Implémenter l'envoi via SenpilproIntegrationService

        return SyncResultDto.builder()
                .success(true)
                .updatedCount(eligible.size())
                .build();
    }

    // ===== Affectation vers Senpilpro =====

    public SyncResultDto affectationInterventionsToSenpilpro() {
        log.info("🎯 Affectation des interventions vers Senpilpro");

        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<Intervention> all = interventionRepository.findByCreationDateBetween(today, tomorrow);

        List<Intervention> filtered = all.stream()
                .filter(i -> "VA".equals(i.getStatus())
                        && i.getIntervenant() != null
                        && !i.getIntervenant().isEmpty()
                        && !i.getIntervenant().equals("CAP")
                        && !i.getIntervenant().equals("Prestataire suivant le Zoning"))
                .collect(Collectors.toList());

        int totalVA = (int) all.stream().filter(i -> "VA".equals(i.getStatus())).count();
        int toAffect = 0;
        int statusDifferent = 0;

        List<Intervention> verified = new ArrayList<>();

        for (Intervention intervention : filtered) {
            String ndem = intervention.getNdem();
            if (ndem == null || ndem.trim().isEmpty()) continue;

            SenpilproSubscriptionDto external = senpilproService.fetchSubscriptionByNdem(ndem);

            if (external == null || "VA".equals(external.getStatus())) {
                verified.add(intervention);
                if ("VA".equals(intervention.getStatus())) {
                    toAffect++;
                }
                log.info("🟢 À affecter : NDEM={} (statusSenpil={})",
                        ndem, external != null ? external.getStatus() : "NON_PRESENT");
            } else {
                statusDifferent++;
                log.info("🛑 Ignoré : NDEM={} status={} ≠ VA", ndem, external.getStatus());
            }
        }

        // Synchroniser avec Senpilpro
        int synced = senpilproService.syncInterventionsToSenpilpro(verified);

        log.info("📦 Total à envoyer : {}", verified.size());
        log.info("🧮 Total VA dans la base aujourd'hui : {}", totalVA);
        log.info("✅ Total VA affectées : {}", toAffect);
        log.info("⛔ Total ignorées (status ≠ VA dans Senpil) : {}", statusDifferent);

        return SyncResultDto.builder()
                .success(true)
                .updatedCount(synced)
                .vaRecupere(totalVA)
                .vaAffectees(toAffect)
                .statusDifferentCount(statusDifferent)
                .build();
    }

    // ===== MAJ depuis Senpilpro =====

//    public SyncResultDto updateInterventionsFromSenpilpro() {
//        log.info("🔄 Mise à jour des interventions depuis Senpilpro");
//
//       // List<Intervention> localInterventions = interventionRepository.findByStatusNot("MSV");
//        List<Intervention> localInterventions = interventionRepository.findWithEmptyOrNullStatus();
//
//
//        List<Long> updatedIds = new ArrayList<>();
//        int updatedCount = 0;
//
//        for (Intervention local : localInterventions) {
//            String legacyId = local.getNdem();
//            if (legacyId == null) continue;
//
//            try {
//                SenpilproSubscriptionDto external = senpilproService.fetchSubscriptionByNdem(legacyId);
//                if (external == null) continue;
//
//                boolean statusMessageOK = external.getStatusMessage() != null &&
//                        (external.getStatusMessage().toLowerCase().contains("succes") ||
//                                external.getStatusMessage().toLowerCase().contains("sucessful"));
//
//                // Préparer les données de mise à jour
//                boolean shouldUpdate = !Objects.equals(local.getStatus(), external.getStatus()) ||
//                        !Objects.equals(local.getContactNumber(), external.getContactNumber()) ||
//                        !Objects.equals(local.getCommentaire1Rotl(), external.getCommentaire1Rotl());
//
//                if (shouldUpdate) {
//                    boolean statusChanged = !Objects.equals(local.getStatus(), external.getStatus());
//
//                    // Mise à jour de l'intervention
//                    local.setStatus(external.getStatus());
//                    local.setContactNumber(external.getContactNumber());
//                    local.setCommentaire1Rotl(external.getCommentaire1Rotl());
//                    local.setMotifCommentRotl(external.getMotifCommentRotl());
//                    local.setNameClient(external.getName());
//                    local.setMessageGoPov(external.getMessageGoPov());
//                    local.setStatusMessage(external.getStatusMessage());
//                    local.setCustomerLatitude(String.valueOf(external.getCustomerLatitude()));
//                    local.setCustomerLongitude(String.valueOf(external.getCustomerLongitude()));
//                    local.setPhoneNumber(external.getPhoneNumber());
//                    local.setZone(external.getZone());
//                    local.setEtatValidation(statusMessageOK);
//                    local.setSubcontractTeamName(external.getSubcontractTeamName());
//                    local.setTechnicianName(external.getTechnicianName());
//                    local.setPaye(external.getPaye());
//
//                    // Cas particuliers
//                    if ("BLQ".equals(external.getStatus()) || "RST".equals(external.getStatus()) || "SUR".equals(external.getStatus())) {
//                        local.setStatusCap("En attente");
//                    }
//
//                    if ("VA".equals(external.getStatus()) || "PEST".equals(external.getStatus()) ||
//                            "TIA".equals(external.getStatus()) || "INT".equals(external.getStatus()) ||
//                            "RIT".equals(external.getStatus()) || "SRIT".equals(external.getStatus())) {
//                        local.setCommentaire1Rotl("");
//                        local.setMotifCommentRotl("");
//                    }
//
//                    interventionRepository.save(local);
//
//                    // Créer step si changement de statut
//                    if (statusChanged) {
//                        createInterventionStep(local, external);
//                    }
//
//                    updatedCount++;
//                    updatedIds.add(local.getId());
//                }
//
//            } catch (Exception e) {
//                log.warn("⚠️ Intervention {} ignorée: {}", local.getNdem(), e.getMessage());
//            }
//        }
//
//        log.info("✅ {} interventions mises à jour", updatedCount);
//
//        return SyncResultDto.builder()
//                .success(true)
//                .updatedCount(updatedCount)
//                .updatedIds(updatedIds)
//                .build();
//    }

    /**
     * 🔄 Mise à jour batchée des interventions depuis SenpilPro
     */


    public SyncResultDto updateInterventionsFromSenpilproBatch() {
        log.info("🔄 Démarrage batch MAJ interventions depuis SenpilPro...");

        List<Intervention> locals = interventionRepository.findAll();
        if (locals.isEmpty()) {
            log.info("✅ Aucune intervention à mettre à jour");
            return SyncResultDto.builder().success(true).updatedCount(0).build();
        }

        List<String> ndems = locals.stream()
                .map(Intervention::getNdem)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        List<Long> updatedIds = new ArrayList<>();
        int updatedCount = 0;

        for (int i = 0; i < ndems.size(); i += batchSize) {
            List<String> batch = ndems.subList(i, Math.min(i + batchSize, ndems.size()));
            List<SenpilproSubscriptionDto> externals = senpilproService.fetchSubscriptionsByNdemBatch(batch);

            if (externals.isEmpty()) continue;

            Map<String, SenpilproSubscriptionDto> externalMap = externals.stream()
                    .filter(e -> e.getLegacyId() != null)
                    .collect(Collectors.toMap(SenpilproSubscriptionDto::getLegacyId, e -> e, (a, b) -> a));

            for (Intervention local : locals) {
                String legacyId = local.getNdem();
                if (legacyId == null || !externalMap.containsKey(legacyId)) continue;

                SenpilproSubscriptionDto external = externalMap.get(legacyId);
                boolean shouldUpdate = !Objects.equals(local.getStatus(), external.getStatus()) ||
                        !Objects.equals(local.getCommentaire1Rotl(), external.getCommentaire1Rotl());

                if (shouldUpdate) {
                    boolean statusChanged = !Objects.equals(local.getStatus(), external.getStatus());

                    local.setStatus(external.getStatus());
                    local.setCommentaire1Rotl(external.getCommentaire1Rotl());
                    local.setMotifCommentRotl(external.getMotifCommentRotl());
                    local.setZone(external.getZone());
                    local.setTechnicianName(external.getTechnicianName());
                    local.setSubcontractTeamName(external.getSubcontractTeamName());
                    local.setStatusMessage(external.getStatusMessage());
                    local.setEtatValidation(
                            external.getStatusMessage() != null &&
                                    (external.getStatusMessage().toLowerCase().contains("succes") ||
                                            external.getStatusMessage().toLowerCase().contains("success"))
                    );

                    interventionRepository.save(local);

                    if (statusChanged) {
                        createInterventionStep(local, external);
                    }

                    updatedCount++;
                    updatedIds.add(local.getId());
                }
            }
        }

        log.info("🎯 Total interventions mises à jour : {}", updatedCount);
        return SyncResultDto.builder()
                .success(true)
                .updatedCount(updatedCount)
                .updatedIds(updatedIds)
                .build();
    }

    // ===== MAJ interventions VA =====

    public SyncResultDto updateVAInterventionsFromSenpilpro() {
        log.info("🔄 MAJ des interventions avec status vide ou VA");

        List<Intervention> interventions = interventionRepository.findInterventionsWithEmptyOrVAStatus();
        int updatedCount = 0;
        List<Long> updatedIds = new ArrayList<>();

        for (Intervention intervention : interventions) {
            if (intervention.getNdem() == null) continue;

            try {
                SenpilproSubscriptionDto external = senpilproService.fetchSubscriptionByNdem(intervention.getNdem());
                if (external == null) continue;

                intervention.setStatus(external.getStatus());
                intervention.setCommentaire1Rotl(external.getCommentaire1Rotl());
                intervention.setMotifCommentRotl(external.getMotifCommentRotl());

                interventionRepository.save(intervention);

                updatedCount++;
                updatedIds.add(intervention.getId());
                log.info("✅ Intervention {} mise à jour", intervention.getNdem());

            } catch (Exception e) {
                log.warn("⚠️ Intervention {} ignorée: {}", intervention.getNdem(), e.getMessage());
            }
        }

        log.info("✅ {} interventions mises à jour", updatedCount);

        return SyncResultDto.builder()
                .success(true)
                .updatedCount(updatedCount)
                .updatedIds(updatedIds)
                .build();
    }

    public SyncResultDto updateVAInterventionsFromSenpilproBatch() {
        log.info("▶️ Début MAJ forcée des statuts des interventions depuis SenpilPro (mode batch)");

        int updatedCount = 0;
        List<Long> updatedIds = new ArrayList<>();

        try {
            List<Intervention> allInterventions = interventionRepository.findAll();

            if (allInterventions.isEmpty()) {
                log.info("✅ Aucune intervention trouvée en base");
                return SyncResultDto.builder().success(true).updatedCount(0).build();
            }

            List<String> ndems = allInterventions.stream()
                    .map(Intervention::getNdem)
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .collect(Collectors.toList());

            int batchSize = 20;
            log.info("📦 {} NDEM à synchroniser (par batch de {})", ndems.size(), batchSize);

            // ✅ Boucle batch par batch
            for (int batchIndex = 0; batchIndex < ndems.size(); batchIndex += batchSize) {
                List<String> batch = ndems.subList(batchIndex, Math.min(batchIndex + batchSize, ndems.size()));
                Set<String> batchSet = batch.stream().map(String::trim).collect(Collectors.toSet());

                log.info("🚀 Traitement batch {}/{} ({} NDEM)",
                        (batchIndex / batchSize) + 1,
                        (int) Math.ceil((double) ndems.size() / batchSize),
                        batch.size());

                // 🔹 Appel SenpilPro
                List<SenpilproSubscriptionDto> externals = senpilproService.fetchSubscriptionsByNdemBatch(batch);
                if (externals == null || externals.isEmpty()) {
                    log.warn("⚠️ Aucun résultat renvoyé pour le batch {}", batch);
                    continue;
                }

                // 🔹 Indexer par legacyId
                Map<String, SenpilproSubscriptionDto> externalMap = externals.stream()
                        .filter(e -> e.getLegacyId() != null)
                        .collect(Collectors.toMap(
                                e -> e.getLegacyId().trim(),
                                e -> e,
                                (a, b) -> a
                        ));

                // ⚙️ Ne traiter que les interventions du batch courant
                List<Intervention> batchInterventions = allInterventions.stream()
                        .filter(i -> i.getNdem() != null && batchSet.contains(i.getNdem().trim()))
                        .collect(Collectors.toList());

                log.info("📍 {} interventions locales trouvées pour ce batch", batchInterventions.size());

                // ✅ Parcourir uniquement ce sous-ensemble
                for (Intervention interv : batchInterventions) {
                    String ndem = interv.getNdem().trim();
                    SenpilproSubscriptionDto external = externalMap.get(ndem);

                    if (external == null) {
                        log.debug("⚠️ Aucun match trouvé pour NDEM={} dans le batch", ndem);
                        continue;
                    }

                    // 🔸 Priorité : status → etat
                    String externalStatus = external.getStatus();
                    if (externalStatus == null || externalStatus.trim().isEmpty()) {
                        externalStatus = external.getStatus();
                    }

                    if (externalStatus == null || externalStatus.trim().isEmpty()) {
                        log.debug("⚠️ Aucun status/état pour NDEM={}", ndem);
                        continue;
                    }

                    // 🔁 MAJ FORCÉE : remplacer même si identique
                    String old = interv.getStatus();
                    interv.setStatus(externalStatus);
                    interv.setCommentaire1Rotl(external.getCommentaire1Rotl());
                    interv.setMotifCommentRotl(external.getMotifCommentRotl());
                    interv.setZone(external.getZone());
                    interv.setIntervenant(external.getSubcontractTeamName());
                    interv.setTechnicianName(external.getTechnicianName());

                    interventionRepository.save(interv);
                    updatedCount++;
                    updatedIds.add(interv.getId());

                    log.info("✅ Intervention {} mise à jour : {} → {}", ndem, old, externalStatus);
                }

                log.info("✅ Fin batch {}/{} → {} MAJ cumulées",
                        (batchIndex / batchSize) + 1, (int) Math.ceil((double) ndems.size() / batchSize), updatedCount);
            }

            log.info("🎯 Total interventions mises à jour : {}", updatedCount);
            return SyncResultDto.builder()
                    .success(true)
                    .updatedCount(updatedCount)
                    .updatedIds(updatedIds)
                    .build();

        } catch (Exception e) {
            log.error("❌ Erreur lors de la MAJ batch : {}", e.getMessage(), e);
            return SyncResultDto.builder().success(false).build();
        }
    }


    // ===== MAJ Zoning =====

    public Map<String, Integer> updateZoneAndIntervenantFromPest() {
        log.info("🗺️ Mise à jour des zones et intervenants depuis référence");

        List<Intervention> toUpdate = interventionRepository.findByStatus("VA");
        List<Intervention> references = interventionRepository.findByStatusNot("PEST");

        int matched = 0;
        int updated = 0;

        for (Intervention intervention : toUpdate) {
            String[] sectionsTarget = extractSections(intervention.getAdresseInst());

            for (Intervention ref : references) {
                String[] sectionsRef = extractSections(ref.getAdresseInst());
                long commonCount = Arrays.stream(sectionsRef)
                        .filter(s -> Arrays.asList(sectionsTarget).contains(s))
                        .count();

                if (commonCount >= 2 && ref.getZone() != null && ref.getSubcontractTeamName() != null) {
                    matched++;

                    boolean shouldUpdate = !Objects.equals(intervention.getZone(), ref.getZone()) ||
                            !Objects.equals(intervention.getIntervenant(), ref.getSubcontractTeamName());

                    if (shouldUpdate) {
                        intervention.setZone(ref.getZone());
                        intervention.setZoneUppercase(ref.getZone());
                        intervention.setIntervenant(capitalize(ref.getSubcontractTeamName()));

                        interventionRepository.save(intervention);
                        updated++;

                        log.info("✅ Intervention {} mise à jour", intervention.getId());
                        log.info("   ➤ Nouvelle ZONE : {}", ref.getZone());
                        log.info("   ➤ Nouvel INTERVENANT : {}", capitalize(ref.getSubcontractTeamName()));
                    }

                    break;
                }
            }
        }

        log.info("🎯 {} interventions VA/vide matchées", matched);
        log.info("✅ {} interventions mises à jour", updated);

        return Map.of("matched", matched, "updated", updated);
    }

    // ===== MAJ dates de création =====

    public int updateAllCreationDatesToToday() {
        log.info("📅 Mise à jour des dates de création à aujourd'hui");
        return interventionRepository.updateAllCreationDates(LocalDateTime.now());
    }

    // ===== Méthodes utilitaires =====

    private void createInterventionStep(Intervention intervention, SenpilproSubscriptionDto external) {
        InterventionStep step = InterventionStep.builder()
                .intervention(intervention)
                .statusStep(external.getStatus())
                .commentairrotl1(external.getCommentaire1Rotl())
                .motifcommentairrotl(external.getMotifCommentRotl())
                .pretataire(capitalize(external.getSubcontractTeamName()))
                .tache("Néant")
                .actionDate(LocalDateTime.now())
                .build();

        interventionStepRepository.save(step);
    }

    private String[] extractSections(String adresse) {
        if (adresse == null) return new String[0];

        return Arrays.stream(adresse.split("!"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(this::normalize)
                .toArray(String[]::new);
    }

    private String normalize(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase();
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }

    /**
     * 🆕 Crée une nouvelle intervention dans SenpilPro
     */
    public SyncResultDto nouvelleInterventionUniqueToSenpilpro(Intervention intervention) {
        try {
            log.info("📤 Envoi d'une nouvelle intervention unique vers SenpilPro : NDEM={}", intervention.getNdem());

            // Sauvegarder localement si pas déjà en base
            Intervention saved = interventionRepository.findByNdem(intervention.getNdem())
                    .orElseGet(() -> interventionRepository.save(intervention));

            int synced = senpilproService.syncInterventionToSenpilpro(saved);

            log.info("✅ Intervention {} créée dans SenpilPro", saved.getNdem());

            return SyncResultDto.builder()
                    .success(true)
                    .updatedCount(synced)
                    .updatedIds(List.of(saved.getId()))
                    .build();

        } catch (Exception e) {
            log.error("❌ Erreur lors de la création dans SenpilPro", e);
            return SyncResultDto.builder().success(false).build();
        }
    }

    /**
     * 🎯 Affecte une seule intervention existante vers SenpilPro
     */
    public SyncResultDto affectationInterventionUniqueToSenpilpro(Intervention intervention) {
        try {
            log.info("🎯 Affectation intervention unique NDEM={} vers SenpilPro", intervention.getNdem());

            // Vérifier si l'intervention existe localement
            Intervention local = interventionRepository.findByNdem(intervention.getNdem())
                    .orElseGet(() -> interventionRepository.save(intervention));

            // Vérifier dans Senpil s’il existe déjà
            SenpilproSubscriptionDto external = senpilproService.fetchSubscriptionByNdem(local.getNdem());

            // 🚨 On bloque uniquement si l’intervention existe ET que son status ≠ null ET ≠ "VA"
            if (external != null && external.getStatus() != null && !"VA".equalsIgnoreCase(external.getStatus())) {
                log.warn("⚠️ Intervention {} non affectée (status externe = {})", local.getNdem(), external.getStatus());
                return SyncResultDto.builder().success(false).build();
            }

            // 💥 Sinon, on peut envoyer l’intervention vers Senpil
            boolean sent = senpilproService.syncInterventionToSenpilproUnique(local);

            if (sent) {
                log.info("✅ Intervention {} affectée dans SenpilPro", local.getNdem());
                return SyncResultDto.builder()
                        .success(true)
                        .updatedCount(1)
                        .updatedIds(List.of(local.getId()))
                        .build();
            } else {
                log.warn("⚠️ Intervention {} non envoyée vers SenpilPro", local.getNdem());
                return SyncResultDto.builder().success(false).build();
            }

        } catch (Exception e) {
            log.error("❌ Erreur lors de l'affectation vers SenpilPro", e);
            return SyncResultDto.builder().success(false).build();
        }
    }
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void tenterAffectationAvecRetryAsync(Intervention intervention) {
        int maxTentatives = 3;
        int intervalMinutes = 2;
        String ndem = intervention.getNdem();

        for (int tentative = 1; tentative <= maxTentatives; tentative++) {
            try {
                // 🔁 Toujours recharger l'intervention depuis la base
                Intervention local = interventionRepository.findByNdem(ndem)
                        .orElse(intervention);
                Integer currentTentatives = local.getTentativesAffectation() == null
                        ? 0 : local.getTentativesAffectation();

                log.info("🎯 Tentative n°{} (avant incrément={}) pour NDEM={}",
                        tentative, currentTentatives, ndem);

                SyncResultDto result = affectationInterventionUniqueToSenpilpro(local);

                if (result != null && Boolean.TRUE.equals(result.isSuccess())) {
                    local.setTentativesAffectation(0);
                    interventionRepository.saveAndFlush(local);
                    log.info("✅ Affectation réussie à la tentative n°{} pour NDEM={}", tentative, ndem);
                    return;
                }

                // ❌ Échec : incrémentation du compteur
                currentTentatives++;
                local.setTentativesAffectation(currentTentatives);
                interventionRepository.saveAndFlush(local);

                log.warn("⚠️ Tentative n°{} échouée pour NDEM={} (compteur={})", tentative, ndem, currentTentatives);

                if (currentTentatives >= maxTentatives) {
                    log.error("🗑️ Suppression de l’intervention NDEM={} après {} tentatives échouées", ndem, currentTentatives);
                    interventionRepository.delete(local);
                    return;
                }

                log.info("⏳ Nouvelle tentative dans {} minutes pour NDEM={}", intervalMinutes, ndem);
                Thread.sleep(intervalMinutes * 60 * 1000L);

            } catch (Exception e) {
                log.error("❌ Erreur tentative {} pour NDEM={} : {}", tentative, ndem, e.getMessage());
            }
        }
    }


}
