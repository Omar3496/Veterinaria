package com.tecsolutions.Veterinaria.repository;

import com.tecsolutions.Veterinaria.dto.ReporteProductoItemDTO;
import com.tecsolutions.Veterinaria.model.DetalleVenta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Long> {
    List<DetalleVenta> findByVentaId(Long ventaId);

    @Query("SELECT new com.tecsolutions.Veterinaria.dto.ReporteProductoItemDTO(p.nombre, SUM(CAST(COALESCE(d.cantidad, 0) AS long))) " +
           "FROM DetalleVenta d JOIN d.venta v JOIN d.producto p " +
           "WHERE v.fecha IS NOT NULL AND p.nombre IS NOT NULL AND v.fecha >= :start AND v.fecha <= :end " +
           "GROUP BY p.nombre " +
           "ORDER BY SUM(CAST(COALESCE(d.cantidad, 0) AS long)) DESC, p.nombre ASC")
    List<ReporteProductoItemDTO> findTopProductosVendidos(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable);
}
