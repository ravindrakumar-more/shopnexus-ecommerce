package com.shopnexus.catalog.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = { "brand", "category" })
    Optional<Product> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = { "brand", "category" })
    List<Product> findByIdIn(Collection<Long> ids);

    @Override
    @EntityGraph(attributePaths = { "brand", "category" })
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    long countByActiveTrue();

    boolean existsBySku(String sku);
}
