package com.adanharem.restaurante.web;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/**
 * Base de las pruebas de la capa web.
 *
 * <p>MockMvc se construye a mano aplicando {@code springSecurity()}. Sin ese
 * configurador la cadena de filtros se registra igualmente (las rutas
 * protegidas responden 302), pero {@code @WithMockUser} no llega a inyectar la
 * autenticación en el contexto: todas las peticiones se evalúan como anónimas
 * y las reglas por rol nunca se ejercitan de verdad.
 */
@SpringBootTest
public abstract class BaseWebTest {

    @Autowired
    private WebApplicationContext contexto;

    protected MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
            .apply(springSecurity())
            .build();
    }
}
