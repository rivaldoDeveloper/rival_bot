package com.rival.user_service_api.repository;

import com.rival.user_service_api.entity.UserEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    // Método para procurar o utilizador na hora do Login
    Optional<UserEntity> findByEmail(String email);

    /** Bloqueia o utilizador até ao fim da transação */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserEntity u where u.email = :email")
    Optional<UserEntity> findByEmailForUpdate(@Param("email") String email);

    // Método para listar todos os utilizadores de um Tenant específico com paginação
    Page<UserEntity> findByTenantId(UUID tenantId, Pageable pageable);

    Optional<UserEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}