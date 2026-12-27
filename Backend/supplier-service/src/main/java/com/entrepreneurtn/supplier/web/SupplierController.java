package com.entrepreneurtn.supplier.web;

import com.entrepreneurtn.supplier.service.Caller;
import com.entrepreneurtn.supplier.service.SupplierService;
import com.entrepreneurtn.supplier.web.Dtos.OrderRequest;
import com.entrepreneurtn.supplier.web.Dtos.OrderResponse;
import com.entrepreneurtn.supplier.web.Dtos.OrderStatusUpdate;
import com.entrepreneurtn.supplier.web.Dtos.SupplierRequest;
import com.entrepreneurtn.supplier.web.Dtos.SupplierResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "supplier", description = "Fournisseurs et commandes d'achat")
public class SupplierController {

    private final SupplierService service;

    public SupplierController(SupplierService service) {
        this.service = service;
    }

    @Operation(summary = "Ajouter un fournisseur")
    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierResponse createSupplier(@Valid @RequestBody SupplierRequest request, Authentication auth) {
        return SupplierResponse.of(service.createSupplier(Caller.from(auth), request));
    }

    @Operation(summary = "Consulter un fournisseur")
    @GetMapping("/suppliers/{id}")
    public SupplierResponse getSupplier(@PathVariable String id, Authentication auth) {
        return SupplierResponse.of(service.getSupplier(Caller.from(auth), id));
    }

    @Operation(summary = "Fournisseurs d'un projet, filtrables par catégorie")
    @GetMapping("/projects/{id}/suppliers")
    public List<SupplierResponse> listSuppliers(@PathVariable Long id, @RequestParam(required = false) String category,
                                                Authentication auth) {
        return service.suppliersOfProject(Caller.from(auth), id, category).stream().map(SupplierResponse::of).toList();
    }

    @Operation(summary = "Créer une commande d'achat (total calculé par le serveur)")
    @PostMapping("/purchase-orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(@Valid @RequestBody OrderRequest request, Authentication auth) {
        return OrderResponse.of(service.createOrder(Caller.from(auth), request));
    }

    @Operation(summary = "Commandes d'un projet, de la plus récente à la plus ancienne")
    @GetMapping("/purchase-orders")
    public List<OrderResponse> listOrders(@RequestParam Long projectId, Authentication auth) {
        return service.ordersOfProject(Caller.from(auth), projectId).stream().map(OrderResponse::of).toList();
    }

    @Operation(summary = "Consulter une commande")
    @GetMapping("/purchase-orders/{id}")
    public OrderResponse getOrder(@PathVariable String id, Authentication auth) {
        return OrderResponse.of(service.getOrder(Caller.from(auth), id));
    }

    @Operation(summary = "Changer le statut d'une commande (CONFIRMED publie OrderConfirmed)")
    @PatchMapping("/purchase-orders/{id}/status")
    public OrderResponse changeStatus(@PathVariable String id, @Valid @RequestBody OrderStatusUpdate request,
                                      Authentication auth) {
        return OrderResponse.of(service.changeStatus(Caller.from(auth), id, request.status()));
    }
}
