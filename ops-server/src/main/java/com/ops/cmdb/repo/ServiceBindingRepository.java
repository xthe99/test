package com.ops.cmdb.repo;

import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.ServiceBinding;
import com.ops.common.EnvType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServiceBindingRepository extends JpaRepository<ServiceBinding, String> {
    List<ServiceBinding> findByServiceId(String serviceId);
    Optional<ServiceBinding> findByServiceIdAndEnvAndBindingType(String serviceId, EnvType env, BindingType type);
    boolean existsByServiceIdAndEnvAndBindingType(String serviceId, EnvType env, BindingType type);
}
