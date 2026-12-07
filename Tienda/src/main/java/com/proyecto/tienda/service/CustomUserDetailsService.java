package com.proyecto.tienda.service;

import com.proyecto.tienda.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UsuarioRepository usuarios;

    public CustomUserDetailsService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        var usuario = usuarios.findByEmail(email.strip())
                .orElseThrow(() -> new UsernameNotFoundException("La cuenta no existe."));
        return new CustomUserDetails(usuario, usuario.getPassword());
    }
}
