package com.adanharem.restaurante.web;

import com.adanharem.restaurante.model.Cliente;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Ejercita el CRUD de clientes a través de la pila web real.
 *
 * <p>Complementa a las pruebas Selenium: éstas comprueban la lógica de servidor
 * (validación, mensajes, paginación, redirecciones) sin necesitar un navegador,
 * mientras que Selenium valida la experiencia en el navegador de verdad.
 *
 * <p>Cada prueba es transaccional y se revierte al terminar, de modo que la
 * base de datos queda igual que antes de ejecutarlas.
 */
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
@DisplayName("CRUD de clientes")
class ClienteCrudTest extends BaseWebTest {

    @Autowired private ClienteRepository clienteRepository;
    @Autowired private ClienteService clienteService;

    private static String correoUnico(String prefijo) {
        return prefijo + "." + System.nanoTime() + "@ejemplo.com";
    }

    @Test
    @DisplayName("Alta de un cliente válido")
    void altaValida() throws Exception {
        String correo = correoUnico("alta");

        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "Juan")
                .param("apellido", "Pérez")
                .param("telefono", "5512345678")
                .param("correo", correo))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("/dashboard/clientes**"));

        Cliente guardado = clienteRepository.findByCorreoIgnoreCase(correo).orElseThrow();
        assertEquals("Juan", guardado.getNombre());
        assertEquals("Pérez", guardado.getApellido());
        assertEquals("Juan Pérez", guardado.getNombreCompleto());
    }

    @Test
    @DisplayName("Campos obligatorios vacíos: se repinta el formulario con los errores")
    void camposObligatorios() throws Exception {
        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "")
                .param("apellido", "")
                .param("telefono", "")
                .param("correo", ""))
            .andExpect(status().isOk())
            .andExpect(view().name("dashboard-clientes"))
            .andExpect(model().attributeHasFieldErrors("cliente", "nombre", "apellido", "correo", "telefono"))
            .andExpect(content().string(containsString("El nombre es obligatorio")));
    }

    @Test
    @DisplayName("Correo con formato inválido")
    void correoInvalido() throws Exception {
        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "Formato")
                .param("apellido", "Malo")
                .param("telefono", "5512345678")
                .param("correo", "no-es-un-correo"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("cliente", "correo"))
            .andExpect(content().string(containsString("El correo debe tener un formato válido")));
    }

    @Test
    @DisplayName("Teléfono con letras")
    void telefonoInvalido() throws Exception {
        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "Tel")
                .param("apellido", "Malo")
                .param("telefono", "no-es-un-telefono")
                .param("correo", correoUnico("tel")))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("cliente", "telefono"));
    }

    @Test
    @DisplayName("Correo duplicado: mensaje claro en lugar de error 500")
    void correoDuplicado() throws Exception {
        String correo = correoUnico("dup");

        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "Primero").param("apellido", "Registro")
                .param("telefono", "5510101010").param("correo", correo))
            .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "Segundo").param("apellido", "Registro")
                .param("telefono", "5520202020").param("correo", correo))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("cliente", "correo"))
            .andExpect(content().string(containsString("Ya existe otro cliente registrado con ese correo.")));
    }

    @Test
    @DisplayName("Edición de un cliente existente")
    void edicion() throws Exception {
        Cliente cliente = nuevoCliente("Original", "Apellido", correoUnico("edit"));

        mockMvc.perform(get("/dashboard/clientes/editar/" + cliente.getId()))
            .andExpect(status().isOk())
            .andExpect(model().attribute("editando", true))
            .andExpect(content().string(containsString("Original")));

        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("id", String.valueOf(cliente.getId()))
                .param("nombre", "Modificado")
                .param("apellido", "Apellido")
                .param("telefono", "5599887766")
                .param("correo", cliente.getCorreo()))
            .andExpect(status().is3xxRedirection());

        Cliente actualizado = clienteRepository.findById(cliente.getId()).orElseThrow();
        assertEquals("Modificado", actualizado.getNombre());
        assertEquals("5599887766", actualizado.getTelefono());
    }

    @Test
    @DisplayName("Editar un cliente inexistente redirige con aviso")
    void edicionInexistente() throws Exception {
        mockMvc.perform(get("/dashboard/clientes/editar/99999999"))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attributeExists("error"));
    }

    @Test
    @DisplayName("Baja de un cliente sin pedidos")
    void baja() throws Exception {
        Cliente cliente = nuevoCliente("Borrable", "Temporal", correoUnico("del"));

        mockMvc.perform(post("/dashboard/clientes/eliminar/" + cliente.getId()).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attributeExists("exito"));

        assertFalse(clienteRepository.findById(cliente.getId()).isPresent(),
            "El cliente debería haberse eliminado.");
    }

    @Test
    @DisplayName("Búsqueda por nombre, apellido y correo")
    void busqueda() throws Exception {
        String correo = correoUnico("buscable");
        nuevoCliente("Valentina", "Núñez", correo);

        for (String termino : new String[]{ "Valentina", "Núñez", correo }) {
            mockMvc.perform(get("/dashboard/clientes").param("buscar", termino))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Valentina")));
        }

        mockMvc.perform(get("/dashboard/clientes").param("buscar", "zzz-no-existe-zzz"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("totalClientes", 0L))
            .andExpect(content().string(containsString("No hay clientes que coincidan")));
    }

    @Test
    @DisplayName("La paginación expone los atributos correctos")
    void paginacion() throws Exception {
        for (int i = 0; i < 7; i++) {
            nuevoCliente("Pagina" + i, "Prueba", correoUnico("pag" + i));
        }

        mockMvc.perform(get("/dashboard/clientes").param("page", "0"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("paginaActual", 0))
            .andExpect(model().attributeExists("totalPaginas"));

        // Una página fuera de rango no debe devolver una tabla vacía.
        mockMvc.perform(get("/dashboard/clientes").param("page", "999"))
            .andExpect(status().isOk())
            .andExpect(result -> {
                Integer pagina = (Integer) result.getModelAndView().getModel().get("paginaActual");
                Integer total = (Integer) result.getModelAndView().getModel().get("totalPaginas");
                assertTrue(pagina < total, "Debería haber retrocedido a la última página real.");
            });
    }

    @Test
    @DisplayName("Los datos se normalizan al guardar (espacios y mayúsculas del correo)")
    void normalizacion() throws Exception {
        String correo = correoUnico("Normaliza").toUpperCase();

        mockMvc.perform(post("/dashboard/clientes/guardar").with(csrf())
                .param("nombre", "  Espacios  ")
                .param("apellido", "  Sobrantes  ")
                .param("telefono", " 5512345678 ")
                .param("correo", "  " + correo + "  "))
            .andExpect(status().is3xxRedirection());

        Cliente guardado = clienteRepository.findByCorreoIgnoreCase(correo).orElseThrow();
        assertEquals("Espacios", guardado.getNombre());
        assertEquals("Sobrantes", guardado.getApellido());
        assertEquals(correo.toLowerCase(), guardado.getCorreo());
    }

    private Cliente nuevoCliente(String nombre, String apellido, String correo) {
        Cliente cliente = new Cliente();
        cliente.setNombre(nombre);
        cliente.setApellido(apellido);
        cliente.setCorreo(correo);
        cliente.setTelefono("5500000000");
        return clienteService.guardar(cliente);
    }
}
