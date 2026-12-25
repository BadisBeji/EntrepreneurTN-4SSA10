package com.entrepreneurtn.roadmap.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

/**
 * Publication ASYNCHRONE de roadmap-service : ProjectDeleted, pour que les autres services puissent supprimer
 * les donnees de ce projet. Publie APRES la validation de la suppression ; RabbitMQ en panne ne fait pas echouer
 * la requete (l'erreur est journalisee).
 */
@Component
public class EventPublisher {

    public static final String PROJECT_DELETED = "ProjectDeleted";
    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbit;
    private final boolean enabled;

    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    /** Evenement interne, emis pendant la transaction de suppression. */
    public record ProjectDeletedEvent(Long projectId, String ownerId) {
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProjectDeleted(ProjectDeletedEvent deleted) {
        publish(DomainEvent.of(PROJECT_DELETED, "roadmap-service",
                Map.of("projectId", deleted.projectId(), "ownerId", deleted.ownerId())));
    }

    public void publish(DomainEvent event) {
        if (!enabled) {
            log.info("Messagerie désactivée : événement {} non publié", event.type());
            return;
        }
        try {
            rabbit.convertAndSend(MessagingConfig.EXCHANGE, event.type(), event);
            log.info("Événement publié : {} -> {}", event.type(), event.data());
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible : événement {} non publié ({})", event.type(), e.getMessage());
        }
    }
}
