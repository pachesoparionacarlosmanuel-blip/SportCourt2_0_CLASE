package com.sportcourt.backend.repository;

import com.sportcourt.backend.model.CatalogoDeporte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CatalogoDeporteRepository extends JpaRepository<CatalogoDeporte, Integer> {

    Optional<CatalogoDeporte> findByValorIgnoreCase(String valor);

    List<CatalogoDeporte> findAllByOrderByValorAsc();
}
