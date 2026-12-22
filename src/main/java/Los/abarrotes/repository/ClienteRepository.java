package Los.abarrotes.repository;

import Los.abarrotes.model.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    /**
     * Búsqueda por nombre, apellido o correo (Paso 19 y "Proyecto sugerido"
     * de la actividad). Insensible a mayúsculas y a acentos no normalizados.
     */
    @Query("""
        SELECT c FROM Cliente c
        WHERE LOWER(c.nombre)   LIKE LOWER(CONCAT('%', :termino, '%'))
           OR LOWER(c.apellido) LIKE LOWER(CONCAT('%', :termino, '%'))
           OR LOWER(c.correo)   LIKE LOWER(CONCAT('%', :termino, '%'))
        """)
    Page<Cliente> buscar(@Param("termino") String termino, Pageable pageable);

    Optional<Cliente> findByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCase(String correo);
}
