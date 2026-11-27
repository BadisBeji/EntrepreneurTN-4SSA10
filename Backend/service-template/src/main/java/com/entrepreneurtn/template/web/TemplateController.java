package com.entrepreneurtn.template.web;

import com.entrepreneurtn.template.client.PeerClient;
import com.entrepreneurtn.template.messaging.DomainEvent;
import com.entrepreneurtn.template.messaging.EventPublisher;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Exemples a remplacer par ton metier. Chemins sous /api/... (la Gateway route sur ces chemins).
 * 1. ping       : qui suis-je pour ce service ? (JWT Keycloak lu et verifie)
 * 2. call-peer  : appel SYNCHRONE a un autre service via Eureka + OpenFeign (le JWT est propage)
 * 3. events     : publication d'un evenement ASYNCHRONE (RabbitMQ), consomme par le service abonne
 */
@RestController
@RequestMapping("/api/template")
@Tag(name = "Template", description = "Exemples : identite, appel synchrone, evenement asynchrone")
public class TemplateController {

    private final PeerClient peerClient;
    private final EventPublisher publisher;
    private final String serviceName;

    public TemplateController(PeerClient peerClient, EventPublisher publisher,
                              @Value("${spring.application.name}") String serviceName) {
        this.peerClient = peerClient;
        this.publisher = publisher;
        this.serviceName = serviceName;
    }

    @Operation(summary = "Identite de l'appelant (lue dans le JWT Keycloak)")
    @GetMapping("/ping")
    public Map<String, Object> ping(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        return Map.of(
                "service", serviceName,
                "userId", jwt.getSubject(),
                "username", String.valueOf(jwt.getClaimAsString("preferred_username")),
                "roles", authentication.getAuthorities().stream().map(Object::toString).sorted().toList());
    }

    @Operation(summary = "Appel synchrone a un autre service (Eureka + OpenFeign)")
    @GetMapping("/call-peer")
    public Map<String, Object> callPeer() {
        return Map.of("calledFrom", serviceName, "peerAnswer", peerClient.ping());
    }

    @Operation(summary = "Publie un evenement asynchrone (RabbitMQ)")
    @PostMapping("/events")
    public Map<String, Object> publish(@RequestBody Map<String, Object> payload) {
        if (!publisher.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Messagerie desactivee : demarrer RabbitMQ puis app.messaging.enabled=true");
        }
        DomainEvent event = DomainEvent.of("template.demo", serviceName, payload);
        publisher.publish(event);
        return Map.of("published", event);
    }

    @Operation(summary = "Derniers evenements recus par ce service")
    @GetMapping("/events")
    public List<DomainEvent> received() {
        return publisher.received();
    }
}
