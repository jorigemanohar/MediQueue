package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.QueueToken;
import com.mediqueue.mediqueue.entity.TokenStatus;

public interface QueueTokenRepository extends JpaRepository<QueueToken, Long>, JpaSpecificationExecutor<QueueToken> {

    Optional<QueueToken> findByIdAndPatientId(Long id, Long patientId);

    List<QueueToken> findByAppointmentIdAndStatusNot(Long appointmentId, TokenStatus status);

    Optional<QueueToken> findTopByDoctorIdAndTokenDateOrderBySequenceNumberDesc(Long doctorId, LocalDate tokenDate);

    List<QueueToken> findByDoctorIdAndTokenDateOrderBySequenceNumberAsc(Long doctorId, LocalDate tokenDate);

    long countByDoctorIdAndTokenDateAndStatusNot(Long doctorId, LocalDate tokenDate, TokenStatus status);

    boolean existsByDoctorId(Long doctorId);

    // ---- Phase 9 analytics aggregates ----

    @Query("select t.doctor.id, t.status, count(t) from QueueToken t "
            + "where t.tokenDate = :date group by t.doctor.id, t.status")
    List<Object[]> countByDoctorAndStatusOnDate(@Param("date") LocalDate date);

    @Query("select t.doctor.department.branch.id, t.status, count(t) from QueueToken t "
            + "where t.tokenDate = :date group by t.doctor.department.branch.id, t.status")
    List<Object[]> countByBranchAndStatusOnDate(@Param("date") LocalDate date);

    @Query("select t.doctor.id, t.doctor.department.branch.id, t.tokenDate, t.status, t.checkedInAt, t.calledAt, "
            + "t.consultationStartedAt, t.consultationCompletedAt from QueueToken t "
            + "where t.tokenDate between :from and :to")
    List<Object[]> findMetricsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
