package com.sportcourt.backend.repository;

import com.sportcourt.backend.model.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    Optional<Usuario> findByUsuarioIgnoreCase(String usuario);

    Optional<Usuario> findByDni(String dni);

    @Query("""
            SELECT u FROM Usuario u
            WHERE LOWER(COALESCE(u.dni, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.nombre, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.nombres, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.apellidos, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.usuario, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.rol, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(COALESCE(u.estado, '')) LIKE LOWER(CONCAT('%', :termino, '%'))
            """)
    List<Usuario> buscarPorTermino(@Param("termino") String termino);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u FROM Usuario u
            WHERE LOWER(u.rol) = 'admin'
              AND (u.estado IS NULL OR UPPER(u.estado) = 'ACTIVO')
            ORDER BY u.id
            """)
    List<Usuario> bloquearAdministradoresActivos();
}