package com.ops.auth.repo;

import com.ops.auth.model.ResourceGrant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResourceGrantRepository extends JpaRepository<ResourceGrant, String> {
    List<ResourceGrant> findByUserId(String userId);
    void deleteByUserId(String userId);
}
