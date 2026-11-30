package tn.esprit.pharmflow.claimsreturnsservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.dto.DtoMapper;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.AutorisationRetourDto;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RegleMetierException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.AutorisationRetourRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** UC9: the return authorization, from hand-over to the supplier's verification. */
@Service
@Transactional
@RequiredArgsConstructor
public class RetourService {

    private final AutorisationRetourRepository autorisationRetourRepository;
    private final ClotureService clotureService;
    private final AccessGuard accessGuard;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** The pharmacy hands the goods (all non-destroyed lines) to the driver. */
    public AutorisationRetourDto remettre(UUID autorisationId) {
        AutorisationRetour autorisation = autorisationRetourRepository.getOrThrow(autorisationId);
        accessGuard.exigerPharmacienProprietaire(autorisation.getReclamation());
        exigerStatut(autorisation, StatutRetour.RETOUR_ACCEPTE);
        if (autorisation.lignesAExpedier().isEmpty()) {
            throw new RegleMetierException("Every line was destroyed: nothing to hand over");
        }
        autorisation.setStatut(StatutRetour.REMIS_AU_LIVREUR);
        autorisation.setDateRemise(LocalDateTime.now(clock));
        events.publishEvent(ClaimsEvent.RetourExpedie.of(autorisation));
        return DtoMapper.retour(autorisation);
    }

    /** The supplier counts every returned line; each credit covers the RECEIVED quantity only. */
    public AutorisationRetourDto receptionner(UUID autorisationId, Requests.ReceptionRetour request) {
        AutorisationRetour autorisation = autorisationRetourRepository.getOrThrow(autorisationId);
        accessGuard.exigerFournisseurConcerne(autorisation.getReclamation());
        exigerStatut(autorisation, StatutRetour.REMIS_AU_LIVREUR);
        Map<UUID, Integer> quantitesRecues = quantitesParLigne(autorisation, request);

        LocalDateTime now = LocalDateTime.now(clock);
        autorisation.setStatut(StatutRetour.RECU_FOURNISSEUR);
        autorisation.setDateReception(now);
        boolean conforme = true;
        for (LigneRetour ligne : autorisation.lignesAExpedier()) {
            int recue = quantitesRecues.get(ligne.getId());
            ligne.setQuantiteRecue(recue);
            conforme &= recue == ligne.getQuantiteAutorisee();
            emettreAvoir(ligne.getLigneReclamation(), recue, now);
        }
        autorisation.setStatut(conforme ? StatutRetour.VERIFIE_CONFORME : StatutRetour.VERIFIE_NON_CONFORME);
        autorisation.setDateVerification(now);
        clotureService.cloturerSiTermine(autorisation.getReclamation());
        return DtoMapper.retour(autorisation);
    }

    /** Every shipped line must be counted once, never above the authorized quantity. */
    private Map<UUID, Integer> quantitesParLigne(AutorisationRetour autorisation, Requests.ReceptionRetour request) {
        Map<UUID, Integer> quantites = request.lignes().stream()
                .collect(Collectors.toMap(Requests.LigneRecue::ligneRetourId, Requests.LigneRecue::quantiteRecue,
                        (a, b) -> { throw new RegleMetierException("A return line is counted twice"); }));
        Map<UUID, LigneRetour> attendues = autorisation.lignesAExpedier().stream()
                .collect(Collectors.toMap(LigneRetour::getId, Function.identity()));
        if (!quantites.keySet().equals(attendues.keySet())) {
            throw new RegleMetierException("Every shipped line of " + autorisation.getReference()
                    + " must be counted, and only those");
        }
        quantites.forEach((id, recue) -> {
            if (recue > attendues.get(id).getQuantiteAutorisee()) {
                throw new RegleMetierException("Return line " + id + ": received quantity " + recue
                        + " exceeds the authorized quantity " + attendues.get(id).getQuantiteAutorisee());
            }
        });
        return quantites;
    }

    /** One line is destroyed on site (with a certificate) instead of being sent back: only expiry / lot recall. */
    public AutorisationRetourDto detruire(UUID autorisationId, Requests.Destruction request) {
        AutorisationRetour autorisation = autorisationRetourRepository.getOrThrow(autorisationId);
        accessGuard.exigerPharmacienProprietaire(autorisation.getReclamation());
        exigerStatut(autorisation, StatutRetour.RETOUR_ACCEPTE);
        LigneRetour ligne = autorisation.ligne(request.ligneRetourId());
        if (!ligne.getLigneReclamation().getType().destructionAutorisee()) {
            throw new RegleMetierException("Destruction is only allowed for PEREMPTION_PROCHE and RAPPEL_LOT lines");
        }
        if (ligne.isDetruite()) {
            throw new RegleMetierException("Return line " + ligne.getId() + " is already destroyed");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        ligne.setDetruite(true);
        ligne.setReferenceCertificatDestruction(request.referenceCertificatDestruction());
        ligne.setDateDestruction(now);
        emettreAvoir(ligne.getLigneReclamation(), ligne.getQuantiteAutorisee(), now);
        if (autorisation.lignesAExpedier().isEmpty()) {
            autorisation.setModeRetour(ModeRetour.DESTRUCTION);
            autorisation.setStatut(StatutRetour.DETRUIT);
        }
        clotureService.cloturerSiTermine(autorisation.getReclamation());
        return DtoMapper.retour(autorisation);
    }

    private void emettreAvoir(LigneReclamation ligne, int quantite, LocalDateTime now) {
        Avoir avoir = ligne.getAvoir();
        if (avoir != null && avoir.getStatut() == StatutAvoir.EN_ATTENTE) {
            avoir.emettre(ligne.montant(quantite), now);
        }
    }

    private void exigerStatut(AutorisationRetour autorisation, StatutRetour attendu) {
        if (autorisation.getStatut() != attendu) {
            throw new RegleMetierException("Return " + autorisation.getReference() + " is "
                    + autorisation.getStatut() + ", expected " + attendu);
        }
    }

    /** Scheduler: goods not handed over before the deadline -> one alert per return. */
    public int signalerRetoursEnRetard() {
        List<AutorisationRetour> enRetard = autorisationRetourRepository
                .findByStatutAndEnRetardFalseAndDateLimiteBefore(StatutRetour.RETOUR_ACCEPTE, LocalDate.now(clock));
        for (AutorisationRetour autorisation : enRetard) {
            autorisation.setEnRetard(true);
            events.publishEvent(ClaimsEvent.RetourEnRetard.of(autorisation));
        }
        return enRetard.size();
    }
}
