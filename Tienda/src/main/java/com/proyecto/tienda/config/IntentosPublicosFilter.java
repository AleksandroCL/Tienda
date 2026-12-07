package com.proyecto.tienda.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.web.filter.OncePerRequestFilter;

final class IntentosPublicosFilter extends OncePerRequestFilter {
    private static final long VENTANA_MS = Duration.ofMinutes(10).toMillis();
    private static final Map<String, Integer> LIMITES = Map.of(
            "/login", 15, "/auth/registro", 8, "/soporte/consulta", 10, "/auth/recuperar", 5, "/auth/restablecer", 10);

    private final Map<Origen, Ventana> intentos = new HashMap<>();
    private long siguienteLimpieza;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ruta = SecurityConfig.ruta(request);
        Integer limite = LIMITES.get(ruta);
        if ("POST".equals(request.getMethod()) && limite != null
                && !permitir(new Origen(request.getRemoteAddr(), ruta), limite)) {
            response.setHeader("Retry-After", String.valueOf(VENTANA_MS / 1000));
            response.sendError(429);
            return;
        }
        chain.doFilter(request, response);
    }

    private synchronized boolean permitir(Origen origen, int limite) {
        long ahora = System.currentTimeMillis();
        if (ahora >= siguienteLimpieza) {
            intentos.values().removeIf(ventana -> ventana.vence <= ahora);
            siguienteLimpieza = ahora + Duration.ofMinutes(1).toMillis();
        }

        var ventana = intentos.get(origen);
        if (ventana == null || ventana.vence <= ahora) {
            if (ventana == null && intentos.size() >= 10_000) return false;
            ventana = new Ventana(ahora + VENTANA_MS);
            intentos.put(origen, ventana);
        }
        if (ventana.cantidad >= limite) return false;
        ventana.cantidad++;
        return true;
    }

    private record Origen(String direccion, String ruta) { }

    private static final class Ventana {
        private final long vence;
        private int cantidad;

        private Ventana(long vence) { this.vence = vence; }
    }
}
