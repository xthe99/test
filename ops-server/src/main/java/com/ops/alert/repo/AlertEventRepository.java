package com.ops.alert.repo;

import com.ops.alert.model.AlertEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertEventRepository extends JpaRepository<AlertEvent, String> {
    List<AlertEvent> findByStatusInOrderByUpdatedAtDesc(List<String> statuses);
    List<AlertEvent> findByServiceKeyOrderByUpdatedAtDesc(String serviceKey);
    Optional<AlertEvent> findByFingerprintAndStatus(String fingerprint, String status);
    long countByStatus(String status);
}
