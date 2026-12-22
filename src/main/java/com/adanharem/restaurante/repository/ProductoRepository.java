package com.adanharem.restaurante.repository;

import com.adanharem.restaurante.model.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /**
     * El buscador del menú anuncia "platillo o categoría", pero sólo filtraba
     * por nombre. Ahora cubre ambos campos.
     */
    @Query("""
        SELECT p FROM Producto p
        WHERE LOWER(p.name)     LIKE LOWER(CONCAT('%', :termino, '%'))
           OR LOWER(p.category) LIKE LOWER(CONCAT('%', :termino, '%'))
        """)
    Page<Producto> buscar(@Param("termino") String termino, Pageable pageable);

    /** Permite que la siembra inicial sea idempotente. */
    boolean existsByNameIgnoreCase(String name);
}
