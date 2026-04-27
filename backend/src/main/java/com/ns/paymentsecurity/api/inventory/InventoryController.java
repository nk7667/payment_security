package com.ns.paymentsecurity.api.inventory;

import com.ns.paymentsecurity.api.inventory.dto.InventoryItemResponse;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.inventory.InventoryService;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

  private final InventoryService inventoryService;

  public InventoryController(InventoryService inventoryService) {
    this.inventoryService = inventoryService;
  }

  @GetMapping
  public List<InventoryItemResponse> list(Authentication authentication) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return inventoryService.listForUser(p.userId());
  }
}

