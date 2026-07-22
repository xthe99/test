package com.ops.policy.repo;

import com.ops.common.EnvType;
import com.ops.policy.model.FreezeCalendar;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FreezeCalendarRepository extends JpaRepository<FreezeCalendar, String> {
    List<FreezeCalendar> findByEnvAndActiveTrue(EnvType env);
}
