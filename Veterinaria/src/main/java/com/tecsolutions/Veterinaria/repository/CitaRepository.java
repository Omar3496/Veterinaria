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
import java.util.Collection;
import java.util.List;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {
    List<Cita> findByMascotaPropietarioIdOrderByFechaHoraDesc(Long clienteId, Pageable pageable);
    List<Cita> findByMascotaPropietarioId(Long clienteId);
    boolean existsByMascotaPropietarioId(Long clienteId);
    List<Cita> findByFechaHoraBetweenAndEstadoNot(LocalDateTime inicio, LocalDateTime fin, EstadoCita estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cita c WHERE c.fechaHora BETWEEN :inicio AND :fin AND c.estado <> :estado")
    List<Cita> findByFechaHoraBetweenAndEstadoNotForUpdate(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin,
            @Param("estado") EstadoCita estado);

    List<Cita> findByVeterinarioIdAndFechaHoraBetweenAndEstadoNot(Long veterinarioId, LocalDateTime inicio, LocalDateTime fin, EstadoCita estado);
    long countByFechaHoraBetween(LocalDateTime inicio, LocalDateTime fin);
    long countByFechaHoraGreaterThanEqualAndEstado(LocalDateTime fecha, EstadoCita estado);

    @Query("SELECT c FROM Cita c LEFT JOIN FETCH c.mascota m LEFT JOIN FETCH m.propietario LEFT JOIN FETCH c.veterinario " +
           "WHERE c.fechaHora >= :ahora AND c.estado IN :estados ORDER BY c.fechaHora ASC")
    List<Cita> findProximasCitas(
            @Param("ahora") LocalDateTime ahora,
            @Param("estados") Collection<EstadoCita> estados,
            Pageable pageable);

    @Query("SELECT YEAR(c.fechaHora), MONTH(c.fechaHora), c.estado, COUNT(c) " +
           "FROM Cita c " +
           "WHERE c.fechaHora IS NOT NULL AND c.fechaHora >= :start AND c.fechaHora <= :end " +
           "GROUP BY YEAR(c.fechaHora), MONTH(c.fechaHora), c.estado " +
           "ORDER BY YEAR(c.fechaHora) ASC, MONTH(c.fechaHora) ASC")
    List<Object[]> countCitasByMesAndEstado(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}
