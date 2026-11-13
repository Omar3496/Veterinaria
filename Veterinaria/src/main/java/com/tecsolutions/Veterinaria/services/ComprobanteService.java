package com.tecsolutions.Veterinaria.services;

import com.tecsolutions.Veterinaria.model.ComprobanteSeq;
import com.tecsolutions.Veterinaria.model.Pago;
import com.tecsolutions.Veterinaria.model.Venta;
import com.tecsolutions.Veterinaria.repository.ComprobanteSeqRepository;
import com.tecsolutions.Veterinaria.repository.PagoRepository;
import com.tecsolutions.Veterinaria.repository.VentaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Centralizes correlative receipt number allocation under an isolated
 * {@code REQUIRES_NEW} transaction boundary with pessimistic write locking.
 */
@Service
public class ComprobanteService {

    private static final int MAX_ATTEMPTS = 5;

    private final ComprobanteSeqRepository comprobanteSeqRepository;
    private final VentaRepository ventaRepository;
    private final PagoRepository pagoRepository;
    private final TransactionTemplate requiresNewTx;

    public ComprobanteService(
            ComprobanteSeqRepository comprobanteSeqRepository,
            VentaRepository ventaRepository,
            PagoRepository pagoRepository,
            PlatformTransactionManager transactionManager) {
        this.comprobanteSeqRepository = comprobanteSeqRepository;
        this.ventaRepository = ventaRepository;
        this.pagoRepository = pagoRepository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Allocates and persists the next 10-digit correlative number for {@code serie}.
     */
    public String siguienteNumero(String serie) {
        // Retry in a fresh REQUIRES_NEW tx if concurrent callers race to insert an uninitialized serie row.
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> allocateNext(serie));
            } catch (DataIntegrityViolationException | PessimisticLockingFailureException ex) {
                if (attempt == MAX_ATTEMPTS) {
                    throw ex;
                }
            }
        }
        throw new IllegalStateException("No se pudo asignar correlativo para la serie " + serie);
    }

    private String allocateNext(String serie) {
        ComprobanteSeq seq = comprobanteSeqRepository.findBySerieForUpdate(serie)
                .orElseGet(() -> {
                    int ultimo = maxExistingNumero(serie);
                    ComprobanteSeq nuevo = new ComprobanteSeq(null, serie, ultimo);
                    return comprobanteSeqRepository.saveAndFlush(nuevo);
                });

        seq.setUltimoNumero(seq.getUltimoNumero() + 1);
        comprobanteSeqRepository.saveAndFlush(seq);
        return String.format("%010d", seq.getUltimoNumero());
    }

    private int maxExistingNumero(String serie) {
        int ultimo = 0;
        for (Venta v : ventaRepository.findBySerie(serie)) {
            ultimo = Math.max(ultimo, parseNumero(v.getNumero()));
        }
        for (Pago p : pagoRepository.findBySerie(serie)) {
            ultimo = Math.max(ultimo, parseNumero(p.getNumero()));
        }
        return ultimo;
    }

    private int parseNumero(String numero) {
        if (numero == null || !numero.matches("\\d+")) {
            return 0;
        }
        try {
            return Integer.parseInt(numero);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
