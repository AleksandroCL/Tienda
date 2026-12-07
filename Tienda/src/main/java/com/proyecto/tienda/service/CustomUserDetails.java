package com.proyecto.tienda.service;

import com.proyecto.tienda.model.Usuario;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class CustomUserDetails extends User {
    private final Long id;
    private final String nombre;
    private final long versionSesion;

    public CustomUserDetails(Usuario usuario, String password) {
        super(usuario.getEmail(), password,
                List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().getNombre())));
        this.id = usuario.getId();
        this.nombre = usuario.getNombre();
        this.versionSesion = usuario.getVersionSesion();
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public long getVersionSesion() { return versionSesion; }
}
