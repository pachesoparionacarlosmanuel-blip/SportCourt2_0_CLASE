package com.sportcourt.backend.config;

import com.sportcourt.backend.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private UsuarioService usuarioService;

    @Test
    void mecanismoDesactivadoNoIntentaCrearAdministrador() {
        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                usuarioService,
                false,
                "CarlosPacheco_Administrador@sportcourt.com.pe",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos");

        runner.run(null);

        verify(usuarioService, never()).crearPrimerAdministrador(
                any(),
                any(),
                any(),
                any(),
                any(),
                any());
    }

    @Test
    void mecanismoActivadoUsaLosValoresConfigurados() {
        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                usuarioService,
                true,
                "CarlosPacheco_Administrador@sportcourt.com.pe",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos");
        when(usuarioService.crearPrimerAdministrador(
                "CarlosPacheco_Administrador@sportcourt.com.pe",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos")).thenReturn(Optional.empty());

        runner.run(null);

        verify(usuarioService).crearPrimerAdministrador(
                eq("CarlosPacheco_Administrador@sportcourt.com.pe"),
                eq("ClaveBootstrap123"),
                eq("12345679"),
                eq("Carlos"),
                eq("Pacheco"),
                eq("Carlos"));
    }
}
