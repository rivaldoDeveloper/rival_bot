package com.rival.user_service_api.repository;

import com.rival.user_service_api.entity.PasswordHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PasswordHistoryRepository extends JpaRepository<PasswordHistoryEntity, UUID> {

    List<PasswordHistoryEntity> findByUserIdOrderByReplacedAtDesc(UUID userId);
}
