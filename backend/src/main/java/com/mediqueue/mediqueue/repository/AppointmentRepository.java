package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.Appointment;
import com.mediqueue.mediqueue.entity.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    Optional<Appointment> findByIdAndPatientId(Long id, Long patientId);

    Optional<Appointment> findByIdAndDoctorId(Long id, Long doctorId);

    boolean existsByDoctorId(Long doctorId);

    boolean existsByScheduleIdAndStatus(Long scheduleId, AppointmentStatus status);

    long countByDoctorIdAndAppointmentDateAndStatus(Long doctorId, LocalDate appointmentDate, AppointmentStatus status);

    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusOrderByStartTimeAsc(
            Long doctorId, LocalDate appointmentDate, AppointmentStatus status);

    List<Appointment> findByAppointmentDateAndStatusOrderByStartTimeAsc(
            LocalDate appointmentDate, AppointmentStatus status);

    @EntityGraph(attributePaths = {"patient", "patient.user"})
    List<Appointment> findByDoctorIdOrderByAppointmentDateDescStartTimeDescIdDesc(Long doctorId);

    Optional<Appointment> findFirstByDoctorIdAndPatientIdOrderByAppointmentDateDescStartTimeDescIdDesc(
            Long doctorId, Long patientId);

    boolean existsByDoctorIdAndAppointmentDateAndStartTimeAndStatus(
            Long doctorId, LocalDate appointmentDate, LocalTime startTime, AppointmentStatus status);

    boolean existsByDoctorIdAndAppointmentDateAndStartTimeAndStatusAndIdNot(
            Long doctorId, LocalDate appointmentDate, LocalTime startTime, AppointmentStatus status, Long id);

    boolean existsByDoctorIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
            Long doctorId, LocalDate appointmentDate, AppointmentStatus status,
            LocalTime startTimeUpperBound, LocalTime endTimeLowerBound);

    boolean existsByDoctorIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
            Long doctorId, LocalDate appointmentDate, AppointmentStatus status,
            LocalTime startTimeUpperBound, LocalTime endTimeLowerBound, Long id);

    boolean existsByPatientIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
            Long patientId, LocalDate appointmentDate, AppointmentStatus status,
            LocalTime startTimeUpperBound, LocalTime endTimeLowerBound);

    boolean existsByPatientIdAndAppointmentDateAndStatusAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
            Long patientId, LocalDate appointmentDate, AppointmentStatus status,
            LocalTime startTimeUpperBound, LocalTime endTimeLowerBound, Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Appointment a set a.schedule = null where a.schedule.id = :scheduleId")
    int detachSchedule(@Param("scheduleId") Long scheduleId);

    // ---- Phase 9 analytics aggregates ----

    long countByStatusAndAppointmentDateGreaterThanEqual(AppointmentStatus status, LocalDate date);

    @Query("select a.appointmentDate, a.status, count(a) from Appointment a "
            + "where a.appointmentDate between :from and :to "
            + "group by a.appointmentDate, a.status order by a.appointmentDate asc")
    List<Object[]> countByDateAndStatusBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select dep.id, dep.name, b.id, b.name, h.name, count(a), count(distinct a.patient.id), "
            + "sum(case when a.status = :completed then 1 else 0 end) "
            + "from Appointment a join a.doctor d join d.department dep join dep.branch b join b.hospital h "
            + "where a.appointmentDate between :from and :to "
            + "group by dep.id, dep.name, b.id, b.name, h.name "
            + "order by count(a) desc, dep.name asc")
    List<Object[]> summarizeByDepartmentBetween(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                                @Param("completed") AppointmentStatus completed);

    @Query("select d.id, dep.name, count(a), "
            + "sum(case when a.status = :completed then 1 else 0 end), "
            + "sum(case when a.status = :noShow then 1 else 0 end) "
            + "from Appointment a join a.doctor d join d.department dep "
            + "where a.appointmentDate between :from and :to "
            + "group by d.id, dep.name")
    List<Object[]> summarizeByDoctorBetween(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                            @Param("completed") AppointmentStatus completed,
                                            @Param("noShow") AppointmentStatus noShow);

    @Query("select b.id, count(a), "
            + "sum(case when a.status = :completed then 1 else 0 end), "
            + "sum(case when a.status = :cancelled then 1 else 0 end), "
            + "sum(case when a.status = :noShow then 1 else 0 end) "
            + "from Appointment a join a.doctor d join d.department dep join dep.branch b "
            + "where a.appointmentDate between :from and :to "
            + "group by b.id")
    List<Object[]> summarizeByBranchBetween(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                            @Param("completed") AppointmentStatus completed,
                                            @Param("cancelled") AppointmentStatus cancelled,
                                            @Param("noShow") AppointmentStatus noShow);

    @Query("select a.startTime from Appointment a where a.appointmentDate between :from and :to")
    List<LocalTime> findStartTimesBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
