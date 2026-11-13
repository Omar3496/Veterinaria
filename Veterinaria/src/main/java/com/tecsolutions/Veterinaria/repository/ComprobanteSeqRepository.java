package com.tecsolutions.Veterinaria.repository;

import com.tecsolutions.Veterinaria.model.ComprobanteSeq;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ComprobanteSeqRepository extends JpaRepository<ComprobanteSeq, Long> {
    Optional<ComprobanteSeq> findBySerie(String serie);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ComprobanteSeq c WHERE c.serie = :serie")
    Optional<ComprobanteSeq> findBySerieForUpdate(@Param("serie") String serie);
}
