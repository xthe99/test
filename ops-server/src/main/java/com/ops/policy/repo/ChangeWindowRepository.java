package com.ops.policy.repo;

import com.ops.common.EnvType;
import com.ops.policy.model.ChangeWindow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChangeWindowRepository extends JpaRepository<ChangeWindow, String> {
    List<ChangeWindow> findByEnvAndEnabledTrue(EnvType env);
}
