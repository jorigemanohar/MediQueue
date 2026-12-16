package com.mediqueue.mediqueue.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findByActionContainingIgnoreCase(String action, Pageable pageable);

    @Modifying(flushAutomatically = true)
    @Query("update AuditLog a set a.user = null where a.user.id = :userId")
    int detachUser(@Param("userId") Long userId);
}
