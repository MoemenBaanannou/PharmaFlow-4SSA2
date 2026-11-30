package tn.esprit.pharmflow.claimsreturnsservice.service;

import jakarta.persistence.criteria.JoinType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.dto.DtoMapper;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.AvoirDto;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationDetail;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationResume;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Avoir;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Reclamation;
import tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation;
import tn.esprit.pharmflow.claimsreturnsservice.entity.TypeLigne;
import tn.esprit.pharmflow.claimsreturnsservice.repository.AvoirRepository;
import tn.esprit.pharmflow.claimsreturnsservice.repository.ReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;

import java.util.List;
import java.util.UUID;

/** UC11: consultation. Each role only sees what concerns it. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReclamationQueryService {

    private final ReclamationRepository reclamationRepository;
    private final AvoirRepository avoirRepository;
    private final AccessGuard accessGuard;

    public Page<ReclamationResume> lister(StatutReclamation statut, TypeLigne type, Pageable pageable) {
        CurrentUser user = accessGuard.utilisateur();
        Specification<Reclamation> spec = visiblePar(user);
        if (statut != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("statut"), statut));
        }
        if (type != null) {
            spec = spec.and((root, q, cb) -> {
                q.distinct(true);
                return cb.equal(root.join("lignes", JoinType.INNER).get("type"), type);
            });
        }
        return reclamationRepository.findAll(spec, pageable).map(DtoMapper::resume);
    }

    /** A supplier does not see the pharmacy's drafts. */
    private Specification<Reclamation> visiblePar(CurrentUser user) {
        return switch (user.role()) {
            case ADMIN -> (root, q, cb) -> cb.conjunction();
            case PHARMACIEN -> (root, q, cb) -> cb.equal(root.get("pharmacieId"), user.pharmacieId());
            case FOURNISSEUR -> (root, q, cb) -> cb.and(
                    cb.equal(root.get("fournisseurId"), user.fournisseurId()),
                    cb.notEqual(root.get("statut"), StatutReclamation.BROUILLON));
        };
    }

    public ReclamationDetail detail(UUID id) {
        Reclamation r = reclamationRepository.getOrThrow(id);
        accessGuard.exigerLecture(r);
        return DtoMapper.detail(r);
    }

    public List<AvoirDto> avoirs(UUID pharmacieId) {
        CurrentUser user = accessGuard.utilisateur();
        List<Avoir> avoirs = switch (user.role()) {
            case PHARMACIEN -> avoirRepository.findByReclamationPharmacieId(user.pharmacieId());
            case FOURNISSEUR -> avoirRepository.findByReclamationFournisseurId(user.fournisseurId());
            case ADMIN -> pharmacieId != null
                    ? avoirRepository.findByReclamationPharmacieId(pharmacieId)
                    : avoirRepository.findAll();
        };
        return avoirs.stream().map(DtoMapper::avoir).toList();
    }
}
