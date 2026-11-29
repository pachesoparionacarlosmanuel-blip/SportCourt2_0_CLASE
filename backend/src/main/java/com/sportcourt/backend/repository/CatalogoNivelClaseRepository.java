package com.sportcourt.backend.repository;

import com.sportcourt.backend.model.CatalogoNivelClase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CatalogoNivelClaseRepository extends JpaRepository<CatalogoNivelClase, Integer> {

    Optional<CatalogoNivelClase> findByValorIgnoreCase(String valor);

    List<CatalogoNivelClase> findAllByOrderByValorAsc();
}
