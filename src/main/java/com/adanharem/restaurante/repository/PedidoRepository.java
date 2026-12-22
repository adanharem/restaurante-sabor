package com.adanharem.restaurante.repository;

import com.adanharem.restaurante.model.EstadoPedido;
import com.adanharem.restaurante.model.Pedido;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    /** COALESCE evita el null cuando todavía no hay pedidos. */
    @Query("SELECT COALESCE(SUM(p.total), 0) FROM Pedido p WHERE p.estado <> com.adanharem.restaurante.model.EstadoPedido.CANCELADO")
    Double sumTotalVentas();

    @Query("SELECT COUNT(p) FROM Pedido p")
    Long countPedidos();

    long countByEstado(EstadoPedido estado);

    /** Evita borrar un cliente que dejaría pedidos huérfanos. */
    boolean existsByClienteId(Long clienteId);

    /**
     * Últimos pedidos. Antes el dashboard traía la tabla completa a memoria y
     * recortaba con subList; ahora el límite se aplica en la base de datos.
     */
    @Query("SELECT p FROM Pedido p LEFT JOIN FETCH p.cliente ORDER BY p.fecha DESC")
    List<Pedido> findRecientes(Pageable pageable);

    /**
     * Pedidos a partir de una fecha, para la gráfica de ingresos.
     * La agregación por día se hace en Java: evita depender de funciones de
     * fecha específicas del motor y mantiene la consulta portable.
     */
    List<Pedido> findByFechaGreaterThanEqualOrderByFechaAsc(java.time.LocalDateTime desde);

    /** Pedidos vivos del tablero kanban, sin arrastrar el histórico completo. */
    @Query("SELECT p FROM Pedido p WHERE p.estado <> com.adanharem.restaurante.model.EstadoPedido.ENTREGADO AND p.estado <> com.adanharem.restaurante.model.EstadoPedido.CANCELADO ORDER BY p.fecha ASC")
    List<Pedido> findActivos();
}
