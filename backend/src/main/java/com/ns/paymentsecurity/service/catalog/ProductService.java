package com.ns.paymentsecurity.service.catalog;

import com.ns.paymentsecurity.domain.Product;
import com.ns.paymentsecurity.repo.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 商品主数据唯一来源（替代硬编码 {@code DemoProductCatalog}）。金额与 payee 以数据库为准。
 */
@Service
public class ProductService {

  private final ProductRepository productRepository;

  public ProductService(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  @Transactional(readOnly = true)
  public List<Product> listVisible() {
    return productRepository.findAllByOrderByDisplayOrderAsc();
  }

  @Transactional(readOnly = true)
  public Optional<Product> findById(String productId) {
    if (productId == null || productId.isBlank()) {
      return Optional.empty();
    }
    return productRepository.findById(productId.trim());
  }

  /** 金额 ≥ 1 分才允许走付费下单（服务端订单）。 */
  public static boolean canCheckout(Product p) {
    return p != null && p.getAmountCents() >= 1;
  }
}

