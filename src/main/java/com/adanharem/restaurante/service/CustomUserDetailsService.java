package com.adanharem.restaurante.service;

import com.adanharem.restaurante.model.Rol;
import com.adanharem.restaurante.model.Usuario;
import com.adanharem.restaurante.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public CustomUserDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        // Un rol nulo o vacío hacía estallar roles(...) con NullPointerException
        // y devolvía un 500 en el login en lugar de un fallo controlado.
        String rol = (usuario.getRole() == null || usuario.getRole().isBlank())
            ? Rol.USER
            : usuario.getRole().trim().toUpperCase();

        return User.withUsername(usuario.getUsername())
                .password(usuario.getPassword())
                .roles(rol)
                .build();
    }
}
