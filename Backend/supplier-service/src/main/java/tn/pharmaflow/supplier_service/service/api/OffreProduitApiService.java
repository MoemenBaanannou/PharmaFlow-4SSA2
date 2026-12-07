package tn.pharmaflow.supplier_service.service.api;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.dto.offre.DisponibiliteOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitUpdateDTO;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.mapper.OffreProduitMapper;
import tn.pharmaflow.supplier_service.service.OffreProduitService;
import tn.pharmaflow.supplier_service.web.VersionHttp;

@Service
@Transactional(readOnly = true)
public class OffreProduitApiService {
    private final OffreProduitService metier;
    private final OffreProduitMapper mapper;

    public OffreProduitApiService(OffreProduitService metier, OffreProduitMapper mapper) {
        this.metier = metier;
        this.mapper = mapper;
    }

    public record ReponseOffre(OffreProduitResponseDTO contenu, String etag) {
    }

    public ReponseOffre consulter(UUID id) {
        return reponse(metier.consulterOffre(id));
    }

    public List<OffreProduitResponseDTO> lister(boolean actives) {
        return (actives ? metier.listerOffresActives() : metier.listerOffres())
                .stream().map(mapper::versResponse).toList();
    }

    public List<OffreProduitResponseDTO> parFournisseur(UUID id) {
        return metier.listerOffresFournisseur(id).stream().map(mapper::versResponse).toList();
    }

    public List<OffreProduitResponseDTO> parMedicament(Long id) {
        return metier.rechercherParMedicament(id).stream().map(mapper::versResponse).toList();
    }

    public DisponibiliteOffreResponseDTO disponibilite(UUID id, int quantite) {
        OffreProduit offre = metier.consulterOffre(id);
        return new DisponibiliteOffreResponseDTO(id, offre.getActive(), offre.getQuantiteDisponible(),
                quantite, metier.estDisponible(id, quantite));
    }

    @Transactional(propagation = Propagation.NEVER)
    public ReponseOffre creer(OffreProduitRequestDTO requete, UUID fournisseurAuthentifie) {
        OffreProduit donnees = mapper.versEntite(requete, fournisseurAuthentifie);
        return reponse(metier.creerOffre(donnees.getMedicamentIdExterne(), donnees.getFournisseurUserId(),
                donnees.getPrixUnitaire(), donnees.getDevise(), donnees.getQuantiteDisponible()));
    }

    @Transactional
    public ReponseOffre modifier(UUID id, UUID fournisseurAuthentifie, long version, OffreProduitUpdateDTO requete) {
        VersionHttp.verifier(metier.consulterOffre(id).getVersion(), version);
        OffreProduit offre = metier.modifierOffre(id, fournisseurAuthentifie, version,
                requete.prixUnitaire(), requete.devise(), requete.quantiteDisponible());
        return reponse(offre);
    }

    @Transactional(propagation = Propagation.NEVER)
    public ReponseOffre activer(UUID id, UUID fournisseurAuthentifie, long version) {
        VersionHttp.verifier(metier.consulterOffre(id).getVersion(), version);
        return reponse(metier.activerOffre(id, fournisseurAuthentifie, version));
    }

    @Transactional
    public ReponseOffre desactiver(UUID id, UUID fournisseurAuthentifie, long version) {
        VersionHttp.verifier(metier.consulterOffre(id).getVersion(), version);
        return reponse(metier.desactiverOffre(id, fournisseurAuthentifie, version));
    }

    @Transactional
    public void supprimer(UUID id, UUID fournisseurAuthentifie, long version) {
        VersionHttp.verifier(metier.consulterOffre(id).getVersion(), version);
        metier.supprimerOffre(id, fournisseurAuthentifie, version);
    }

    private ReponseOffre reponse(OffreProduit offre) {
        return new ReponseOffre(mapper.versResponse(offre), VersionHttp.etag(offre.getVersion()));
    }
}
