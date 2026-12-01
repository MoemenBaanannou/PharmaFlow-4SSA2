package tn.pharmaflow.supplier_service.messaging.outbox;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.messaging.event.OffreModifieeEvent;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OffreEvenements {
    private final OutboxRepository outbox;
    private final JsonMapper json;
    private final Clock horloge;

    public OffreEvenements(OutboxRepository outbox, JsonMapper json, Clock horloge) {
        this.outbox = outbox;
        this.json = json;
        this.horloge = horloge;
    }

    public record EtatOffre(BigDecimal prix, String devise, Integer quantite, Boolean active) {
        public static EtatOffre lire(OffreProduit offre) {
            return new EtatOffre(offre.getPrixUnitaire(), offre.getDevise(), offre.getQuantiteDisponible(), offre.getActive());
        }
    }

    public void enregistrerDifferences(OffreProduit offre, EtatOffre avant) {
        var champs = new ArrayList<String>();
        if (avant.prix().compareTo(offre.getPrixUnitaire()) != 0) champs.add("prixUnitaire");
        if (!Objects.equals(avant.devise(), offre.getDevise())) champs.add("devise");
        if (!Objects.equals(avant.quantite(), offre.getQuantiteDisponible())) champs.add("quantiteDisponible");
        if (!Objects.equals(avant.active(), offre.getActive())) champs.add("active");
        if (!champs.isEmpty()) enregistrer(offre, champs);
    }

    public void enregistrerStock(OffreProduit offre) {
        enregistrer(offre, List.of("quantiteDisponible"));
    }

    private void enregistrer(OffreProduit offre, List<String> champs) {
        var evenement = new OffreModifieeEvent(UUID.randomUUID(), offre.getId(), offre.getFournisseurUserId(),
                List.copyOf(champs), horloge.instant().truncatedTo(ChronoUnit.MICROS), 1);
        outbox.save(new OutboxMessage(evenement.eventId(), offre.getId(),
                json.writeValueAsString(evenement), evenement.dateEvenement()));
    }
}
