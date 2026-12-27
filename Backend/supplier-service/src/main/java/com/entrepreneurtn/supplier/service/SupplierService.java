package com.entrepreneurtn.supplier.service;

import com.entrepreneurtn.supplier.client.RoadmapClient;
import com.entrepreneurtn.supplier.domain.EventPending;
import com.entrepreneurtn.supplier.domain.OrderLine;
import com.entrepreneurtn.supplier.domain.PurchaseOrder;
import com.entrepreneurtn.supplier.domain.PurchaseOrder.Status;
import com.entrepreneurtn.supplier.domain.PurchaseOrderRepository;
import com.entrepreneurtn.supplier.domain.Supplier;
import com.entrepreneurtn.supplier.domain.SupplierRepository;
import com.entrepreneurtn.supplier.web.Dtos.OrderLineDto;
import com.entrepreneurtn.supplier.web.Dtos.OrderRequest;
import com.entrepreneurtn.supplier.web.Dtos.SupplierRequest;
import feign.FeignException;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Regle d'acces : un fournisseur ou une commande appartient a l'utilisateur du JWT (ownerId = sub). Les donnees
 * d'un autre compte repondent 404, comme si elles n'existaient pas ; un ADMIN voit tout.
 */
@Service
public class SupplierService {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    /** Limite de DECIMAL(12,3), le type des montants chez finance-service. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999.999");

    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository orders;
    private final MongoTemplate mongo;
    private final RoadmapClient roadmap;

    public SupplierService(SupplierRepository suppliers, PurchaseOrderRepository orders, MongoTemplate mongo,
                           RoadmapClient roadmap) {
        this.suppliers = suppliers;
        this.orders = orders;
        this.mongo = mongo;
        this.roadmap = roadmap;
    }

    // ---------------------------------------------------------------- fournisseurs

    public Supplier createSupplier(Caller caller, SupplierRequest r) {
        requireProject(r.projectId());
        return suppliers.save(new Supplier(r.projectId(), caller.id(), r.name().strip(), clean(r.category()),
                clean(r.contactEmail()), clean(r.phone()), clean(r.notes())));
    }

    public Supplier getSupplier(Caller caller, String id) {
        return suppliers.findById(id).filter(s -> visible(caller, s.getOwnerId()))
                .orElseThrow(() -> notFound("Fournisseur introuvable."));
    }

    public List<Supplier> suppliersOfProject(Caller caller, Long projectId, String category) {
        List<Supplier> found = caller.admin() ? suppliers.findByProjectIdOrderByName(projectId)
                : suppliers.findByProjectIdAndOwnerIdOrderByName(projectId, caller.id());
        String wanted = clean(category);
        return wanted == null ? found
                : found.stream().filter(s -> wanted.equalsIgnoreCase(s.getCategory())).toList();
    }

    // ---------------------------------------------------------------- commandes

    public PurchaseOrder createOrder(Caller caller, OrderRequest r) {
        requireProject(r.projectId());
        Supplier supplier = getSupplier(caller, r.supplierId());
        if (!supplier.getProjectId().equals(r.projectId())) {
            throw notFound("Fournisseur introuvable dans ce projet.");
        }
        List<OrderLine> lines = r.lines().stream().map(OrderLineDto::toEntity).toList();
        BigDecimal total = lines.stream().map(OrderLine::total).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(3, RoundingMode.UNNECESSARY);
        if (total.compareTo(MAX_AMOUNT) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le total de la commande est trop élevé.");
        }
        LocalDate today = LocalDate.now(TUNIS);
        return orders.save(new PurchaseOrder(r.projectId(), caller.id(), supplier.getId(),
                nextOrderNumber(today.getYear()), r.orderDate() == null ? today : r.orderDate(),
                Status.DRAFT, lines, total, null));
    }

    public PurchaseOrder getOrder(Caller caller, String id) {
        return orders.findById(id).filter(o -> visible(caller, o.getOwnerId()))
                .orElseThrow(() -> notFound("Commande introuvable."));
    }

    public List<PurchaseOrder> ordersOfProject(Caller caller, Long projectId) {
        return caller.admin() ? orders.findByProjectIdOrderByIdDesc(projectId)
                : orders.findByProjectIdAndOwnerIdOrderByIdDesc(projectId, caller.id());
    }

    /**
     * La modification n'a lieu que si le statut est encore celui qu'on a lu : MongoDB garantit qu'une seule de deux
     * demandes simultanees reussit. La confirmation ecrit le statut et l'evenement en attente dans le meme document,
     * donc en une seule operation atomique ; OrderConfirmedPublisher publie ensuite l'evenement.
     */
    public PurchaseOrder changeStatus(Caller caller, String id, Status next) {
        Status current = getOrder(caller, id).getStatus();
        if (!current.canGoTo(next)) {
            throw conflict("Transition interdite : " + current + " -> " + next);
        }
        Query query = Query.query(Criteria.where("_id").is(id).and("status").is(current));
        Update update = new Update().set("status", next);
        if (next == Status.CONFIRMED) {
            update.set("eventPending", new EventPending(UUID.randomUUID().toString(), Instant.now()));
        }
        PurchaseOrder updated = mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true),
                PurchaseOrder.class);
        if (updated == null) {
            throw conflict("La commande vient d'être modifiée. Actualisez puis réessayez.");
        }
        return updated;
    }

    // ---------------------------------------------------------------- evenement ProjectDeleted

    /** Supprimer deux fois ne change rien : l'evenement peut etre recu plusieurs fois. */
    public void deleteProjectData(Long projectId) {
        orders.deleteByProjectId(projectId);
        suppliers.deleteByProjectId(projectId);
    }

    // ---------------------------------------------------------------- outils

    /** Compteur par annee, incremente atomiquement ($inc) : deux commandes n'ont jamais le meme numero. */
    private String nextOrderNumber(int year) {
        Document counter = mongo.findAndModify(Query.query(Criteria.where("_id").is("purchase_orders_" + year)),
                new Update().inc("value", 1L), FindAndModifyOptions.options().upsert(true).returnNew(true),
                Document.class, "counters");
        return "PO-%d-%04d".formatted(year, ((Number) counter.get("value")).longValue());
    }

    private void requireProject(Long projectId) {
        try {
            roadmap.requireProject(projectId);
        } catch (FeignException.NotFound | FeignException.Forbidden ex) {
            throw notFound("Projet introuvable.");
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "roadmap-service indisponible.", ex);
        }
    }

    private static boolean visible(Caller caller, String ownerId) {
        return caller.admin() || caller.id().equals(ownerId);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
