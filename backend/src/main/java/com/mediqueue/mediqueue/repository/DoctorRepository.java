package com.mediqueue.mediqueue.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.Doctor;

import jakarta.persistence.LockModeType;

public interface DoctorRepository extends JpaRepository<Doctor, Long>, JpaSpecificationExecutor<Doctor> {

    Optional<Doctor> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    long countByDepartmentId(Long departmentId);

    @EntityGraph(attributePaths = {"user", "department"})
    List<Doctor> findByDepartmentIdAndEnabledTrueOrderByUserFullNameAsc(Long departmentId);

    @EntityGraph(attributePaths = {"user", "department", "department.branch", "department.branch.hospital"})
    List<Doctor> findByEnabledTrueOrderByUserFullNameAsc();

    /**
     * Row-level lock used while issuing daily tokens so two concurrent bookings or walk-ins
     * for the same doctor cannot compute the same next sequence number.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);

    @Query("select d.id, u.fullName, d.specialization, dep.name, b.name "
            + "from Doctor d join d.user u join d.department dep join dep.branch b order by u.fullName asc")
    List<Object[]> findDirectoryRows();
}
