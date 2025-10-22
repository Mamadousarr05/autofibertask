package com.sonatel.autofibertask.scheduler;

import com.sonatel.autofibertask.model.EvolutionDemande;
import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;
import com.sonatel.autofibertask.repository.InterventionRepository;
import com.sonatel.autofibertask.service.InterventionService;
import com.sonatel.autofibertask.service.SenpilproService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.SchedulerException;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class AffectationJob extends QuartzJobBean {

    private final InterventionRepository interventionRepository;
    private final SenpilproService senpilproService;
    private final InterventionService interventionService;

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        String ndem = context.getMergedJobDataMap().getString("ndem");
        int maxRetries = context.getMergedJobDataMap().getInt("maxRetries");

        Optional<Intervention> interventionOpt = interventionRepository.findByNdem(ndem);
        if (interventionOpt.isEmpty()) {
            log.warn("⚠️ Intervention non trouvée pour NDEM={}", ndem);
            return;
        }

        Intervention intervention = interventionOpt.get();

        try {
            if (intervention.getTentativesAffectation() >= maxRetries) {
                log.warn("❌ Nombre max de retries atteint pour NDEM={}", ndem);
                return;
            }

            // 🔢 Incrémenter et sauvegarder
            intervention.setTentativesAffectation(intervention.getTentativesAffectation() + 1);
            interventionRepository.save(intervention);

            log.info("▶️ Tentative d’affectation #{}/{} pour NDEM={}",
                    intervention.getTentativesAffectation(), maxRetries, ndem);

            // 🚀 Tentative d’affectation
            Optional<Intervention> optionalDto = senpilproService.affecter(intervention);

            if (optionalDto.isPresent()) {
                // ✅ Succès
                log.info("✅ Affectation réussie pour NDEM={} (tentative #{})",
                        ndem, intervention.getTentativesAffectation());
                intervention.setEvolutionDemande(EvolutionDemande.ASSIGNED_SENPIL);
                interventionRepository.save(intervention);

            } else {
                // ❌ Échec, on replanifie si pas au max
                if (intervention.getTentativesAffectation() < maxRetries) {
                    log.warn("⚠️ Échec affectation NDEM={} — replanification dans 2 minutes (tentative #{})",
                            ndem, intervention.getTentativesAffectation());
                    try {
                        interventionService.plannifierAffectation(intervention);
                    } catch (SchedulerException se) {
                        log.error("🚫 Erreur Quartz lors de la replanification de NDEM={}: {}", ndem, se.getMessage());
                    }
                } else {
                    log.error("❌ Nombre maximum de tentatives ({}) atteint pour NDEM={}, suppression.",
                            maxRetries, ndem);
                    interventionRepository.delete(intervention);
                }
            }

        } catch (Exception e) {
            // ⚠️ Gestion des exceptions imprévues
            log.error("❌ Erreur inattendue pour NDEM={} : {}", ndem, e.getMessage(), e);
            try {
                if (intervention.getTentativesAffectation() < maxRetries) {
                    interventionService.plannifierAffectation(intervention);
                    log.info("⏱ Nouvelle tentative planifiée pour NDEM={} après erreur", ndem);
                } else {
                    log.error("🚫 Suppression après {} tentatives pour NDEM={}", maxRetries, ndem);
                    interventionRepository.delete(intervention);
                }
            } catch (SchedulerException ex) {
                log.error("⚠️ Impossible de replanifier l’affectation NDEM={} : {}", ndem, ex.getMessage());
            }
        }
    }

}
