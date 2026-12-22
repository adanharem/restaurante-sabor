package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.model.EstadoPedido;
import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.repository.PedidoRepository;
import com.adanharem.restaurante.repository.ProductoRepository;
import com.adanharem.restaurante.service.PedidoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private static final int PEDIDOS_RECIENTES = 10;

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ClienteRepository clienteRepository;
    private final PedidoService pedidoService;

    public DashboardController(PedidoRepository pedidoRepository,
                               ProductoRepository productoRepository,
                               ClienteRepository clienteRepository,
                               PedidoService pedidoService) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.clienteRepository = clienteRepository;
        this.pedidoService = pedidoService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        Double totalVentas = pedidoRepository.sumTotalVentas();
        Long totalPedidos = pedidoRepository.countPedidos();

        model.addAttribute("totalVentas", totalVentas == null ? 0.0 : totalVentas);
        model.addAttribute("totalPedidos", totalPedidos == null ? 0L : totalPedidos);
        model.addAttribute("totalClientes", clienteRepository.count());
        model.addAttribute("totalProductos", productoRepository.count());
        model.addAttribute("pedidosPendientes", pedidoRepository.countByEstado(EstadoPedido.PENDIENTE));
        model.addAttribute("pedidosEntregados", pedidoRepository.countByEstado(EstadoPedido.ENTREGADO));

        // El límite se aplica en la consulta; antes se traía la tabla entera
        // a memoria y se recortaba con subList.
        model.addAttribute("pedidos", pedidoService.recientes(PEDIDOS_RECIENTES));

        // Datos reales para la gráfica, en lugar de la curva simulada anterior.
        PedidoService.VentasSemana semana = pedidoService.ventasUltimaSemana();
        model.addAttribute("graficaDias", semana.dias());
        model.addAttribute("graficaImportes", semana.importes());

        model.addAttribute("estadoEtiquetas", java.util.List.of("Pendientes", "Preparando", "Listos", "Entregados", "Cancelados"));
        model.addAttribute("estadoValores", java.util.List.of(
            pedidoRepository.countByEstado(EstadoPedido.PENDIENTE),
            pedidoRepository.countByEstado(EstadoPedido.PREPARANDO),
            pedidoRepository.countByEstado(EstadoPedido.LISTO),
            pedidoRepository.countByEstado(EstadoPedido.ENTREGADO),
            pedidoRepository.countByEstado(EstadoPedido.CANCELADO)
        ));

        return "dashboard";
    }

    @GetMapping("/dashboard/pedidos-live")
    public String pedidosLive() {
        return "pedidos-live";
    }

    /**
     * Manual de uso del sistema. Accesible a todo el personal, no sólo a
     * administración: los apartados de cada sección indican qué rol la abre.
     */
    @GetMapping("/dashboard/manual")
    public String manual() {
        return "manual";
    }

    @GetMapping("/dashboard/productos")
    @PreAuthorize("hasRole('" + Rol.ADMIN + "')")
    public String dashboardProductos() {
        return "dashboard-productos";
    }
}
