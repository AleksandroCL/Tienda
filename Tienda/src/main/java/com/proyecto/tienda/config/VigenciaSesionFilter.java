package com.proyecto.tienda.config;

import com.proyecto.tienda.repository.UsuarioRepository;
import com.proyecto.tienda.service.CustomUserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

final class VigenciaSesionFilter extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;
    private final SecurityContextLogoutHandler cierreSesion = new SecurityContextLogoutHandler();
    private final HttpSessionSecurityContextRepository sesiones = new HttpSessionSecurityContextRepository();

    VigenciaSesionFilter(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = SecurityConfig.ruta(request);
        return ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/") || ruta.startsWith("/vendor/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var context = SecurityContextHolder.getContext();
        var authentication = context.getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails principal) {
            var usuario = usuarios.findById(principal.getId()).orElse(null);
            if (usuario == null || usuario.getVersionSesion() != principal.getVersionSesion()
                    || !principal.getAuthorities().iterator().next().getAuthority().equals("ROLE_" + usuario.getRol().getNombre())) {
                cierreSesion.logout(request, response, authentication);
            } else if (!usuario.getEmail().equals(principal.getUsername()) || !usuario.getNombre().equals(principal.getNombre())) {
                var nuevo = new CustomUserDetails(usuario, "");
                var token = UsernamePasswordAuthenticationToken.authenticated(nuevo, null, nuevo.getAuthorities());
                token.setDetails(authentication.getDetails());
                var actualizado = SecurityContextHolder.createEmptyContext();
                actualizado.setAuthentication(token);
                SecurityContextHolder.setContext(actualizado);
                sesiones.saveContext(actualizado, request, response);
            }
        }
        chain.doFilter(request, response);
    }
}
