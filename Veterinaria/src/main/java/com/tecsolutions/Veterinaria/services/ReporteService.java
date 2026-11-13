package com.tecsolutions.Veterinaria.services;

import com.tecsolutions.Veterinaria.dto.*;
import com.tecsolutions.Veterinaria.model.Cita;
import com.tecsolutions.Veterinaria.model.EstadoCita;
import com.tecsolutions.Veterinaria.repository.CitaRepository;
import com.tecsolutions.Veterinaria.repository.DetalleVentaRepository;
import com.tecsolutions.Veterinaria.repository.MascotaRepository;
import com.tecsolutions.Veterinaria.repository.ProductoRepository;
import com.tecsolutions.Veterinaria.repository.VentaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ReporteService {

    private final CitaRepository citaRepository;
    private final ProductoRepository productoRepository;
    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final MascotaRepository mascotaRepository;

    private static final DateTimeFormatter HORA_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
    private static final LocalDateTime MIN_FECHA = LocalDateTime.of(1900, 1, 1, 0, 0);
    private static final LocalDateTime MAX_FECHA = LocalDateTime.of(2999, 12, 31, 23, 59, 59);

    public ReporteService(
            CitaRepository citaRepository,
            ProductoRepository productoRepository,
            VentaRepository ventaRepository,
            DetalleVentaRepository detalleVentaRepository,
            MascotaRepository mascotaRepository) {
        this.citaRepository = citaRepository;
        this.productoRepository = productoRepository;
        this.ventaRepository = ventaRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.mascotaRepository = mascotaRepository;
    }

    public StatsResponseDTO obtenerStats() {
        LocalDate hoy = LocalDate.now();
        LocalDateTime inicioHoy = hoy.atStartOfDay();
        LocalDateTime finHoy = hoy.atTime(LocalTime.MAX);

        long citasHoy = citaRepository.countByFechaHoraBetween(inicioHoy, finHoy);
        long vacunasPendientes = citaRepository.countByFechaHoraGreaterThanEqualAndEstado(inicioHoy, EstadoCita.PROGRAMADA);
        long alertasStock = productoRepository.countLowStock();

        return new StatsResponseDTO(citasHoy, vacunasPendientes, alertasStock);
    }

    public List<ProximaCitaDTO> obtenerProximasCitas() {
        List<Cita> citas = citaRepository.findProximasCitas(
                LocalDateTime.now(),
                List.of(EstadoCita.PROGRAMADA, EstadoCita.PENDIENTE),
                PageRequest.of(0, 50)
        );
        List<ProximaCitaDTO> result = new ArrayList<>();

        for (Cita cita : citas) {
            String hora = cita.getFechaHora() != null ? cita.getFechaHora().format(HORA_FORMATTER) : "10:00 AM";

            String mascotaStr = "";
            String propietarioStr = "";
            if (cita.getMascota() != null) {
                String esp = cita.getMascota().getEspecie() != null ? cita.getMascota().getEspecie() : "";
                mascotaStr = cita.getMascota().getNombre() + " (" + esp + ")";
                if (cita.getMascota().getPropietario() != null) {
                    propietarioStr = cita.getMascota().getPropietario().getNombre();
                }
            }

            String motivo = (cita.getMotivo() != null && !cita.getMotivo().isBlank())
                    ? cita.getMotivo()
                    : "Consulta General";

            String estado = cita.getEstado() != null ? cita.getEstado().getValue() : "";
            String veterinario = cita.getVeterinarioNombre();

            result.add(ProximaCitaDTO.builder()
                    .id(cita.getId())
                    .hora(hora)
                    .mascota(mascotaStr)
                    .propietario(propietarioStr)
                    .motivo(motivo)
                    .estado(estado)
                    .veterinario(veterinario)
                    .build());
        }

        return result;
    }

    public List<ReporteVentaItemDTO> reporteVentas(LocalDate fechaInicio, LocalDate fechaFin) {
        LocalDateTime start = fechaInicio != null ? fechaInicio.atStartOfDay() : MIN_FECHA;
        LocalDateTime end = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : MAX_FECHA;

        return ventaRepository.aggregateVentasByFechaBetween(start, end).stream()
                .map(row -> {
                    int year = ((Number) row[0]).intValue();
                    int month = ((Number) row[1]).intValue();
                    int day = ((Number) row[2]).intValue();
                    double total = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
                    String fechaStr = String.format("%04d-%02d-%02d", year, month, day);
                    return new ReporteVentaItemDTO(fechaStr, Math.round(total * 100.0) / 100.0);
                })
                .toList();
    }

    public List<ReporteProductoItemDTO> reporteProductos(LocalDate fechaInicio, LocalDate fechaFin) {
        LocalDateTime start = fechaInicio != null ? fechaInicio.atStartOfDay() : MIN_FECHA;
        LocalDateTime end = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : MAX_FECHA;

        return detalleVentaRepository.findTopProductosVendidos(start, end, PageRequest.of(0, 10));
    }

    public List<ReporteCitaMesItemDTO> reporteCitas(LocalDate fechaInicio, LocalDate fechaFin) {
        LocalDateTime start = fechaInicio != null ? fechaInicio.atStartOfDay() : MIN_FECHA;
        LocalDateTime end = fechaFin != null ? fechaFin.atTime(LocalTime.MAX) : MAX_FECHA;

        Map<String, ReporteCitaMesItemDTO> mesesMap = new TreeMap<>();
        for (Object[] row : citaRepository.countCitasByMesAndEstado(start, end)) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            EstadoCita estado = (EstadoCita) row[2];
            long count = ((Number) row[3]).longValue();

            String mes = String.format("%04d-%02d", year, month);
            ReporteCitaMesItemDTO item = mesesMap.computeIfAbsent(mes, m -> new ReporteCitaMesItemDTO(m, 0L, 0L, 0L));

            if (estado == EstadoCita.COMPLETADA) {
                item.setCompletada(item.getCompletada() + count);
            } else if (estado == EstadoCita.CANCELADA) {
                item.setCancelada(item.getCancelada() + count);
            } else if (estado == EstadoCita.PROGRAMADA) {
                item.setProgramada(item.getProgramada() + count);
            }
        }

        return new ArrayList<>(mesesMap.values());
    }

    public List<DemografiaItemDTO> reporteDemografia() {
        Map<String, Long> grouped = new LinkedHashMap<>();

        for (Object[] row : mascotaRepository.countMascotasByEspecieNormalized()) {
            String raw = (String) row[0];
            long count = ((Number) row[1]).longValue();
            String esp = (raw != null && !raw.isEmpty())
                    ? Character.toUpperCase(raw.charAt(0)) + raw.substring(1)
                    : "Desconocida";
            grouped.merge(esp, count, Long::sum);
        }

        return grouped.entrySet().stream()
                .map(e -> new DemografiaItemDTO(e.getKey(), e.getValue()))
                .toList();
    }
}
