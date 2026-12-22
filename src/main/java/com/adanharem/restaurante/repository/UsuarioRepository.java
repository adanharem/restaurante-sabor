package com.adanharem.restaurante.repository;

import com.adanharem.restaurante.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    /**
     * Permite avisar "ese usuario ya existe" antes de intentar el INSERT.
     * Sin esta comprobación el registro terminaba en un error 500.
     */
    boolean existsByUsernameIgnoreCase(String username);
}
