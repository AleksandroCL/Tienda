package com.proyecto.tienda.config;

import java.util.Set;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration
@Profile("prod")
class ConfiguracionProduccion {
    private static final Set<String> CLAVES_LOCALES = Set.of(
            "GameHubLocalDb8!", "GameHubLocalRoot8!", "DemoAdmin!2026", "DemoJugador!2026");

    @Bean
    static BeanFactoryPostProcessor validarProduccion(Environment env) {
        return factory -> {
            if (env.acceptsProfiles(Profiles.of("demo")) || env.getProperty("app.bootstrap.demo.enabled", Boolean.class, false)) {
                throw new IllegalStateException("Producción no admite el perfil ni las cuentas de evaluación.");
            }
            for (String variable : Set.of("DB_URL", "DB_USERNAME", "DB_PASSWORD")) {
                if (env.getProperty(variable, "").isBlank()) {
                    throw new IllegalStateException("Configura la variable externa " + variable + " para producción.");
                }
            }
            String url = env.getProperty("DB_URL", "").toLowerCase(java.util.Locale.ROOT);
            if (url.contains("sslmode=disabled") || url.contains("usessl=false") || url.contains("allowpublickeyretrieval=true")) {
                throw new IllegalStateException("DB_URL debe utilizar una conexión MySQL protegida para producción.");
            }
            if (!env.getProperty("app.resend.api-key", "").isBlank()
                    && !env.getProperty("app.base-url", "").strip().regionMatches(true, 0, "https://", 0, 8)) {
                throw new IllegalStateException("Configura APP_BASE_URL con HTTPS para la recuperación en producción.");
            }
            String correoAdmin = env.getProperty("app.bootstrap.admin.email", "").strip();
            if (CLAVES_LOCALES.contains(env.getProperty("DB_PASSWORD", ""))
                    || CLAVES_LOCALES.contains(env.getProperty("app.bootstrap.admin.password", ""))
                    || correoAdmin.toLowerCase(java.util.Locale.ROOT).endsWith("@gamehub.example")) {
                throw new IllegalStateException("Producción exige credenciales distintas de las de evaluación.");
            }
        };
    }
}
