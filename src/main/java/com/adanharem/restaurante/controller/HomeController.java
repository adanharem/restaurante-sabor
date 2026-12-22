package com.adanharem.restaurante.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/reservas")
    public String reservas() {
        return "clientes";
    }

    @GetMapping("/menu")
    public String menu() {
        return "productos";
    }

    @GetMapping("/contacto")
    public String contacto() {
        return "contacto";
    }

    /**
     * Destino de las denegaciones de @PreAuthorize y de las reglas por rol.
     *
     * <p>Acepta cualquier método a propósito: Spring Security llega aquí
     * mediante un reenvío que conserva el método original, de modo que un POST
     * rechazado devolvía 405 si sólo se admitía GET.
     */
    @RequestMapping("/acceso-denegado")
    public String accesoDenegado() {
        return "acceso-denegado";
    }
}
