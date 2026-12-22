package com.adanharem.restaurante.repository;

import com.adanharem.restaurante.model.Mesa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MesaRepository extends JpaRepository<Mesa, Long> {

    /** Permite que la siembra inicial sea idempotente. */
    boolean existsByNumero(int numero);
}
