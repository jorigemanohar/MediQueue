package com.mediqueue.mediqueue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import com.mediqueue.mediqueue.entity.Branch;
import com.mediqueue.mediqueue.entity.Department;
import com.mediqueue.mediqueue.entity.Doctor;
import com.mediqueue.mediqueue.entity.DoctorSchedule;
import com.mediqueue.mediqueue.entity.Hospital;
import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;

@DataJpaTest
@ActiveProfiles("test")
class DoctorRepositoryTest {

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private DoctorScheduleRepository scheduleRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private HospitalRepository hospitalRepository;

    @Autowired
    private UserRepository userRepository;

    private Department cardiology;
    private Department orthopaedics;
    private Doctor sharma;

    @BeforeEach
    void setUp() {
        Hospital hospital = new Hospital();
        hospital.setName("Sunrise Hospital");
        hospital.setCode("SUNRISE");
        hospital = hospitalRepository.saveAndFlush(hospital);

        Branch branch = new Branch();
        branch.setHospital(hospital);
        branch.setName("Kothrud Branch");
        branch.setCode("KOTHRUD");
        branch = branchRepository.saveAndFlush(branch);

        cardiology = new Department();
        cardiology.setBranch(branch);
        cardiology.setName("Cardiology");
        cardiology.setCode("CARDIO");
        cardiology = departmentRepository.saveAndFlush(cardiology);

        orthopaedics = new Department();
        orthopaedics.setBranch(branch);
        orthopaedics.setName("Orthopaedics");
        orthopaedics.setCode("ORTHO");
        orthopaedics = departmentRepository.saveAndFlush(orthopaedics);

        User sharmaUser = new User();
        sharmaUser.setEmail("dr.sharma@mediqueue.test");
        sharmaUser.setPasswordHash("hashed");
        sharmaUser.setFullName("Dr. Anjali Sharma");
        sharmaUser.setRole(Role.DOCTOR);
        sharmaUser = userRepository.saveAndFlush(sharmaUser);

        User vermaUser = new User();
        vermaUser.setEmail("dr.verma@mediqueue.test");
        vermaUser.setPasswordHash("hashed");
        vermaUser.setFullName("Dr. Rohit Verma");
        vermaUser.setRole(Role.DOCTOR);
        vermaUser = userRepository.saveAndFlush(vermaUser);

        sharma = new Doctor();
        sharma.setUser(sharmaUser);
        sharma.setDepartment(cardiology);
        sharma.setSpecialization("Interventional Cardiology");
        sharma.setExperienceYears(12);
        sharma.setConsultationFee(new BigDecimal("800.00"));
        sharma.setConsultationDurationMinutes(20);
        doctorRepository.saveAndFlush(sharma);

        Doctor verma = new Doctor();
        verma.setUser(vermaUser);
        verma.setDepartment(orthopaedics);
        verma.setSpecialization("Sports Orthopaedics");
        verma.setExperienceYears(8);
        verma.setConsultationFee(new BigDecimal("700.00"));
        verma.setConsultationDurationMinutes(15);
        doctorRepository.saveAndFlush(verma);
    }

    @Test
    void specificationsFilterByDepartmentAndQuery() {
        List<Doctor> byDepartment = doctorRepository.findAll(
                DoctorSpecifications.matches(cardiology.getId(), null), PageRequest.of(0, 10)).getContent();
        assertThat(byDepartment).extracting(d -> d.getUser().getFullName())
                .containsExactly("Dr. Anjali Sharma");

        List<Doctor> byName = doctorRepository.findAll(
                DoctorSpecifications.matches(null, "verma"), PageRequest.of(0, 10)).getContent();
        assertThat(byName).extracting(d -> d.getUser().getFullName())
                .containsExactly("Dr. Rohit Verma");

        List<Doctor> bySpecialization = doctorRepository.findAll(
                DoctorSpecifications.matches(null, "cardio"), PageRequest.of(0, 10)).getContent();
        assertThat(bySpecialization).extracting(d -> d.getUser().getFullName())
                .containsOnly("Dr. Anjali Sharma");

        List<Doctor> mismatched = doctorRepository.findAll(
                DoctorSpecifications.matches(orthopaedics.getId(), "sharma"), PageRequest.of(0, 10)).getContent();
        assertThat(mismatched).isEmpty();
    }

    @Test
    void existsByUserIdAndCountByDepartmentId() {
        assertThat(doctorRepository.existsByUserId(sharma.getUser().getId())).isTrue();
        assertThat(doctorRepository.existsByUserId(999_999L)).isFalse();
        assertThat(doctorRepository.countByDepartmentId(cardiology.getId())).isEqualTo(1L);
        assertThat(doctorRepository.findByDepartmentIdAndEnabledTrueOrderByUserFullNameAsc(orthopaedics.getId()))
                .extracting(d -> d.getUser().getFullName())
                .containsExactly("Dr. Rohit Verma");
    }

    @Test
    void secondDoctorForSameUserViolatesUniqueConstraint() {
        Doctor duplicate = new Doctor();
        duplicate.setUser(sharma.getUser());
        duplicate.setDepartment(orthopaedics);
        duplicate.setSpecialization("Duplicate");
        duplicate.setConsultationFee(BigDecimal.ZERO);
        duplicate.setConsultationDurationMinutes(15);

        assertThatThrownBy(() -> doctorRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void scheduleUniqueConstraintBlocksSameDayAndStartTime() {
        DoctorSchedule first = new DoctorSchedule();
        first.setDoctor(sharma);
        first.setDayOfWeek(1);
        first.setStartTime(java.time.LocalTime.parse("09:00"));
        first.setEndTime(java.time.LocalTime.parse("13:00"));
        first.setSlotDurationMinutes(20);
        first.setMaxTokens(12);
        scheduleRepository.saveAndFlush(first);

        DoctorSchedule duplicate = new DoctorSchedule();
        duplicate.setDoctor(sharma);
        duplicate.setDayOfWeek(1);
        duplicate.setStartTime(java.time.LocalTime.parse("09:00"));
        duplicate.setEndTime(java.time.LocalTime.parse("11:00"));
        duplicate.setSlotDurationMinutes(20);
        duplicate.setMaxTokens(6);

        assertThatThrownBy(() -> scheduleRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
