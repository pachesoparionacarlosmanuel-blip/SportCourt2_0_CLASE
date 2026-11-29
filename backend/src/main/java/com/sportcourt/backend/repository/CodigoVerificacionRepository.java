package com.sportcourt.backend.repository;

import com.sportcourt.backend.model.CodigoVerificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CodigoVerificacionRepository extends JpaRepository<CodigoVerificacion, Long> {

    /** Código vigente más reciente (sin usar) para un correo y tipo. */
    Optional<CodigoVerificacion> findFirstByEmailAndTipoAndUsadoFalseOrderByCreadoEnDescIdDesc(
            String email, CodigoVerificacion.Tipo tipo);

    /** Último código emitido (usado o no), para el tiempo mínimo entre envíos. */
    Optional<CodigoVerificacion> findFirstByEmailAndTipoOrderByCreadoEnDescIdDesc(
            String email, CodigoVerificacion.Tipo tipo);

    /** Códigos emitidos desde una fecha, para el límite de envíos por hora. */
    long countByEmailAndTipoAndCreadoEnAfter(String email, CodigoVerificacion.Tipo tipo, LocalDateTime desde);

    /** Invalida los códigos anteriores al emitir uno nuevo. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CodigoVerificacion c SET c.usado = true "
            + "WHERE c.email = :email AND c.tipo = :tipo AND c.usado = false")
    int invalidarPendientes(@Param("email") String email, @Param("tipo") CodigoVerificacion.Tipo tipo);
}
