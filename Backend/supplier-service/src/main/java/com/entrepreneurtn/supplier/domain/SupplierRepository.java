package com.entrepreneurtn.supplier.domain;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SupplierRepository extends MongoRepository<Supplier, String> {

    List<Supplier> findByProjectIdOrderByName(Long projectId);

    List<Supplier> findByProjectIdAndOwnerIdOrderByName(Long projectId, String ownerId);

    long deleteByProjectId(Long projectId);
}
