package com.sportcourt.backend.repository;

import com.sportcourt.backend.model.Pago;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    Optional<Pago> findByReservaId(Integer reservaId);
    Optional<Pago> findByInscripcionId(Integer inscripcionId);
    List<Pago> findByUsuarioIdOrderByCreadoEnDesc(Integer usuarioId);
    List<Pago> findAllByOrderByCreadoEnDesc();
    List<Pago> findByEstadoOrderByCreadoEnAsc(String estado);
    boolean existsByNumeroOperacion(String numeroOperacion);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pago p WHERE p.id = :id")
    Optional<Pago> findByIdForUpdate(@Param("id") Long id);
}
