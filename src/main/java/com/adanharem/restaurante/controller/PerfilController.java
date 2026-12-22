package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.dto.PerfilDTO;
import com.adanharem.restaurante.model.Usuario;
import com.adanharem.restaurante.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
public class PerfilController {

    private final UsuarioRepository usuarioRepository;

    public PerfilController(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Recorta los espacios de todos los campos antes de validar.
     *
     * <p>Un correo copiado y pegado suele arrastrar un espacio final; sin este
     * recorte @Email lo rechaza y el usuario no entiende el motivo, porque el
     * campo se ve correcto en pantalla.
     */
    @InitBinder
    public void configurarBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping("/perfil")
    public String verPerfil(Authentication auth, Model model) {
        Optional<Usuario> usuarioOpt = usuarioActual(auth);
        if (usuarioOpt.isEmpty()) {
            return "redirect:/login";
        }
        if (!model.containsAttribute("usuario")) {
            model.addAttribute("usuario", usuarioOpt.get());
        }
        return "perfil";
    }

    @PostMapping("/perfil")
    public String actualizarPerfil(@Valid @ModelAttribute("usuario") Usuario usuarioActualizado,
                                   BindingResult resultado,
                                   Authentication auth,
                                   RedirectAttributes flash) {

        Optional<Usuario> usuarioOpt = usuarioActual(auth);
        if (usuarioOpt.isEmpty()) {
            return "redirect:/login";
        }

        Usuario usuario = usuarioOpt.get();

        // Sólo interesan los errores de los campos editables; username, password
        // y role no viajan en este formulario y no deben bloquear el guardado.
        boolean hayErrores = resultado.hasFieldErrors("correo")
            || resultado.hasFieldErrors("telefono")
            || resultado.hasFieldErrors("nombre")
            || resultado.hasFieldErrors("direccion");

        if (hayErrores) {
            // Se devuelve la entidad real con los valores tecleados, para que la
            // vista conserve username y rol al repintar el formulario.
            usuario.setNombre(usuarioActualizado.getNombre());
            usuario.setCorreo(usuarioActualizado.getCorreo());
            usuario.setDireccion(usuarioActualizado.getDireccion());
            usuario.setTelefono(usuarioActualizado.getTelefono());
            flash.addFlashAttribute("usuario", usuario);
            flash.addFlashAttribute("org.springframework.validation.BindingResult.usuario", resultado);
            return "redirect:/perfil?error";
        }

        usuario.setNombre(usuarioActualizado.getNombre());
        usuario.setCorreo(usuarioActualizado.getCorreo());
        usuario.setDireccion(usuarioActualizado.getDireccion());
        usuario.setTelefono(usuarioActualizado.getTelefono());
        usuarioRepository.save(usuario);

        return "redirect:/perfil?exito";
    }

    /** Autocompletado del formulario de compra. Devuelve un DTO, nunca la entidad. */
    @ResponseBody
    @GetMapping("/api/perfil")
    public ResponseEntity<PerfilDTO> obtenerDatosPerfil(Authentication auth) {
        return usuarioActual(auth)
            .map(usuario -> ResponseEntity.ok(PerfilDTO.de(usuario)))
            .orElseGet(() -> ResponseEntity.status(401).build());
    }

    private Optional<Usuario> usuarioActual(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return Optional.empty();
        }
        return usuarioRepository.findByUsername(auth.getName());
    }
}
