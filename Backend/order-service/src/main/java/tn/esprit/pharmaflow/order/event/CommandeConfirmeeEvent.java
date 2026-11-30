package tn.esprit.pharmaflow.order.event;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CommandeConfirmeeEvent {
    private Long commandeId;
    private Long pharmacieUserId;
    private BigDecimal montantTotal;
    private LocalDateTime dateConfirmation;

    public CommandeConfirmeeEvent() {}

    public CommandeConfirmeeEvent(Long commandeId, Long pharmacieUserId, BigDecimal montantTotal, LocalDateTime dateConfirmation) {
        this.commandeId = commandeId;
        this.pharmacieUserId = pharmacieUserId;
        this.montantTotal = montantTotal;
        this.dateConfirmation = dateConfirmation;
    }

    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long commandeId) { this.commandeId = commandeId; }

    public Long getPharmacieUserId() { return pharmacieUserId; }
    public void setPharmacieUserId(Long pharmacieUserId) { this.pharmacieUserId = pharmacieUserId; }

    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal montantTotal) { this.montantTotal = montantTotal; }

    public LocalDateTime getDateConfirmation() { return dateConfirmation; }
    public void setDateConfirmation(LocalDateTime dateConfirmation) { this.dateConfirmation = dateConfirmation; }
}