package com.entrepreneurtn.supplier.domain;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PurchaseOrderRepository extends MongoRepository<PurchaseOrder, String> {

    List<PurchaseOrder> findByProjectIdOrderByIdDesc(Long projectId);

    List<PurchaseOrder> findByProjectIdAndOwnerIdOrderByIdDesc(Long projectId, String ownerId);

    List<PurchaseOrder> findTop50ByEventPendingIsNotNullOrderByIdAsc();

    long deleteByProjectId(Long projectId);
}
