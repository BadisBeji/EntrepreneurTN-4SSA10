package com.entrepreneurtn.supplier.messaging;

import com.entrepreneurtn.supplier.domain.PurchaseOrder;
import com.entrepreneurtn.supplier.domain.PurchaseOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publie les OrderConfirmed en attente dans les commandes, puis efface l'attente une fois que RabbitMQ a confirme.
 * En cas d'echec rien n'est efface : le prochain passage recommence, avec le meme identifiant d'evenement.
 */
@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class OrderConfirmedPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderConfirmedPublisher.class);

    private final RabbitTemplate rabbit;
    private final PurchaseOrderRepository orders;
    private final MongoTemplate mongo;

    public OrderConfirmedPublisher(RabbitTemplate rabbit, PurchaseOrderRepository orders, MongoTemplate mongo) {
        this.rabbit = rabbit;
        this.orders = orders;
        this.mongo = mongo;
    }

    @Scheduled(fixedDelayString = "${app.messaging.publish-delay-ms:1000}")
    public void publishPending() {
        for (PurchaseOrder order : orders.findTop50ByEventPendingIsNotNullOrderByIdAsc()) {
            try {
                publishAndConfirm(toEvent(order));
            } catch (AmqpException ex) {
                log.warn("OrderConfirmed de {} non publié, nouvel essai au prochain passage : {}",
                        order.getOrderNumber(), ex.getMessage());
                return;
            }
            mongo.updateFirst(Query.query(Criteria.where("_id").is(order.getId())),
                    new Update().unset("eventPending"), PurchaseOrder.class);
            log.info("OrderConfirmed publié pour {}", order.getOrderNumber());
        }
    }

    private static DomainEvent toEvent(PurchaseOrder order) {
        return new DomainEvent(order.getEventPending().eventId(), "OrderConfirmed", "supplier-service",
                order.getEventPending().confirmedAt(), Map.of(
                "projectId", order.getProjectId(),
                "orderId", order.getId(),
                "totalAmount", order.getTotalAmount(),
                "confirmedAt", order.getEventPending().confirmedAt(),
                "ownerId", order.getOwnerId()));
    }

    private void publishAndConfirm(DomainEvent event) {
        CorrelationData correlation = new CorrelationData(event.id());
        rabbit.convertAndSend(MessagingConfig.EXCHANGE, event.type(), event, correlation);
        try {
            CorrelationData.Confirm confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirmation.isAck()) {
                throw new AmqpException("publication refusée par RabbitMQ (" + confirmation.getReason() + ")");
            }
            if (correlation.getReturned() != null) {
                throw new AmqpException("aucune file liée à la clé " + event.type()
                        + " (finance-service n'a pas encore démarré ?)");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AmqpException("attente de la confirmation interrompue", ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new AmqpException("confirmation RabbitMQ indisponible", ex);
        }
    }
}
