package com.ops.ticket.repo;

import com.ops.ticket.model.ConfigSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConfigSnapshotRepository extends JpaRepository<ConfigSnapshot, String> {
    List<ConfigSnapshot> findByServiceIdAndEnvOrderByCreatedAtDesc(String serviceId, com.ops.common.EnvType env);
}
