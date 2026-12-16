package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.ServiceToken;

public interface ServiceTokenRepository extends JpaRepository<ServiceToken, Long> {

    @EntityGraph(attributePaths = {"queue", "patient", "patient.user", "doctor", "doctor.user"})
    List<ServiceToken> findByQueueIdAndTokenDateOrderBySequenceNumberAsc(Long queueId, LocalDate tokenDate);

    Optional<ServiceToken> findTopByQueueIdAndTokenDateOrderBySequenceNumberDesc(Long queueId, LocalDate tokenDate);

    @EntityGraph(attributePaths = {"queue", "queue.branch", "queue.branch.hospital", "doctor", "doctor.user"})
    List<ServiceToken> findByPatientIdOrderByCreatedAtDescIdDesc(Long patientId);

    @EntityGraph(attributePaths = {"queue", "queue.branch", "queue.branch.hospital", "patient", "patient.user",
            "doctor", "doctor.user"})
    List<ServiceToken> findByDoctorIdOrderByCreatedAtDescIdDesc(Long doctorId);

    // ---- Phase 9 analytics aggregates ----

    @Query("select s.queue.branch.id, s.status, count(s) from ServiceToken s "
            + "where s.tokenDate = :date group by s.queue.branch.id, s.status")
    List<Object[]> countByBranchAndStatusOnDate(@Param("date") LocalDate date);

    @Query("select s.queue.id, s.status, count(s) from ServiceToken s "
            + "where s.tokenDate = :date group by s.queue.id, s.status")
    List<Object[]> countByQueueAndStatusOnDate(@Param("date") LocalDate date);

    @Query("select s.queue.id, s.tokenDate, s.status, s.createdAt, s.calledAt, s.serviceStartedAt, s.completedAt "
            + "from ServiceToken s where s.tokenDate between :from and :to")
    List<Object[]> findMetricsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
