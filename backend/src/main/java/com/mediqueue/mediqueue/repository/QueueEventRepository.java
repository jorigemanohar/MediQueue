package com.mediqueue.mediqueue.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mediqueue.mediqueue.entity.QueueEvent;

public interface QueueEventRepository extends JpaRepository<QueueEvent, Long> {

    List<QueueEvent> findTop20ByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(Long doctorId, LocalDate tokenDate);

    Optional<QueueEvent> findTopByDoctorIdAndTokenDateOrderByCreatedAtDescIdDesc(Long doctorId, LocalDate tokenDate);

    List<QueueEvent> findTop20ByTokenIdOrderByCreatedAtDescIdDesc(Long tokenId);

    boolean existsByTokenId(Long tokenId);
}
