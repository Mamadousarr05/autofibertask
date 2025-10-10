package com.sonatel.autofibertask.scheduler;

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

            // Incrément du compteur
            intervention.setTentativesAffectation(intervention.getTentativesAffectation() + 1);
            interventionRepository.save(intervention);

            // Tentative d’affectation
            Optional <SenpilproSubscriptionDto> optionalSenpilproSubscriptionDto= senpilproService.affecter(intervention);
if (optionalSenpilproSubscriptionDto.isPresent()) {
    interventionRepository.save(intervention);
    log.info("✅ Affectation tentée pour NDEM={} (tentative #{})",
            ndem, intervention.getTentativesAffectation());
}else {
    if (intervention.getTentativesAffectation() >= maxRetries) {
        interventionRepository.delete(intervention);
        throw new JobExecutionException(new Exception(), true); // true = refire le job selon la stratégie Quartz

    }
}


        } catch (Exception e) {
            if (intervention.getTentativesAffectation() >= maxRetries) {
                interventionRepository.delete(intervention);
                throw new JobExecutionException(e, true); // true = refire le job selon la stratégie Quartz
            }else {
                try {
                    interventionService.plannifierAffectation(intervention);
                } catch (SchedulerException ex) {
                    throw new JobExecutionException(e, true); // true = refire le job selon la stratégie Quartz
                }
            }
            log.error("⚠️ Erreur lors de l’affectation pour NDEM={}: {}", ndem, e.getMessage(), e);
            throw new JobExecutionException(e, true); // true = refire le job selon la stratégie Quartz
        }
    }
}
