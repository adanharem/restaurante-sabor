package com.adanharem.restaurante.service;

import com.adanharem.restaurante.dto.NuevoPedidoRequest;
import com.adanharem.restaurante.model.Cliente;
import com.adanharem.restaurante.model.EstadoPedido;
import com.adanharem.restaurante.model.Pedido;
import com.adanharem.restaurante.model.Producto;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.repository.PedidoRepository;
import com.adanharem.restaurante.repository.ProductoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.stream.Collectors;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ClienteRepository clienteRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public PedidoService(PedidoRepository pedidoRepository,
                         ProductoRepository productoRepository,
                         ClienteRepository clienteRepository,
                         SimpMessagingTemplate messagingTemplate) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.clienteRepository = clienteRepository;
        this.messagingTemplate = messagingTemplate;
    }

    /** Excepción de negocio para devolver 400 con un mensaje útil. */
    public static class PedidoInvalidoException extends RuntimeException {
        public PedidoInvalidoException(String mensaje) {
            super(mensaje);
        }
    }

    /**
     * Registra la compra recalculando el importe desde el catálogo.
     */
    @Transactional
    public Pedido crear(NuevoPedidoRequest peticion) {
        if (peticion.getItems() == null || peticion.getItems().isEmpty()) {
            throw new PedidoInvalidoException("El carrito está vacío.");
        }

        BigDecimal total = BigDecimal.ZERO;
        StringJoiner detalles = new StringJoiner(", ");

        for (NuevoPedidoRequest.Item item : peticion.getItems()) {
            Producto producto = productoRepository.findById(item.getProductoId())
                .orElseThrow(() -> new PedidoInvalidoException(
                    "El producto solicitado ya no está disponible en el menú."));

            BigDecimal precio = BigDecimal.valueOf(producto.getPrice());
            total = total.add(precio.multiply(BigDecimal.valueOf(item.getCantidad())));
            detalles.add(item.getCantidad() + "x " + producto.getName());
        }

        Pedido pedido = new Pedido();
        pedido.setTotal(total.setScale(2, RoundingMode.HALF_UP).doubleValue());
        pedido.setDetalles(detalles.toString());
        pedido.setFecha(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setCliente(resolverCliente(peticion.getCliente()));

        Pedido guardado = pedidoRepository.save(pedido);
        notificar(guardado);
        return guardado;
    }

    /**
     * Reutiliza el cliente si el correo ya existe, en lugar de insertar un
     * duplicado por cada compra (efecto del antiguo CascadeType.ALL).
     */
    private Cliente resolverCliente(NuevoPedidoRequest.DatosCliente datos) {
        if (datos == null || datos.getCorreo() == null || datos.getCorreo().isBlank()) {
            return null;
        }

        String correo = datos.getCorreo().trim().toLowerCase();
        Optional<Cliente> existente = clienteRepository.findByCorreoIgnoreCase(correo);

        Cliente cliente = existente.orElseGet(Cliente::new);
        cliente.setCorreo(correo);
        if (tieneValor(datos.getNombre())) {
            cliente.setNombre(datos.getNombre().trim());
        }
        if (tieneValor(datos.getApellido())) {
            cliente.setApellido(datos.getApellido().trim());
        }
        if (tieneValor(datos.getTelefono())) {
            cliente.setTelefono(datos.getTelefono().trim());
        }
        if (tieneValor(datos.getDireccion())) {
            cliente.setDireccion(datos.getDireccion().trim());
        }
        // Red de seguridad para peticiones que no envíen apellido (la entidad
        // exige entre 2 y 60 caracteres y el guardado fallaría con una
        // ConstraintViolationException en tiempo de persistencia).
        if (!tieneValor(cliente.getApellido())) {
            cliente.setApellido("N/D");
        }
        if (!tieneValor(cliente.getNombre())) {
            cliente.setNombre("Invitado");
        }
        if (!tieneValor(cliente.getTelefono())) {
            cliente.setTelefono("0000000");
        }
        return clienteRepository.save(cliente);
    }

    private boolean tieneValor(String valor) {
        return valor != null && !valor.isBlank();
    }

    @Transactional
    public Optional<Pedido> cambiarEstado(Long id, EstadoPedido nuevoEstado) {
        return pedidoRepository.findById(id).map(pedido -> {
            pedido.setEstado(nuevoEstado);
            Pedido actualizado = pedidoRepository.save(pedido);
            notificar(actualizado);
            return actualizado;
        });
    }

    @Transactional(readOnly = true)
    public List<Pedido> activos() {
        return pedidoRepository.findActivos();
    }

    @Transactional(readOnly = true)
    public List<Pedido> recientes(int cantidad) {
        return pedidoRepository.findRecientes(PageRequest.of(0, cantidad));
    }

    /**
     * Ingresos reales de los últimos siete días, listos para la gráfica.
     *
     * <p>El panel dibujaba una curva inventada a partir del total acumulado
     * (0.4x, 0.6x, 0.8x…), lo que daba una sensación de dato real que no lo era.
     */
    @Transactional(readOnly = true)
    public VentasSemana ventasUltimaSemana() {
        LocalDateTime desde = LocalDate.now().minusDays(6).atStartOfDay();

        Map<LocalDate, Double> porDia = pedidoRepository
            .findByFechaGreaterThanEqualOrderByFechaAsc(desde).stream()
            .filter(p -> p.getEstado() != EstadoPedido.CANCELADO && p.getFecha() != null)
            .collect(Collectors.groupingBy(
                p -> p.getFecha().toLocalDate(),
                Collectors.summingDouble(p -> p.getTotal() == null ? 0.0 : p.getTotal())
            ));

        DateTimeFormatter etiqueta = DateTimeFormatter.ofPattern("dd MMM", Locale.of("es", "MX"));
        List<String> dias = new ArrayList<>();
        List<Double> importes = new ArrayList<>();

        for (int i = 6; i >= 0; i--) {
            LocalDate dia = LocalDate.now().minusDays(i);
            dias.add(dia.format(etiqueta));
            importes.add(porDia.getOrDefault(dia, 0.0));
        }
        return new VentasSemana(dias, importes);
    }

    public record VentasSemana(List<String> dias, List<Double> importes) {
    }

    /**
     * Pedido de demostración para el tablero en vivo. Se genera en el servidor
     * a partir de productos reales para no exponer un endpoint que acepte
     * importes arbitrarios.
     */
    @Transactional
    public Pedido crearDemo() {
        List<Producto> catalogo = productoRepository.findAll();
        if (catalogo.isEmpty()) {
            throw new PedidoInvalidoException("No hay productos en el menú para generar una demostración.");
        }

        NuevoPedidoRequest peticion = new NuevoPedidoRequest();
        java.util.Random azar = new java.util.Random();
        int cuantos = 1 + azar.nextInt(Math.min(3, catalogo.size()));

        List<NuevoPedidoRequest.Item> items = new java.util.ArrayList<>();
        java.util.Collections.shuffle(catalogo);
        for (int i = 0; i < cuantos; i++) {
            NuevoPedidoRequest.Item item = new NuevoPedidoRequest.Item();
            item.setProductoId(catalogo.get(i).getId());
            item.setCantidad(1 + azar.nextInt(3));
            items.add(item);
        }
        peticion.setItems(items);
        return crear(peticion);
    }

    private void notificar(Pedido pedido) {
        messagingTemplate.convertAndSend("/topic/pedidos", PedidoResumen.de(pedido));
    }

    /**
     * Carga útil del WebSocket. El tablero sólo necesita id, total, detalles y
     * estado: enviar la entidad completa difundía nombre, correo, teléfono y
     * dirección del cliente a todo el que estuviera suscrito al topic.
     */
    public record PedidoResumen(
        /** Como texto: ver la nota sobre unique_rowid() en {@link com.adanharem.restaurante.model.Mesa}. */
        @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
        Long id,
        Double total,
        String detalles,
        String estado,
        String fecha
    ) {
        public static PedidoResumen de(Pedido pedido) {
            return new PedidoResumen(
                pedido.getId(),
                pedido.getTotal(),
                pedido.getDetalles(),
                pedido.getEstado() == null ? EstadoPedido.PENDIENTE.name() : pedido.getEstado().name(),
                pedido.getFechaTexto()
            );
        }
    }
}
