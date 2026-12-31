package com.example.demo.stock.infra.adapters.repo;

import com.example.demo.stock.domain.Product;
import com.example.demo.stock.infra.entities.ProductEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductSpringRepo extends JpaRepository<ProductEntity,Integer>, JpaSpecificationExecutor<ProductEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProductEntity p where p.id in :ids order by p.id")
    List<Product> findAllByIdsAndLock(List<Integer> ids);
}
