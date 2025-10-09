package com.sonatel.starter.service;



import com.sonatel.starter.model.CommandeType;
import com.sonatel.starter.model.Intervention;
import com.sonatel.starter.model.InterventionStep;
import com.sonatel.starter.model.dto.*;
import com.sonatel.starter.model.request.BulkUpdateRequest;
import com.sonatel.starter.model.request.InterventionCreateRequest;
import com.sonatel.starter.model.request.InterventionUpdateRequest;
import com.sonatel.starter.repository.CommandeRepository;
import com.sonatel.starter.repository.GestionDmRepository;
import com.sonatel.starter.repository.InterventionRepository;
import com.sonatel.starter.repository.InterventionStepRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.errors.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;





@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class InterventionService {

    private final InterventionRepository interventionRepository;
    private final InterventionStepRepository interventionStepRepository;
    private final GestionDmRepository gestionDmRepository;
    private final CommandeRepository commandeRepository;
    private final SenpilproIntegrationService senpilproService;

    // ===== CRUD Operations =====

    public InterventionResponse createIntervention(InterventionCreateRequest request) {
        log.info("Création d'une intervention pour NDEM: {}", request.getNdem());

        if (interventionRepository.existsByNdem(request.getNdem())) {
            throw new IllegalArgumentException("Une intervention avec ce NDEM existe déjà");
        }

        Intervention intervention = Intervention.builder()
                .ndem(request.getNdem())
                .etat(request.getEtat())
                .zone(request.getZone())
                .intervenant(request.getIntervenant())
                .tache(request.getTache())
                .adresseInst(request.getAdresseInst())
                .commandeClient(request.getCommandeClient())
                .newNd(request.getNewNd())
                .contactMobile(request.getContactMobile())
                .commentaire1Rotl(request.getCommentaire1Rotl())
                .motifCommentRotl(request.getMotifCommentRotl())
                .creationDate(LocalDateTime.now())
                .build();

        Intervention saved = interventionRepository.save(intervention);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public InterventionResponse getInterventionById(Long id) {
        Intervention intervention = interventionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Intervention non trouvée: " + id));
        return mapToResponse(intervention);
    }

    @Transactional(readOnly = true)
    public InterventionResponse getInterventionByNdem(String ndem) {
        Intervention intervention = interventionRepository.findByNdem(ndem)
                .orElseThrow(() -> new ResourceNotFoundException("Intervention non trouvée pour NDEM: " + ndem));
        return mapToResponse(intervention);
    }

    @Transactional(readOnly = true)
    public List<InterventionResponse> getAllInterventions() {
        return interventionRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<InterventionResponse> getInterventionsPaginated(
            int page, int size, String sortBy, String sortDir) {

        Sort.Direction direction = sortDir.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<Intervention> pageResult = interventionRepository.findAll(pageable);

        List<InterventionResponse> content = pageResult.getContent().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return PaginatedResponse.<InterventionResponse>builder()
                .data(content)
                .recordsTotal(pageResult.getTotalElements())
                .recordsFiltered(pageResult.getTotalElements())
                .currentPage(page)
                .pageSize(size)
                .build();
    }

    public InterventionResponse updateIntervention(Long id, InterventionUpdateRequest request) {
        log.info("Mise à jour de l'intervention: {}", id);

        Intervention intervention = interventionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Intervention non trouvée: " + id));

        // Mise à jour des champs
        if (request.getIntervenant() != null) {
            intervention.setIntervenant(request.getIntervenant());
        }
        if (request.getZone() != null) {
            intervention.setZone(request.getZone());
            intervention.setZoneUppercase(request.getZone());
        }
        if (request.getStatus() != null) {
            intervention.setStatus(request.getStatus());
        }
        if (request.getStatusCap() != null) {
            intervention.setStatusCap(request.getStatusCap());
        } else {
            intervention.setStatusCap("Deja traiter");
        }
        if (request.getCommentaireCap() != null) {
            intervention.setCommentaireCap(request.getCommentaireCap());
        }
        if (request.getUserAction() != null) {
            intervention.setUserAction(request.getUserAction());
        }

        // Vider les commentaires ROTL
        intervention.setCommentaire1Rotl("");
        intervention.setMotifCommentRotl("");

        Intervention updated = interventionRepository.save(intervention);

        // Créer un step de réaffectation
        createInterventionStep(updated, "reaffectation ok", request.getUserAction());

        // Réaffecter vers Senpilpro
        senpilproService.affectInterventionById(id);

        return mapToResponse(updated);
    }

    public SyncResultDto updateAllInterventions(BulkUpdateRequest request) {
        log.info("Mise à jour en masse de {} interventions", request.getInterventionIds().size());

        List<Intervention> interventions = interventionRepository.findAllById(request.getInterventionIds());

        for (Intervention intervention : interventions) {
            if (request.getIntervenant() != null) {
                intervention.setIntervenant(request.getIntervenant());
            }
            if (request.getZone() != null) {
                intervention.setZone(request.getZone());
                intervention.setZoneUppercase(request.getZone());
            }
            if (request.getStatus() != null) {
                intervention.setStatus(request.getStatus());
            }
            intervention.setCommentaire1Rotl("");
            intervention.setMotifCommentRotl("");
            intervention.setCommentaireCap(request.getCommentaireCap());
            intervention.setUserAction(request.getUserAction());

            interventionRepository.save(intervention);

            // Créer step pour chaque intervention
            createInterventionStep(intervention, request.getStatus(), request.getUserAction());
        }

        // Synchroniser avec Senpilpro
        int synced = senpilproService.syncInterventionsToSenpilpro(interventions);

        return SyncResultDto.builder()
                .success(true)
                .updatedCount(interventions.size())
                .build();
    }

    public void deleteIntervention(Long id) {
        log.info("Suppression de l'intervention: {}", id);

        if (!interventionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Intervention non trouvée: " + id);
        }

        interventionRepository.deleteById(id);
    }

    // ===== Business Logic Methods =====

    @Transactional(readOnly = true)
    public List<InterventionResponse> getTodayInterventions() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<String> excludedIntervenants = Arrays.asList("", "CAP", "Prestataire suivant le Zoning");

        List<Intervention> interventions = interventionRepository.findTodayInterventions(
                today, tomorrow, excludedIntervenants);

        return interventions.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<InterventionResponse> getTodayProgrammableInterventions() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<Intervention> interventions = interventionRepository.findTodayProgrammableInterventions(today, tomorrow);

        // Filtrer selon les mots-clés de gestion DM
        return filterByGestionDmKeywords(interventions);
    }

    @Transactional(readOnly = true)
    public List<InterventionResponse> getInterventionsByMarche(String marche, int skip, int limit) {
        // Récupérer les commandes du marché
        List<String> commandes = commandeRepository.findByType(CommandeType.valueOf(marche.toUpperCase())).stream()
                .map(cmd -> cmd.getName())
                .collect(Collectors.toList());

        if (commandes.isEmpty()) {
            throw new ResourceNotFoundException("Aucune commande trouvée pour le marché: " + marche);
        }

        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<Intervention> interventions = interventionRepository.findByMarcheAndToday(
                commandes, today, tomorrow);

        return interventions.stream()
                .skip(skip)
                .limit(limit)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<InterventionResponse> getPanierInterventions(String type, String marche) {
        List<Intervention> interventions = interventionRepository.findPanierInterventions();

        // Filtrer selon le marché
        List<String> commandes = commandeRepository.findByType(CommandeType.valueOf(marche.toUpperCase())).stream()
                .map(cmd -> cmd.getName())
                .collect(Collectors.toList());

        interventions = interventions.stream()
                .filter(i -> commandes.contains(i.getCommandeClient()))
                .collect(Collectors.toList());

        // Filtrer selon les mots-clés du type
        return filterByTypeKeywords(interventions, type);
    }

    @Transactional(readOnly = true)
    public Map<String, StatsResponse> getStatsByIntervenant() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1);

        List<Intervention> interventions = interventionRepository.findTodayProgrammableInterventions(today, tomorrow);

        Map<String, StatsResponse> statsMap = new HashMap<>();

        for (Intervention intervention : interventions) {
            String intervenant = intervention.getIntervenant() != null ? intervention.getIntervenant() : "Inconnu";

            StatsResponse stats = statsMap.computeIfAbsent(intervenant, k -> StatsResponse.builder()
                    .intervenant(intervenant)
                    .build());

            stats.setCount(stats.getCount() + 1);

            // Installations vs non-installations
            if (intervention.getStatus() != null &&
                    Arrays.asList("MSV", "INT", "SRIT").contains(intervention.getStatus())) {
                stats.setInstallations(stats.getInstallations() + 1);
            } else {
                stats.setNonInstallations(stats.getNonInstallations() + 1);
            }

            // Démarrées ou non
            if ("TIA".equals(intervention.getStatus())) {
                stats.setInstallationsDemarree(stats.getInstallationsDemarree() + 1);
            } else {
                stats.setInstallationsNonDemarree(stats.getInstallationsNonDemarree() + 1);
            }
        }

        // Calculer les pourcentages
        statsMap.values().forEach(stats -> {
            long total = stats.getCount();
            if (total > 0) {
                stats.setPourcentageInstallations((stats.getInstallations() * 100.0) / total);
                stats.setPourcentageNonInstallations((stats.getNonInstallations() * 100.0) / total);
                stats.setPourcentageInstallationsDemarree((stats.getInstallationsDemarree() * 100.0) / total);
                stats.setPourcentageInstallationsNonDemarree((stats.getInstallationsNonDemarree() * 100.0) / total);
            }
        });

        return statsMap;
    }

    public int updateZone(String ancienneZone, String nouvelleZone) {
        log.info("Mise à jour de la zone {} vers {}", ancienneZone, nouvelleZone);
        return interventionRepository.updateZone(ancienneZone, nouvelleZone);
    }

    public int updateIntervenantByZone(String zone, String nouvelIntervenant) {
        log.info("Mise à jour de l'intervenant pour la zone {} vers {}", zone, nouvelIntervenant);
        return interventionRepository.updateIntervenantByZone(zone, nouvelIntervenant);
    }

    public int updateAllCreationDatesToToday() {
        log.info("Mise à jour des dates de création à aujourd'hui");
        return interventionRepository.updateAllCreationDates(LocalDateTime.now());
    }

    // ===== Helper Methods =====

    private void createInterventionStep(Intervention intervention, String statusStep, String userAction) {
        InterventionStep step = InterventionStep.builder()
                .intervention(intervention)
                .statusStep(statusStep)
                .commentairrotl1(intervention.getCommentaireCap())
                .userAction(userAction != null ? userAction : "")
                .motifcommentairrotl("Pas de motif")
                .tache("Néant")
                .pretataire(intervention.getIntervenant())
                .actionDate(LocalDateTime.now())
                .build();

        interventionStepRepository.save(step);
    }

    private List<InterventionResponse> filterByGestionDmKeywords(List<Intervention> interventions) {
        // Implémentation du filtrage selon les mots-clés GestionDm
        // (logique complexe à adapter selon vos besoins)
        return interventions.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private List<InterventionResponse> filterByTypeKeywords(List<Intervention> interventions, String type) {
        // Implémentation du filtrage par type
        return interventions.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private String normalize(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase();
    }

    private InterventionResponse mapToResponse(Intervention intervention) {
        List<InterventionStepDto> steps = intervention.getInterventionSteps().stream()
                .map(this::mapStepToDto)
                .collect(Collectors.toList());

        return InterventionResponse.builder()
                .id(intervention.getId())
                .ndem(intervention.getNdem())
                .etat(intervention.getEtat())
                .zone(intervention.getZone())
                .intervenant(intervention.getIntervenant())
                .tache(intervention.getTache())
                .status(intervention.getStatus())
                .statusCap(intervention.getStatusCap())
                .newNd(intervention.getNewNd())
                .contactMobile(intervention.getContactMobile())
                .nameClient(intervention.getNameClient())
                .adresseInst(intervention.getAdresseInst())
                .commandeClient(intervention.getCommandeClient())
                .commentaire1Rotl(intervention.getCommentaire1Rotl())
                .motifCommentRotl(intervention.getMotifCommentRotl())
                .subcontractTeamName(intervention.getSubcontractTeamName())
                .technicianName(intervention.getTechnicianName())
                .creationDate(intervention.getCreationDate())
                .actionDateEdf(intervention.getActionDateEdf())
                .interventionSteps(steps)
                .build();
    }

    private InterventionStepDto mapStepToDto(InterventionStep step) {
        return InterventionStepDto.builder()
                .id(step.getId())
                .statusStep(step.getStatusStep())
                .commentairrotl1(step.getCommentairrotl1())
                .motifcommentairrotl(step.getMotifcommentairrotl())
                .pretataire(step.getPretataire())
                .tache(step.getTache())
                .userAction(step.getUserAction())
                .actionDate(step.getActionDate())
                .build();
    }
}