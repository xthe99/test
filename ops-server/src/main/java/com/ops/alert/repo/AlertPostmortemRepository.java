package com.ops.alert.repo;

import com.ops.alert.model.AlertPostmortem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertPostmortemRepository extends JpaRepository<AlertPostmortem, String> {
    List<AlertPostmortem> findByAlertIdOrderByCreatedAtDesc(String alertId);
}
