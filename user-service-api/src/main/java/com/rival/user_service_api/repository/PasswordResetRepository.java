package com.rival.user_service_api.repository;

import com.rival.user_service_api.entity.PasswordResetEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PasswordResetRepository extends JpaRepository<PasswordResetEntity, UUID> {
}
