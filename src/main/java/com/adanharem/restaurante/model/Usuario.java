package com.adanharem.restaurante.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El nombre de usuario es obligatorio")
    @Size(min = 3, max = 30, message = "El usuario debe tener entre 3 y 30 caracteres")
    @Pattern(
        regexp = "^[a-zA-Z0-9._-]+$",
        message = "El usuario sólo admite letras, números, punto, guion y guion bajo"
    )
    @Column(unique = true, nullable = false)
    private String username;

    /**
     * Hash BCrypt. Excluido de toString y de la serialización JSON: el endpoint
     * /api/perfil llegó a devolver este hash al navegador.
     */
    @ToString.Exclude
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String role;

    // ---------- Datos de perfil ----------

    @Size(max = 80, message = "El nombre no puede exceder 80 caracteres")
    private String nombre;

    @Email(message = "El correo debe tener un formato válido")
    @Size(max = 120, message = "El correo no puede exceder 120 caracteres")
    private String correo;

    @Size(max = 200, message = "La dirección no puede exceder 200 caracteres")
    private String direccion;

    @Pattern(
        regexp = "^$|^[0-9+()\\s-]{7,20}$",
        message = "El teléfono debe tener entre 7 y 20 dígitos"
    )
    private String telefono;
}
