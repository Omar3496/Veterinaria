package com.tecsolutions.Veterinaria.repository;

import com.tecsolutions.Veterinaria.model.Venta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Long> {
    List<Venta> findAllByOrderByFechaDesc(Pageable pageable);
    List<Venta> findByClienteIdOrderByFechaDesc(Long clienteId);
    boolean existsByClienteId(Long clienteId);
    boolean existsByCodigoRecojo(String codigoRecojo);
    List<Venta> findBySerie(String serie);

    @Query("SELECT YEAR(v.fecha), MONTH(v.fecha), DAY(v.fecha), COALESCE(SUM(v.total), 0.0) " +
           "FROM Venta v " +
           "WHERE v.fecha IS NOT NULL AND v.fecha >= :start AND v.fecha <= :end " +
           "GROUP BY YEAR(v.fecha), MONTH(v.fecha), DAY(v.fecha) " +
           "ORDER BY YEAR(v.fecha) ASC, MONTH(v.fecha) ASC, DAY(v.fecha) ASC")
    List<Object[]> aggregateVentasByFechaBetween(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}
