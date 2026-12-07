package tn.pharmaflow.supplier_service.messaging.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("supplier.messaging")
public record MessagingProperties(
        @DefaultValue("supplier.provisoire.events") @NotBlank String exchangeOffres,
        @DefaultValue("supplier.provisoire.order.events") @NotBlank String exchangeOrder,
        @DefaultValue("offre.modifiee.v1") @NotBlank String routingOffre,
        @DefaultValue("commande.annulee.v1") @NotBlank String routingAnnulation,
        @DefaultValue("supplier.commandes-annulees.v1") @NotBlank String queueAnnulation,
        @DefaultValue("supplier.dlx") @NotBlank String deadLetterExchange,
        @DefaultValue("supplier.commandes-annulees.dlq") @NotBlank String deadLetterQueue,
        @DefaultValue("supplier.commande.annulee.rejetee") @NotBlank String deadLetterRoutingKey,
        @DefaultValue("20") @Min(1) @Max(100) int batchSize,
        @DefaultValue("5") @Min(1) @Max(20) int publicationMaxAttempts,
        @DefaultValue("2000") @Min(1) long publicationRetryMillis,
        @DefaultValue("3000") @Min(1) long confirmTimeoutMillis,
        @DefaultValue("2") @Min(0) @Max(9) int consumerMaxRetries,
        @DefaultValue("200") @Min(0) long consumerRetryMillis,
        // Plafond du backoff exponentiel de l Outbox (le delai double a chaque echec).
        @DefaultValue("300000") @Min(1) long publicationRetryMaxMillis) {
}
