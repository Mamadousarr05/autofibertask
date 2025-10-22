package com.sonatel.autofibertask.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonatel.autofibertask.model.EvolutionDemande;
import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.repository.InterventionRepository;
import com.sonatel.autofibertask.scheduler.AffectationJob;
import com.sonatel.autofibertask.service.InterventionService;
import com.sonatel.autofibertask.service.SenpilproService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class InterventionServiceImpl implements InterventionService {

    private final InterventionRepository interventionRepository;
    private final SenpilproService senpilproService;
    private final ObjectMapper objectMapper;
    // Injecté via Spring
    private final Scheduler scheduler;

    @Override
    public void processIntervention(Map<String, Object> source) {
        try {
            String ndem = String.valueOf(source.get("NDEM"));
            if (ndem == null || ndem.trim().isEmpty()) {
                log.warn("⚠️ Intervention ignorée : pas de NDEM ({})", source);
                return;
            }

            Optional<Intervention> existingOpt = interventionRepository.findByNdem(ndem);
            if (existingOpt.isPresent()) {
                log.info("ℹ️ Intervention déjà existante : NDEM={}", ndem);
                return;
            }

            // Création locale
            Intervention intervention = mapToIntervention(source);
            intervention.setEvolutionDemande(EvolutionDemande.CREATED_LOCAL);
            intervention.setTentativesAffectation(0);
            interventionRepository.save(intervention);
            log.info("✅ Nouvelle intervention insérée localement : NDEM={}", ndem);

            // Création dans Senpil
            senpilproService.create(intervention);
            try {
               plannifierAffectation(intervention);

            } catch (Exception plannificationError) {
                log.error("⚠️ Plannification affectation error: {}", ndem, plannificationError.getMessage());
                interventionRepository.delete(intervention);

            }

        } catch (Exception e) {
            log.error("❌ Erreur lors du traitement de la demande : {}", e.getMessage(), e);
        }
    }
    @Override
//    public void plannifierAffectation(Intervention intervention) throws SchedulerException {
//
//        // Planification du job
//        JobDetail jobDetail = JobBuilder.newJob(AffectationJob.class)
//                .withIdentity("affectation_" + intervention.getNdem(), "interventions")
//                .usingJobData("ndem", intervention.getNdem())
//                .usingJobData("maxRetries", 3-intervention.getTentativesAffectation()) // max retry
//                .storeDurably()
//                .build();
//
//        Trigger trigger = TriggerBuilder.newTrigger()
//                .forJob(jobDetail)
//                .startAt(DateBuilder.futureDate(2, DateBuilder.IntervalUnit.MINUTE)) // 5 minutes après
//                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
//                        .withMisfireHandlingInstructionFireNow())
//                .build();
//
//        scheduler.scheduleJob(jobDetail, trigger);
//        log.info("⏱ Job Quartz planifié pour affectation NDEM={} dans 2 minutes", intervention.getNdem());
//    }
    public void plannifierAffectation(Intervention intervention) throws SchedulerException {
        JobDetail jobDetail = JobBuilder.newJob(AffectationJob.class)
                .withIdentity("affectation_" + intervention.getNdem() + "_t" + System.currentTimeMillis(), "interventions")
                .usingJobData("ndem", intervention.getNdem())
                .usingJobData("maxRetries", 3)
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .startAt(DateBuilder.futureDate(2, DateBuilder.IntervalUnit.MINUTE)) // 2 minutes après
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withMisfireHandlingInstructionFireNow())
                .build();

        // ✅ Quartz attend un Set de triggers
        scheduler.scheduleJob(jobDetail, Set.of(trigger), true);

        log.info("⏱ Nouvelle planification Quartz pour NDEM={} (tentative #{}) dans 2 minutes",
                intervention.getNdem(), intervention.getTentativesAffectation());
    }

    private Intervention mapToIntervention(Map<String, Object> source) {
        String tache = getString(source, "TACHE");

        return Intervention.builder()
                .ndem(getString(source, "NDEM"))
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
                .tache(tache)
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
                .intervenant(getString(source, "INTERVENANT"))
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

    private String buildNomComplet(Map<String, Object> source) {
        String nom = getString(source, "NOM");
        String prenom = getString(source, "PRENOM");

        if (nom == null && prenom == null) return null;

        StringBuilder result = new StringBuilder();
        if (nom != null && !nom.trim().isEmpty()) result.append(nom.trim());
        if (prenom != null && !prenom.trim().isEmpty()) {
            if (result.length() > 0) result.append(" ");
            result.append(prenom.trim());
        }
        return result.length() > 0 ? result.toString() : null;
    }
}
