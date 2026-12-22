package com.adanharem.restaurante.dto;

import com.adanharem.restaurante.model.Usuario;

/**
 * Proyección segura del perfil para /api/perfil.
 *
 * <p>El endpoint devolvía la entidad Usuario completa, incluido el hash BCrypt
 * de la contraseña. Un DTO explícito garantiza que sólo salga lo necesario
 * para autocompletar el formulario de compra.
 */
public record PerfilDTO(
    String username,
    String nombre,
    String correo,
    String telefono,
    String direccion
) {
    public static PerfilDTO de(Usuario usuario) {
        return new PerfilDTO(
            usuario.getUsername(),
            usuario.getNombre(),
            usuario.getCorreo(),
            usuario.getTelefono(),
            usuario.getDireccion()
        );
    }
}
