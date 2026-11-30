package tn.esprit.pharmaflow.order.event;
public class LivraisonReceptionneeEvent {
    private Long commandeId;
    private String statutLivraison;

    public LivraisonReceptionneeEvent() {}

    public LivraisonReceptionneeEvent(Long commandeId, String statutLivraison) {
        this.commandeId = commandeId;
        this.statutLivraison = statutLivraison;
    }

    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long commandeId) { this.commandeId = commandeId; }

    public String getStatutLivraison() { return statutLivraison; }
    public void setStatutLivraison(String statutLivraison) { this.statutLivraison = statutLivraison; }
}