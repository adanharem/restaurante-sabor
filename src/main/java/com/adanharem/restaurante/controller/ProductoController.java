package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.model.Producto;
import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.repository.ProductoRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    /** Cota superior de página: evita que ?size=100000 tumbe el servidor. */
    private static final int TAMANO_MAXIMO = 50;

    private final ProductoRepository productoRepository;

    public ProductoController(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "") String search) {

        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            Math.clamp(size, 1, TAMANO_MAXIMO),
            Sort.by(Sort.Direction.ASC, "id")
        );

        Page<Producto> productos = (search == null || search.isBlank())
            ? productoRepository.findAll(pageable)
            : productoRepository.buscar(search.trim(), pageable);

        Map<String, Object> response = new HashMap<>();
        response.put("content", productos.getContent());
        response.put("totalPages", productos.getTotalPages());
        response.put("totalElements", productos.getTotalElements());
        response.put("page", productos.getNumber());
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @PreAuthorize("hasRole('" + Rol.ADMIN + "')")
    public ResponseEntity<Producto> crearProducto(@Valid @RequestBody Producto producto) {
        producto.setId(null);
        return ResponseEntity.ok(productoRepository.save(producto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('" + Rol.ADMIN + "')")
    public ResponseEntity<Producto> actualizarProducto(@PathVariable Long id,
                                                       @Valid @RequestBody Producto detalles) {
        return productoRepository.findById(id).map(producto -> {
            producto.setName(detalles.getName());
            producto.setCategory(detalles.getCategory());
            producto.setPrice(detalles.getPrice());
            producto.setImage(detalles.getImage());
            producto.setUnit(detalles.getUnit());
            return ResponseEntity.ok(productoRepository.save(producto));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('" + Rol.ADMIN + "')")
    public ResponseEntity<Void> eliminarProducto(@PathVariable Long id) {
        if (productoRepository.existsById(id)) {
            productoRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
            errors.put(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.badRequest().body(errors);
    }
}
