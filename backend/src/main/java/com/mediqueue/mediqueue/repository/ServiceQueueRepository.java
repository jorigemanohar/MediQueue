package com.mediqueue.mediqueue.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.ServiceQueue;
import com.mediqueue.mediqueue.entity.ServiceType;

import jakarta.persistence.LockModeType;

public interface ServiceQueueRepository extends JpaRepository<ServiceQueue, Long> {

    @EntityGraph(attributePaths = {"branch", "branch.hospital"})
    @Query("select q from ServiceQueue q where q.enabled = true and q.serviceType = :serviceType "
            + "order by q.branch.name asc, q.name asc")
    List<ServiceQueue> findEnabledByType(@Param("serviceType") ServiceType serviceType);

    @EntityGraph(attributePaths = {"branch", "branch.hospital"})
    @Query("select q from ServiceQueue q where q.branch.id = :branchId and q.serviceType = :serviceType "
            + "and q.enabled = true order by q.id asc")
    List<ServiceQueue> findEnabledByBranchAndType(@Param("branchId") Long branchId,
                                                  @Param("serviceType") ServiceType serviceType);

    @EntityGraph(attributePaths = {"branch", "branch.hospital"})
    @Query("select q from ServiceQueue q where q.id = :id")
    Optional<ServiceQueue> findWithBranchById(@Param("id") Long id);

    /**
     * Row-level lock used while issuing service tokens and applying staff queue actions so two
     * concurrent requests for the same queue cannot compute the same next sequence number.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from ServiceQueue q where q.id = :id")
    Optional<ServiceQueue> findByIdForUpdate(@Param("id") Long id);
}
