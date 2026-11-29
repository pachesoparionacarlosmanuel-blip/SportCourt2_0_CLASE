package com.sportcourt.backend.service;

import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.repository.CatalogoDeporteRepository;
import com.sportcourt.backend.repository.CatalogoNivelClaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CatalogoService {

    private final CatalogoDeporteRepository deporteRepository;
    private final CatalogoNivelClaseRepository nivelClaseRepository;

    public CatalogoService(
            CatalogoDeporteRepository deporteRepository,
            CatalogoNivelClaseRepository nivelClaseRepository) {
        this.deporteRepository = deporteRepository;
        this.nivelClaseRepository = nivelClaseRepository;
    }

    public List<String> listarDeportes() {
        return deporteRepository.findAllByOrderByValorAsc().stream()
                .map(catalogo -> catalogo.getValor())
                .toList();
    }

    public List<String> listarNivelesClase() {
        return nivelClaseRepository.findAllByOrderByValorAsc().stream()
                .map(catalogo -> catalogo.getValor())
                .toList();
    }

    public void validarDeporte(String valor) {
        if (!existeValor(deporteRepository.findAllByOrderByValorAsc().stream()
                .map(catalogo -> catalogo.getValor()).toList(), valor)) {
            throw new BusinessException("El deporte no existe en el catálogo");
        }
    }

    public void validarNivelClase(String valor) {
        if (!existeValor(nivelClaseRepository.findAllByOrderByValorAsc().stream()
                .map(catalogo -> catalogo.getValor()).toList(), valor)) {
            throw new BusinessException("El nivel de clase no existe en el catálogo");
        }
    }

    private boolean existeValor(List<String> valores, String valor) {
        if (valor == null || valor.isBlank()) {
            return false;
        }
        String buscado = normalizar(valor);
        return valores.stream().anyMatch(actual -> normalizar(actual).equals(buscado));
    }

    private String normalizar(String valor) {
        return Normalizer.normalize(valor.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
