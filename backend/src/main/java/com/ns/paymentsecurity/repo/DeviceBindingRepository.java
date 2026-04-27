package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.DeviceBinding;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceBindingRepository extends JpaRepository<DeviceBinding, String> {
  Optional<DeviceBinding> findFirstByUserIdAndActiveTrueOrderByBoundAtDesc(String userId);
  Optional<DeviceBinding> findByUserIdAndFingerprintAndActiveTrue(String userId, String fingerprint);
}

