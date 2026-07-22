package com.ops.alert.repo;

import com.ops.alert.model.AlertSilence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface AlertSilenceRepository extends JpaRepository<AlertSilence, String> {
    List<AlertSilence> findByActiveTrueAndEndsAtAfter(Instant now);
    List<AlertSilence> findByServiceKeyAndActiveTrue(String serviceKey);
}
