package com.ns.paymentsecurity.config;

import com.ns.paymentsecurity.domain.Product;
import com.ns.paymentsecurity.repo.ProductRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class ProductCatalogBootstrap implements ApplicationRunner {

  private final ProductRepository productRepository;

  public ProductCatalogBootstrap(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (productRepository.count() > 0) {
      return;
    }
    seed("pkg-1", "套餐一（12.34 元）", 1234L, "merchant-001", 1);
    seed("pkg-2", "套餐二（0.01 元）", 1L, "merchant-001", 2);
  }

  private void seed(String id, String label, long amountCents, String payee, int displayOrder) {
    Product p = new Product();
    p.setId(id);
    p.setLabel(label);
    p.setAmountCents(amountCents);
    p.setPayee(payee);
    p.setDisplayOrder(displayOrder);
    productRepository.save(p);
  }
}
