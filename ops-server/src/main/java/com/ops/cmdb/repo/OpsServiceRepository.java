package com.ops.cmdb.repo;

import com.ops.cmdb.model.OpsService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OpsServiceRepository extends JpaRepository<OpsService, String> {
    Optional<OpsService> findByServiceKey(String serviceKey);
    boolean existsByServiceKey(String serviceKey);
}
