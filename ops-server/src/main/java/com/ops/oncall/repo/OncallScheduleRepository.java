package com.ops.oncall.repo;

import com.ops.oncall.model.OncallSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OncallScheduleRepository extends JpaRepository<OncallSchedule, String> {
    Optional<OncallSchedule> findByGroupName(String groupName);
}
