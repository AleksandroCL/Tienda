package com.proyecto.tienda.config;

import com.proyecto.tienda.model.Categoria;
import com.proyecto.tienda.model.Plataforma;
import com.proyecto.tienda.model.Rol;
import com.proyecto.tienda.model.Usuario;
import com.proyecto.tienda.repository.CategoriaRepository;
import com.proyecto.tienda.repository.PlataformaRepository;
import com.proyecto.tienda.repository.RolRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import com.proyecto.tienda.validation.PasswordPolicy;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Locale;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initData(UsuarioRepository usuarioRepository,
            RolRepository rolRepository,
            PasswordEncoder passwordEncoder,
            CategoriaRepository categoriaRepository,
            PlataformaRepository plataformaRepository, CatalogoDemo catalogoDemo,
            @Value("${app.bootstrap.admin.email:}") String adminEmail,
            @Value("${app.bootstrap.admin.password:}") String adminPassword,
            @Value("${app.bootstrap.admin.name:Administrador}") String adminName,
            @Value("${app.bootstrap.demo.enabled:false}") boolean demo,
            @Value("${app.bootstrap.demo.email:}") String demoEmail,
            @Value("${app.bootstrap.demo.password:}") String demoPassword) {
        return args -> {

            boolean evaluacionNueva = demo && usuarioRepository.count() == 0;

            // Crear los roles antes del administrador para permitir una BD vacía.
            Rol rolAdmin = obtenerOCrearRol(rolRepository, "ADMIN");
            Rol rolUser = obtenerOCrearRol(rolRepository, "USER");

            // El arranque nunca modifica una cuenta existente.
            if (evaluacionNueva && adminEmail.isBlank() && adminPassword.isBlank()) {
                crearCuentaSiCorresponde(usuarioRepository, passwordEncoder,
                        rolAdmin, "admin@gamehub.example", "DemoAdmin!2026", adminName, "ADMIN");
            } else {
                crearCuentaSiCorresponde(usuarioRepository, passwordEncoder,
                        rolAdmin, adminEmail, adminPassword, adminName, "ADMIN");
            }

            // 2. INICIALIZAR CATEGORÍAS (Si la tabla está vacía)
            if (categoriaRepository.count() == 0) {
                List<String> nombresCategorias = List.of(
                        "Acción", "Aventura", "RPG", "Shooter", "Deportes", "Estrategia", "Terror");

                for (String nombre : nombresCategorias) {
                    Categoria categoria = new Categoria();
                    categoria.setNombre(nombre);
                    categoriaRepository.save(categoria);
                }
                System.out.println("✅ Categorías iniciales creadas en la base de datos.");
            }

            // 3. INICIALIZAR PLATAFORMAS (Si la tabla está vacía)
            if (plataformaRepository.count() == 0) {
                List<String> nombresPlataformas = List.of(
                        "PC", "PlayStation 5", "PlayStation 4", "Xbox Series X/S", "Xbox One", "Nintendo Switch");

                for (String nombre : nombresPlataformas) {
                    Plataforma plataforma = new Plataforma();
                    plataforma.setNombre(nombre);
                    plataformaRepository.save(plataforma);
                }
                System.out.println("✅ Plataformas iniciales creadas en la base de datos.");
            }
            if (demo) {
                if (evaluacionNueva && demoEmail.isBlank() && demoPassword.isBlank()) {
                    crearCuentaSiCorresponde(usuarioRepository, passwordEncoder, rolUser,
                            "jugador@gamehub.example", "DemoJugador!2026", "Jugador", "DEMO_USER");
                } else {
                    crearCuentaSiCorresponde(usuarioRepository, passwordEncoder, rolUser,
                            demoEmail, demoPassword, "Jugador", "DEMO_USER");
                }
                catalogoDemo.cargar();
            }
        };
    }

    private Rol obtenerOCrearRol(RolRepository repository, String nombre) {
        return repository.findByNombre(nombre)
                .orElseGet(() -> repository.save(Rol.builder().nombre(nombre).build()));
    }

    private void crearCuentaSiCorresponde(UsuarioRepository repository,
            PasswordEncoder passwordEncoder, Rol rol,
            String email, String password, String nombre, String variable) {
        if (email.isBlank()) {
            if (!password.isEmpty()) {
                throw new IllegalStateException("Configura " + variable + "_EMAIL junto con " + variable + "_PASSWORD.");
            }
            return;
        }

        String correo = email.strip().toLowerCase(Locale.ROOT);
        if (repository.findByEmail(correo).isPresent()) {
            return;
        }

        if (!PasswordPolicy.isValid(password)) {
            throw new IllegalStateException(variable + "_PASSWORD: " + PasswordPolicy.MESSAGE);
        }
        if (nombre.isBlank() || nombre.length() > 100 || correo.length() > 150
                || !correo.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalStateException("Revisa los datos de la cuenta " + variable + ": el correo y el nombre deben ser válidos.");
        }

        Usuario admin = new Usuario();
        admin.setNombre(nombre.trim());
        admin.setEmail(correo);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRol(rol);
        repository.save(admin);
    }

}
