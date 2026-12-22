package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.dto.RegistroForm;
import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.model.Usuario;
import com.adanharem.restaurante.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/dashboard/empleados")
@PreAuthorize("hasRole('" + Rol.ADMIN + "')")
public class EmpleadoController {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public EmpleadoController(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Recorta usuario y rol, nunca la contraseña (ver AuthController). */
    @InitBinder("empleado")
    public void configurarBinder(org.springframework.web.bind.WebDataBinder binder) {
        var recorte = new org.springframework.beans.propertyeditors.StringTrimmerEditor(true);
        binder.registerCustomEditor(String.class, "username", recorte);
        binder.registerCustomEditor(String.class, "role", recorte);
    }

    @ModelAttribute("rolesDisponibles")
    public java.util.Set<String> rolesDisponibles() {
        return Rol.asignables();
    }

    @GetMapping("/nuevo")
    public String mostrarRegistroEmpleado(Model model) {
        if (!model.containsAttribute("empleado")) {
            model.addAttribute("empleado", new EmpleadoForm());
        }
        return "registro-empleado";
    }

    @PostMapping("/nuevo")
    public String registrarEmpleado(@Valid @ModelAttribute("empleado") EmpleadoForm empleado,
                                    BindingResult resultado,
                                    RedirectAttributes flash) {

        if (empleado.getUsername() != null
                && usuarioRepository.existsByUsernameIgnoreCase(empleado.getUsername().trim())) {
            resultado.rejectValue("username", "username.duplicado",
                "Ese nombre de usuario ya está ocupado.");
        }

        if (!empleado.contrasenasCoinciden()) {
            resultado.rejectValue("confirmarPassword", "password.noCoincide",
                "Las contraseñas no coinciden.");
        }

        // El rol llegaba tal cual desde el formulario: un POST manipulado podía
        // inventar un rol arbitrario y guardarlo en la base.
        if (!Rol.esAsignable(empleado.getRole())) {
            resultado.rejectValue("role", "role.invalido", "Selecciona un rol válido.");
        }

        if (resultado.hasErrors()) {
            return "registro-empleado";
        }

        Usuario usuario = new Usuario();
        usuario.setUsername(empleado.getUsername().trim());
        usuario.setPassword(passwordEncoder.encode(empleado.getPassword()));
        usuario.setRole(empleado.getRole());

        try {
            usuarioRepository.save(usuario);
        } catch (DataIntegrityViolationException e) {
            resultado.rejectValue("username", "username.duplicado",
                "Ese nombre de usuario ya está ocupado.");
            return "registro-empleado";
        }

        flash.addFlashAttribute("exito",
            "Empleado \"" + usuario.getUsername() + "\" registrado con el rol " + usuario.getRole() + ".");
        return "redirect:/dashboard/empleados/nuevo";
    }

    /** Formulario de alta: añade el rol al formulario de registro estándar. */
    @lombok.Data
    @lombok.EqualsAndHashCode(callSuper = true)
    public static class EmpleadoForm extends RegistroForm {
        @jakarta.validation.constraints.NotBlank(message = "El rol es obligatorio")
        private String role = Rol.MESERO;
    }
}
