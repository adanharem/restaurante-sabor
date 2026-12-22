package com.adanharem.restaurante.service;

import com.adanharem.restaurante.model.Cliente;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.repository.PedidoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Lógica de negocio del directorio de clientes: búsqueda, paginación,
 * normalización de datos y control de correos duplicados.
 */
@Service
public class ClienteService {

    private final ClienteRepository repository;
    private final PedidoRepository pedidoRepository;

    public ClienteService(ClienteRepository repository, PedidoRepository pedidoRepository) {
        this.repository = repository;
        this.pedidoRepository = pedidoRepository;
    }

    /** Listado completo, del más reciente al más antiguo. */
    @Transactional(readOnly = true)
    public List<Cliente> listar() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    /** Listado paginado y filtrado que consume la vista de administración. */
    @Transactional(readOnly = true)
    public Page<Cliente> listar(String busqueda, int pagina, int tamano) {
        Pageable pageable = PageRequest.of(
            Math.max(pagina, 0),
            tamano,
            Sort.by(Sort.Direction.DESC, "id")
        );

        if (busqueda == null || busqueda.isBlank()) {
            return repository.findAll(pageable);
        }
        return repository.buscar(busqueda.trim(), pageable);
    }

    @Transactional(readOnly = true)
    public Optional<Cliente> buscarPorId(Long id) {
        return repository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Cliente> buscarPorCorreo(String correo) {
        return correo == null ? Optional.empty() : repository.findByCorreoIgnoreCase(correo.trim());
    }

    /** Normaliza los datos del cliente y lo guarda. */
    @Transactional
    public Cliente guardar(Cliente cliente) {
        normalizar(cliente);
        return repository.save(cliente);
    }

    /**
     * Indica si el correo ya pertenece a otro cliente distinto del que se edita.
     * Se comprueba en el servicio para poder mostrar un mensaje claro en vez de
     * dejar que reviente la restricción de unicidad.
     */
    @Transactional(readOnly = true)
    public boolean correoDuplicado(String correo, Long idActual) {
        if (correo == null || correo.isBlank()) {
            return false;
        }
        return repository.findByCorreoIgnoreCase(correo.trim())
            .filter(existente -> !existente.getId().equals(idActual))
            .isPresent();
    }

    /**
     * Elimina un cliente. Devuelve false si tiene pedidos asociados, en cuyo
     * caso borrar dejaría huérfano el historial de ventas.
     */
    @Transactional
    public boolean eliminar(Long id) {
        Optional<Cliente> cliente = repository.findById(id);
        if (cliente.isEmpty()) {
            return false;
        }
        if (tienePedidos(id)) {
            return false;
        }
        repository.deleteById(id);
        return true;
    }

    @Transactional(readOnly = true)
    public boolean tienePedidos(Long clienteId) {
        return pedidoRepository.existsByClienteId(clienteId);
    }

    @Transactional(readOnly = true)
    public long total() {
        return repository.count();
    }

    /** Limpia espacios sobrantes y unifica el correo en minúsculas. */
    private void normalizar(Cliente cliente) {
        if (cliente.getNombre() != null) {
            cliente.setNombre(cliente.getNombre().trim());
        }
        if (cliente.getApellido() != null) {
            cliente.setApellido(cliente.getApellido().trim());
        }
        if (cliente.getCorreo() != null) {
            cliente.setCorreo(cliente.getCorreo().trim().toLowerCase());
        }
        if (cliente.getTelefono() != null) {
            cliente.setTelefono(cliente.getTelefono().trim());
        }
        if (cliente.getDireccion() != null) {
            cliente.setDireccion(cliente.getDireccion().trim());
        }
    }
}
