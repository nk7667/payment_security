package com.ns.paymentsecurity.api.products;

import com.ns.paymentsecurity.api.products.dto.ProductResponse;
import com.ns.paymentsecurity.domain.Product;
import com.ns.paymentsecurity.service.MoneyUtil;
import com.ns.paymentsecurity.service.catalog.ProductService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

  private final ProductService productService;

  public ProductController(ProductService productService) {
    this.productService = productService;
  }

  @GetMapping
  public List<ProductResponse> list() {
    return productService.listVisible().stream().map(ProductController::toDto).toList();
  }

  private static ProductResponse toDto(Product p) {
    return new ProductResponse(
        p.getId(),
        p.getLabel(),
        p.getAmountCents(),
        p.getPayee(),
        MoneyUtil.centsToYuanString(p.getAmountCents()));
  }
}
