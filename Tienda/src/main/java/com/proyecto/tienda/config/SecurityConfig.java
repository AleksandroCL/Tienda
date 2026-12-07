package com.proyecto.tienda.config;

import com.proyecto.tienda.repository.UsuarioRepository;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.ServletException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.savedrequest.DefaultSavedRequest;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.web.util.HttpSessionMutexListener;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UsuarioRepository usuarios) throws Exception {
        String[] lecturaApi = {"/api/juegos", "/api/juegos/{id}", "/api/categorias", "/api/categorias/{id}",
                "/api/plataformas", "/api/plataformas/{id}"};
        var cache = new HttpSessionRequestCache();
        cache.setRequestMatcher(request -> "GET".equals(request.getMethod()) && puedeContinuar(ruta(request)));
        var entradaWeb = new LoginUrlAuthenticationEntryPoint("/auth/login");

        var destinoLogin = new SimpleUrlAuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                    Authentication authentication) throws ServletException, IOException {
                String destino = request.getContextPath() + "/juegos";
                String volver = request.getParameter("volver");
                var guardado = cache.getRequest(request, response);
                if (volver != null && volver.matches("/juegos(?:/[1-9][0-9]{0,18})?")) {
                    destino = request.getContextPath() + volver;
                } else if (guardado instanceof DefaultSavedRequest anterior
                        && anterior.getRequestURI().startsWith(request.getContextPath() + "/")
                        && puedeContinuar(anterior.getRequestURI().substring(request.getContextPath().length()))) {
                    destino = anterior.getRequestURI();
                    if (anterior.getQueryString() != null) destino += "?" + anterior.getQueryString();
                }
                cache.removeRequest(request, response);
                clearAuthenticationAttributes(request);
                getRedirectStrategy().sendRedirect(request, response, destino);
            }
        };

        http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error", "/salud", "/favicon.ico", "/css/**", "/js/**", "/img/**", "/vendor/**").permitAll()
                        .requestMatchers("/juegos/nuevo", "/juegos/editar/**", "/juegos/eliminar/**", "/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, lecturaApi).permitAll()
                        .requestMatchers(HttpMethod.HEAD, lecturaApi).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/csrf").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .requestMatchers("/", "/juegos", "/juegos/{id}", "/auth/login", "/auth/registro", "/auth/recuperar", "/auth/restablecer",
                                "/soporte/terminos", "/soporte/privacidad", "/soporte/ayuda", "/soporte/consulta").permitAll()
                        .anyRequest().authenticated())
                .requestCache(config -> config.requestCache(cache))
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, e) -> {
                            if (ruta(request).startsWith("/api/")) {
                                errorApi(response, 401, "Inicia sesión para continuar.");
                            } else {
                                entradaWeb.commence(request, response, e);
                            }
                        })
                        .accessDeniedHandler((request, response, e) -> {
                            if (ruta(request).startsWith("/api/")) {
                                errorApi(response, 403, "No tienes permiso o la solicitud carece de un token CSRF válido.");
                            } else {
                                response.sendError(403);
                            }
                        }))
                .formLogin(form -> form.loginPage("/auth/login").loginProcessingUrl("/login")
                        .usernameParameter("email").successHandler(destinoLogin).permitAll())
                .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/auth/login?logout").permitAll())
                .addFilterBefore(new IntentosPublicosFilter(), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new VigenciaSesionFilter(usuarios), AnonymousAuthenticationFilter.class);
        return http.build();
    }

    static String ruta(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    private static boolean puedeContinuar(String ruta) {
        return ruta.equals("/carrito") || ruta.equals("/pedidos") || ruta.equals("/biblioteca")
                || ruta.matches("/pedidos/[1-9][0-9]{0,18}(/(?:pago|confirmacion))?") || ruta.startsWith("/admin/") || ruta.equals("/juegos/nuevo")
                || ruta.matches("/juegos/editar/[1-9][0-9]{0,18}");
    }

    private static void errorApi(HttpServletResponse response, int status, String detalle) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + detalle + "\"}");
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    HttpSessionMutexListener sessionMutexListener() {
        return new HttpSessionMutexListener();
    }
}
