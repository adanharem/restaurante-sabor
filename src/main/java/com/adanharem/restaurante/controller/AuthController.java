package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.dto.RegistroForm;
import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.model.Usuario;
import com.adanharem.restaurante.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class AuthController {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Recorta el nombre de usuario antes de validarlo.
     *
     * <p>Se limita a ese campo a propósito: recortar la contraseña la guardaría
     * distinta de lo que el usuario tecleó y el inicio de sesión, que no aplica
     * ningún recorte, dejaría de funcionar para esa cuenta.
     */
    @InitBinder("registro")
    public void configurarBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, "username", new StringTrimmerEditor(true));
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/registro")
    public String mostrarRegistro(Model model) {
        model.addAttribute("registro", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrarUsuario(@Valid @ModelAttribute("registro") RegistroForm registro,
                                   BindingResult resultado) {

        // Antes no se comprobaba nada: un usuario repetido reventaba con un
        // error 500 en lugar de mostrar un aviso comprensible.
        if (registro.getUsername() != null
                && usuarioRepository.existsByUsernameIgnoreCase(registro.getUsername().trim())) {
            resultado.rejectValue("username", "username.duplicado",
                "Ese nombre de usuario ya está ocupado. Elige otro.");
        }

        if (!registro.contrasenasCoinciden()) {
            resultado.rejectValue("confirmarPassword", "password.noCoincide",
                "Las contraseñas no coinciden.");
        }

        if (resultado.hasErrors()) {
            return "registro";
        }

        Usuario usuario = new Usuario();
        usuario.setUsername(registro.getUsername().trim());
        usuario.setPassword(passwordEncoder.encode(registro.getPassword()));
        usuario.setRole(Rol.USER);

        try {
            usuarioRepository.save(usuario);
        } catch (DataIntegrityViolationException e) {
            // Carrera entre dos altas simultáneas con el mismo usuario.
            resultado.rejectValue("username", "username.duplicado",
                "Ese nombre de usuario ya está ocupado. Elige otro.");
            return "registro";
        }

        return "redirect:/login?registrado";
    }
}
