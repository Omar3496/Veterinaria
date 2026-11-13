package com.tecsolutions.Veterinaria.repository;

import com.tecsolutions.Veterinaria.model.Cita;
import com.tecsolutions.Veterinaria.model.EstadoCita;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {
    List<Cita> findByMascotaPropietarioIdOrderByFechaHoraDesc(Long clienteId, Pageable pageable);
    List<Cita> findByMascotaPropietarioId(Long clienteId);
    boolean existsByMascotaPropietarioId(Long clienteId);
    List<Cita> findByFechaHoraBetweenAndEstadoNot(LocalDateTime inicio, LocalDateTime fin, EstadoCita estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cita c WHERE c.fechaHora BETWEEN :inicio AND :fin AND c.estado <> :estado")
    List<Cita> findLockedByFechaHoraBetweenAndEstadoNot(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin,
            @Param("estado") EstadoCita estado);

    List<Cita> findByVeterinarioIdAndFechaHoraBetweenAndEstadoNot(Long veterinarioId, LocalDateTime inicio, LocalDateTime fin, EstadoCita estado);
    long countByFechaHoraBetween(LocalDateTime inicio, LocalDateTime fin);
    long countByFechaHoraGreaterThanEqualAndEstado(LocalDateTime fecha, EstadoCita estado);
}
