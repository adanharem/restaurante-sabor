package com.adanharem.restaurante.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Formulario de alta de cuenta.
 *
 * <p>Se separa de la entidad Usuario porque la contraseña se valida en claro
 * aquí (longitud mínima, confirmación) mientras que en la entidad el campo ya
 * contiene el hash BCrypt, sobre el que esas reglas no tendrían sentido.
 */
@Data
public class RegistroForm {

    @NotBlank(message = "El nombre de usuario es obligatorio")
    @Size(min = 3, max = 30, message = "El usuario debe tener entre 3 y 30 caracteres")
    @Pattern(
        regexp = "^[a-zA-Z0-9._-]+$",
        message = "El usuario sólo admite letras, números, punto, guion y guion bajo"
    )
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, max = 72, message = "La contraseña debe tener al menos 6 caracteres")
    private String password;

    @NotBlank(message = "Confirma tu contraseña")
    private String confirmarPassword;

    public boolean contrasenasCoinciden() {
        return password != null && password.equals(confirmarPassword);
    }
}
