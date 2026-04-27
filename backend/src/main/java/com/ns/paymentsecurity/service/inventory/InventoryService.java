package com.ns.paymentsecurity.service.inventory;

import com.ns.paymentsecurity.api.inventory.dto.InventoryItemResponse;
import com.ns.paymentsecurity.domain.Product;
import com.ns.paymentsecurity.repo.ProductRepository;
import com.ns.paymentsecurity.repo.PurchaseRepository;
import com.ns.paymentsecurity.service.MoneyUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

  private final PurchaseRepository purchaseRepository;
  private final ProductRepository productRepository;

  public InventoryService(PurchaseRepository purchaseRepository, ProductRepository productRepository) {
    this.purchaseRepository = purchaseRepository;
    this.productRepository = productRepository;
  }

  /**
   * 背包数据源：以购买记录为准，仅展示已完成（COMPLETED）且未退款的购买。
   *
   * <p>如商品已从目录移除（例如下架 pkg-3），仍会展示 productId 作为兜底。
   */
  @Transactional(readOnly = true)
  public List<InventoryItemResponse> listForUser(String userId) {
    var purchases =
        purchaseRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .filter(p -> Objects.equals("COMPLETED", p.getStatus()))
            .toList();

    Map<String, Product> byId = new HashMap<>();
    var ids =
        purchases.stream()
            .map(p -> p.getProductId())
            .filter(id -> id != null && !id.isBlank())
            .distinct()
            .toList();
    if (!ids.isEmpty()) {
      for (Product p : productRepository.findAllById(ids)) {
        byId.put(p.getId(), p);
      }
    }

    return purchases.stream()
        .map(
            pur -> {
              Product prod = pur.getProductId() == null ? null : byId.get(pur.getProductId());
              String label =
                  prod != null
                      ? prod.getLabel()
                      : (pur.getProductId() != null && !pur.getProductId().isBlank()
                          ? pur.getProductId()
                          : "(unknown)");
              return new InventoryItemResponse(
                  pur.getId(),
                  pur.getProductId(),
                  label,
                  pur.getPayee(),
                  pur.getAmountCents(),
                  MoneyUtil.centsToYuanString(pur.getAmountCents()),
                  pur.getStatus(),
                  pur.getCreatedAt().toString());
            })
        .toList();
  }
}

