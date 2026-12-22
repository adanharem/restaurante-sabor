package com.adanharem.restaurante;

import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.model.Usuario;
import com.adanharem.restaurante.repository.ClienteRepository;
import com.adanharem.restaurante.repository.MesaRepository;
import com.adanharem.restaurante.repository.ProductoRepository;
import com.adanharem.restaurante.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica que la conexión con el cluster de CockroachDB funciona y que el
 * esquema quedó bien mapeado por Hibernate.
 */
@SpringBootTest
class DatabaseConnectionTest {

    @Autowired private DataSource dataSource;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private MesaRepository mesaRepository;
    @Autowired private ClienteRepository clienteRepository;

    @Test
    @DisplayName("La conexión JDBC apunta a CockroachDB y responde")
    void conexionActiva() throws Exception {
        try (Connection conexion = dataSource.getConnection()) {
            assertTrue(conexion.isValid(5), "La conexión con la base de datos debería estar viva.");

            DatabaseMetaData meta = conexion.getMetaData();
            System.out.println("Base de datos : " + meta.getDatabaseProductName()
                + " " + meta.getDatabaseProductVersion());
            System.out.println("URL JDBC      : " + meta.getURL());

            // CockroachDB habla el protocolo de PostgreSQL, por eso el driver
            // se identifica como PostgreSQL y la versión menciona CockroachDB.
            assertTrue(meta.getURL().contains("postgresql"),
                "Se esperaba una URL JDBC de PostgreSQL/CockroachDB.");
        }
    }

    @Test
    @DisplayName("El administrador se crea automáticamente al arrancar")
    void existeAdministrador() {
        Optional<Usuario> adminOpt = usuarioRepository.findByUsername("admin");

        assertTrue(adminOpt.isPresent(), "El usuario admin debería existir en la base de datos.");
        Usuario admin = adminOpt.get();
        assertNotNull(admin.getId(), "El ID del administrador no debería ser nulo.");
        assertEquals(Rol.ADMIN, admin.getRole(), "El rol debería ser ADMIN.");
        assertTrue(admin.getPassword().startsWith("$2"),
            "La contraseña debe estar cifrada con BCrypt, nunca en texto plano.");
    }

    @Test
    @DisplayName("Las cinco tablas del dominio son accesibles")
    void tablasAccesibles() {
        assertDoesNotThrow(() -> {
            usuarioRepository.count();
            productoRepository.count();
            mesaRepository.count();
            clienteRepository.count();
        }, "Todas las tablas del dominio deberían poder consultarse.");

        assertTrue(productoRepository.count() > 0, "La siembra debería dejar platillos en el menú.");
        assertTrue(mesaRepository.count() > 0, "La siembra debería dejar mesas en el salón.");
    }
}
