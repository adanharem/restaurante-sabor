package com.adanharem.restaurante.web;

import com.adanharem.restaurante.model.Cliente;
import com.adanharem.restaurante.model.EstadoPedido;
import com.adanharem.restaurante.model.Pedido;
import com.adanharem.restaurante.model.Producto;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.repository.PedidoRepository;
import com.adanharem.restaurante.repository.ProductoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Comprueba las correcciones del flujo de compra.
 */
@Transactional
@DisplayName("Flujo de pedidos")
class PedidoTest extends BaseWebTest {

    @Autowired private ProductoRepository productoRepository;
    @Autowired private PedidoRepository pedidoRepository;
    @Autowired private ClienteRepository clienteRepository;

    @Test
    @WithAnonymousUser
    @DisplayName("Un invitado puede completar su compra")
    void invitadoPuedeComprar() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();

        // Antes, /api/pedidos exigía sesión: el POST devolvía una redirección al
        // login y el navegador mostraba el ticket igualmente, sin guardar nada.
        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("""
                    {
                      "items": [ { "productoId": %d, "cantidad": 2 } ],
                      "cliente": {
                        "nombre": "Invitado", "apellido": "Sin Cuenta",
                        "correo": "invitado.%d@ejemplo.com",
                        "telefono": "5511112222", "direccion": "Calle 1"
                      }
                    }
                    """.formatted(producto.getId(), System.nanoTime())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    @WithAnonymousUser
    @DisplayName("El importe lo calcula el servidor: el total enviado por el cliente se ignora")
    void noSePuedeManipularElPrecio() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();
        double esperado = producto.getPrice() * 3;

        // Se envía un "total" ridículo junto con los artículos.
        var resultado = mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("""
                    {
                      "total": 0.01,
                      "items": [ { "productoId": %d, "cantidad": 3 } ],
                      "cliente": { "nombre": "Listillo", "correo": "listillo.%d@ejemplo.com" }
                    }
                    """.formatted(producto.getId(), System.nanoTime())))
            .andExpect(status().isOk())
            .andReturn();

        Long id = com.jayway.jsonpath.JsonPath.parse(
            resultado.getResponse().getContentAsString()).read("$.id", Long.class);

        Pedido guardado = pedidoRepository.findById(id).orElseThrow();
        assertEquals(esperado, guardado.getTotal(), 0.001,
            "El total debe salir del catálogo, no del cuerpo de la petición.");
        assertNotEquals(0.01, guardado.getTotal());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Un producto inexistente se rechaza con 400 y un mensaje claro")
    void productoInexistente() throws Exception {
        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("{\"items\":[{\"productoId\": 99999999, \"cantidad\": 1}]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Cantidades fuera de rango se rechazan")
    void cantidadInvalida() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();

        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("{\"items\":[{\"productoId\": %d, \"cantidad\": 0}]}".formatted(producto.getId())))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("{\"items\":[{\"productoId\": %d, \"cantidad\": 500}]}".formatted(producto.getId())))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("Dos compras con el mismo correo reutilizan el cliente en lugar de duplicarlo")
    void clienteNoSeDuplica() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();
        String correo = "recurrente." + System.nanoTime() + "@ejemplo.com";

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/pedidos").with(csrf())
                    .contentType("application/json")
                    .content("""
                        {
                          "items": [ { "productoId": %d, "cantidad": 1 } ],
                          "cliente": { "nombre": "Cliente", "apellido": "Recurrente",
                                       "correo": "%s", "telefono": "5511112222" }
                        }
                        """.formatted(producto.getId(), correo)))
                .andExpect(status().isOk());
        }

        long cuantos = clienteRepository.findAll().stream()
            .filter(c -> correo.equalsIgnoreCase(c.getCorreo()))
            .count();
        assertEquals(1, cuantos, "El CascadeType.ALL anterior insertaba un cliente nuevo por cada pedido.");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("Un estado de pedido inválido devuelve 400 en lugar de romper el tablero")
    void estadoInvalido() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();
        var resultado = mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("{\"items\":[{\"productoId\": %d, \"cantidad\": 1}]}".formatted(producto.getId())))
            .andReturn();

        Long id = com.jayway.jsonpath.JsonPath.parse(
            resultado.getResponse().getContentAsString()).read("$.id", Long.class);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/pedidos/" + id + "/estado").with(csrf())
                .contentType("application/json")
                .content("{\"estado\":\"ESTADO_INVENTADO\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());

        // Un estado válido sí se aplica.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/pedidos/" + id + "/estado").with(csrf())
                .contentType("application/json")
                .content("{\"estado\":\"PREPARANDO\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("PREPARANDO"));

        assertEquals(EstadoPedido.PREPARANDO, pedidoRepository.findById(id).orElseThrow().getEstado());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("El resumen del pedido no difunde los datos personales del cliente")
    void resumenSinDatosPersonales() throws Exception {
        Producto producto = productoRepository.findAll().getFirst();

        mockMvc.perform(post("/api/pedidos").with(csrf())
                .contentType("application/json")
                .content("""
                    {
                      "items": [ { "productoId": %d, "cantidad": 1 } ],
                      "cliente": { "nombre": "Privado", "correo": "privado.%d@ejemplo.com",
                                   "telefono": "5599998888", "direccion": "Domicilio secreto" }
                    }
                    """.formatted(producto.getId(), System.nanoTime())))
            .andExpect(status().isOk())
            // El WebSocket y la API devuelven un resumen, no la entidad completa.
            .andExpect(jsonPath("$.cliente").doesNotExist())
            .andExpect(content().string(org.hamcrest.Matchers.not(
                org.hamcrest.Matchers.containsString("Domicilio secreto"))));
    }

    @Test
    @DisplayName("Eliminar un pedido ya no arrastra al cliente")
    void borrarPedidoConservaCliente() {
        Cliente cliente = new Cliente();
        cliente.setNombre("Persistente");
        cliente.setApellido("Cliente");
        cliente.setCorreo("persistente." + System.nanoTime() + "@ejemplo.com");
        cliente.setTelefono("5512345678");
        cliente = clienteRepository.save(cliente);

        Pedido pedido = new Pedido();
        pedido.setTotal(100.0);
        pedido.setDetalles("1x Prueba");
        pedido.setCliente(cliente);
        pedido = pedidoRepository.save(pedido);

        pedidoRepository.delete(pedido);

        assertTrue(clienteRepository.findById(cliente.getId()).isPresent(),
            "Con CascadeType.ALL, borrar el pedido borraba también al cliente.");
    }
}
