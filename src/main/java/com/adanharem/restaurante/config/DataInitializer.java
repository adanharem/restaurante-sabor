package com.adanharem.restaurante.config;

import com.adanharem.restaurante.model.*;
import com.adanharem.restaurante.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Siembra inicial de la base de datos.
 *
 * <p>Antes había dos CommandLineRunner distintos (uno aquí y otro dentro de la
 * clase principal) poblando tablas por separado; se unifican para que el orden
 * de carga sea determinista y quede un único punto de verdad.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final int MESAS_INICIALES = 8;

    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final MesaRepository mesaRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UsuarioRepository usuarioRepository,
                           ProductoRepository productoRepository,
                           MesaRepository mesaRepository,
                           PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.productoRepository = productoRepository;
        this.mesaRepository = mesaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        crearAdministrador();
        crearMesas();
        crearMenu();
    }

    private void crearAdministrador() {
        if (usuarioRepository.findByUsername("admin").isEmpty()) {
            Usuario admin = new Usuario();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin"));
            admin.setRole(Rol.ADMIN);
            usuarioRepository.save(admin);
            System.out.println("Usuario administrador creado (admin / admin).");
        }
    }

    /** Completa el salón hasta MESAS_INICIALES sin tocar las mesas ya existentes. */
    private void crearMesas() {
        int[] capacidades = { 2, 2, 4, 4, 4, 6, 6, 8 };
        int creadas = 0;
        for (int i = 1; i <= MESAS_INICIALES; i++) {
            if (mesaRepository.existsByNumero(i)) {
                continue;
            }
            Mesa mesa = new Mesa();
            mesa.setNumero(i);
            mesa.setCapacidad(capacidades[i - 1]);
            mesa.setEstado(EstadoMesa.DISPONIBLE);
            mesaRepository.save(mesa);
            creadas++;
        }
        if (creadas > 0) {
            System.out.println(creadas + " mesas añadidas al salón.");
        }
    }

    /**
     * Alta idempotente del menú: sólo inserta los platillos que falten, de modo
     * que no se duplican al reiniciar ni se pierden los que haya creado el
     * administrador desde el panel.
     */
    private void crearMenu() {
        List<Producto> menu = List.of(
            producto("Hamburguesa Clásica con Papas", "Comida Rápida", 150.00, "assets/hamburguesa.png", "orden"),
            producto("Pizza Margarita Artesanal", "Pizzas", 220.00, "assets/pizza.png", "pza"),
            producto("Ensalada César con Pollo", "Ensaladas", 135.00, "assets/ensalada.png", "orden"),
            producto("Pasta Carbonara Tradicional", "Pastas", 180.00, "assets/pasta.png", "plato"),
            producto("Tabla de Quesos Selectos", "Entradas", 195.00, "assets/block_of_cheese_1781825259840.png", "tabla"),
            producto("Café de Olla Artesanal", "Bebidas", 45.00, "assets/bag_of_coffee_1781825267516.png", "taza"),
            producto("Pan Artesanal de la Casa", "Panadería", 38.00, "assets/loaf_of_bread_1781825244235.png", "pza"),
            producto("Huevos al Gusto con Guarnición", "Desayunos", 95.00, "assets/carton_of_eggs_1781825253685.png", "orden")
        );

        List<Producto> faltantes = menu.stream()
            .filter(p -> !productoRepository.existsByNameIgnoreCase(p.getName()))
            .toList();

        if (!faltantes.isEmpty()) {
            productoRepository.saveAll(faltantes);
            System.out.println(faltantes.size() + " platillos añadidos al menú.");
        }
    }

    private Producto producto(String nombre, String categoria, double precio, String imagen, String unidad) {
        Producto p = new Producto();
        p.setName(nombre);
        p.setCategory(categoria);
        p.setPrice(precio);
        p.setImage(imagen);
        p.setUnit(unidad);
        return p;
    }
}
