package com.adanharem.restaurante.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifica el renderizado de todas las vistas y las reglas de autorización.
 *
 * <p>Ejecuta la pila completa de Spring MVC (incluido Thymeleaf y Spring
 * Security) sin abrir un puerto, de modo que un error en un fragmento o en una
 * expresión de plantilla se detecta aquí y no en producción.
 */
@DisplayName("Vistas y reglas de seguridad")
class SeguridadYVistasTest extends BaseWebTest {


    // ================= Páginas públicas =================

    @Test
    @WithAnonymousUser
    @DisplayName("Las páginas públicas renderizan para un visitante anónimo")
    void paginasPublicas() throws Exception {
        String[][] rutas = {
            { "/",          "index" },
            { "/menu",      "productos" },
            { "/reservas",  "clientes" },
            { "/contacto",  "contacto" },
            { "/login",     "login" },
            { "/registro",  "registro" }
        };

        for (String[] ruta : rutas) {
            mockMvc.perform(get(ruta[0]))
                .andExpect(status().isOk())
                .andExpect(view().name(ruta[1]));
        }
    }

    @Test
    @WithAnonymousUser
    @DisplayName("La portada incluye navegación, carrito y pie de página")
    void portadaCompleta() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            // El logo se compone como Restaurante<span>Sabor</span>.
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Restaurante<span>Sabor</span>")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("nav-toggle")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("cart-sidebar")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("site-footer")))
            // Un visitante sin sesión ve "Iniciar sesión", no "Salir".
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Iniciar sesión")));
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("Un usuario autenticado ve su perfil y el botón de salir")
    void navegacionAutenticada() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Mi Perfil")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Salir")))
            // Sin rol de personal no debe aparecer el enlace al panel.
            .andExpect(content().string(org.hamcrest.Matchers.not(
                org.hamcrest.Matchers.containsString("link-panel"))));
    }

    // ================= Zona de administración =================

    @Test
    @WithAnonymousUser
    @DisplayName("El panel redirige al login cuando no hay sesión")
    void panelExigeSesion() throws Exception {
        for (String ruta : new String[]{ "/dashboard", "/dashboard/clientes", "/dashboard/productos" }) {
            mockMvc.perform(get(ruta))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("Un cliente no puede entrar al panel de administración")
    void clienteNoEntraAlPanel() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboard/clientes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "mesero", roles = "MESERO")
    @DisplayName("El personal accede al panel pero no a la gestión de clientes ni de menú")
    void personalConAccesoParcial() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(status().isOk());
        // Estas dos secciones son exclusivas de administración.
        mockMvc.perform(get("/dashboard/clientes")).andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboard/productos")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("El administrador renderiza todas las vistas del panel")
    void vistasDelPanel() throws Exception {
        mockMvc.perform(get("/dashboard"))
            .andExpect(status().isOk()).andExpect(view().name("dashboard"));

        mockMvc.perform(get("/dashboard/clientes"))
            .andExpect(status().isOk()).andExpect(view().name("dashboard-clientes"));

        mockMvc.perform(get("/dashboard/productos"))
            .andExpect(status().isOk()).andExpect(view().name("dashboard-productos"));

        mockMvc.perform(get("/dashboard/pedidos-live"))
            .andExpect(status().isOk()).andExpect(view().name("pedidos-live"));

        mockMvc.perform(get("/dashboard/empleados/nuevo"))
            .andExpect(status().isOk()).andExpect(view().name("registro-empleado"));

        mockMvc.perform(get("/dashboard/manual"))
            .andExpect(status().isOk()).andExpect(view().name("manual"));
    }

    @Test
    @WithMockUser(username = "cocinero", roles = "COCINERO")
    @DisplayName("El manual de usuario está disponible para todo el personal")
    void manualParaTodoElPersonal() throws Exception {
        mockMvc.perform(get("/dashboard/manual"))
            .andExpect(status().isOk())
            .andExpect(view().name("manual"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Manual de Usuario")))
            // El índice debe enlazar los once apartados.
            .andExpect(content().string(org.hamcrest.Matchers.containsString("11 · Avisos y problemas")));
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("El manual no es accesible para un cliente")
    void manualCerradoAClientes() throws Exception {
        mockMvc.perform(get("/dashboard/manual")).andExpect(status().isForbidden());
    }

    // ================= API =================

    @Test
    @WithAnonymousUser
    @DisplayName("El catálogo es público en lectura pero cerrado en escritura")
    void catalogoPublicoSoloLectura() throws Exception {
        mockMvc.perform(get("/api/productos"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(post("/api/productos").with(csrf())
                .contentType("application/json")
                .content("{\"name\":\"Pirata\",\"category\":\"X\",\"price\":1,\"image\":\"a.png\",\"unit\":\"pza\"}"))
            .andExpect(status().is(org.hamcrest.Matchers.oneOf(401, 403)));
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("Un cliente no puede modificar el menú ni listar los pedidos")
    void clienteSinAccesoALaApiDeGestion() throws Exception {
        // Antes, cualquier usuario autenticado podía crear y borrar platillos.
        mockMvc.perform(post("/api/productos").with(csrf())
                .contentType("application/json")
                .content("{\"name\":\"Pirata\",\"category\":\"X\",\"price\":1,\"image\":\"a.png\",\"unit\":\"pza\"}"))
            .andExpect(status().isForbidden());

        // Y podía listar los pedidos con los datos personales de todos.
        mockMvc.perform(get("/api/pedidos")).andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Sin token CSRF, una escritura se rechaza")
    void csrfObligatorio() throws Exception {
        mockMvc.perform(post("/api/pedidos")
                .contentType("application/json")
                .content("{\"items\":[]}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("/api/perfil nunca expone la contraseña")
    void perfilNoFiltraContrasena() throws Exception {
        mockMvc.perform(get("/api/perfil"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("admin"))
            // El endpoint devolvía la entidad completa, con el hash BCrypt dentro.
            .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @WithMockUser(username = "cliente", roles = "USER")
    @DisplayName("Un estado de pedido inválido devuelve 400, no un error 500")
    void estadoDePedidoInvalido() throws Exception {
        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("{\"items\":[]}"))
            .andExpect(status().isBadRequest());
    }
}
