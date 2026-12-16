package com.mediqueue.mediqueue.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mediqueue.mediqueue.entity.CheckIn;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    Optional<CheckIn> findByTokenId(Long tokenId);

    boolean existsByTokenId(Long tokenId);

    @Query("select c.checkedInAt from CheckIn c where c.checkedInAt >= :start and c.checkedInAt < :end")
    List<Instant> findCheckInTimesBetween(@Param("start") Instant start, @Param("end") Instant end);
}
