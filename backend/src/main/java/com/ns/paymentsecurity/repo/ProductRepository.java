package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.Product;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, String> {

  List<Product> findAllByOrderByDisplayOrderAsc();

  Optional<Product> findById(String id);
}
