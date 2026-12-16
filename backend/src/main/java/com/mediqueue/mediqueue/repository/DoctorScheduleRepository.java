package com.mediqueue.mediqueue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mediqueue.mediqueue.entity.DoctorSchedule;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long> {

    List<DoctorSchedule> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(Long doctorId);

    List<DoctorSchedule> findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(Long doctorId, int dayOfWeek);

    List<DoctorSchedule> findByDoctorIdAndEnabledTrueOrderByDayOfWeekAscStartTimeAsc(Long doctorId);

    long countByDoctorId(Long doctorId);

    void deleteByDoctorId(Long doctorId);
}
