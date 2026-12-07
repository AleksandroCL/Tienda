package com.proyecto.tienda.config;

import com.proyecto.tienda.model.Categoria;
import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.model.Plataforma;
import com.proyecto.tienda.repository.CategoriaRepository;
import com.proyecto.tienda.repository.DetallePedidoRepository;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.repository.PlataformaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CatalogoDemo {
    private static final List<Ficha> CATALOGO = List.of(
            new Ficha("Resident Evil Requiem", "Alterna entre Grace y Leon para investigar una nueva amenaza en Raccoon City.",
                    "249.90", 18, "2026-02-27", "resident-evil-requiem", Set.of("Terror", "Acción"),
                    Set.of("PC", "PlayStation 5", "Xbox Series X/S")),
            new Ficha("The Last of Us Part I", "Acompaña a Joel y Ellie en su viaje por un país marcado por la infección.",
                    "189.90", 12, "2023-03-28", "the-last-of-us-part-i", Set.of("Acción", "Aventura"),
                    Set.of("PC", "PlayStation 5")),
            new Ficha("The Last of Us Part II Remastered", "Recorre el Seattle posapocalíptico desde las perspectivas de Ellie y Abby.",
                    "199.90", 9, "2025-04-03", "the-last-of-us-part-ii", Set.of("Acción", "Aventura"),
                    Set.of("PC", "PlayStation 5")),
            new Ficha("DOOM", "Ábrete paso entre demonios en las instalaciones marcianas de la UAC.",
                    "59.90", 16, "2016-05-13", "doom", Set.of("Acción", "Shooter"),
                    Set.of("PC", "PlayStation 4", "Xbox One", "Nintendo Switch")),
            new Ficha("EA SPORTS FC 26", "Lleva a tu club a lo más alto en Carrera o arma un equipo para competir en Ultimate Team.",
                    "239.90", 15, "2025-09-26", "ea-sports-fc-26", Set.of("Deportes"),
                    Set.of("PC", "PlayStation 5", "Xbox Series X/S")),
            new Ficha("Cyberpunk 2077", "Forja tu reputación como mercenario en los distritos de Night City.",
                    "159.90", 12, "2020-12-10", "cyberpunk-2077", Set.of("RPG", "Acción"),
                    Set.of("PC", "PlayStation 5", "Xbox Series X/S")),
            new Ficha("God of War Ragnarök", "Viaja con Kratos y Atreus por los nueve reinos mientras se acerca el Ragnarök.",
                    "209.90", 8, "2024-09-19", "god-of-war-ragnarok", Set.of("Acción", "Aventura"),
                    Set.of("PC", "PlayStation 4", "PlayStation 5")),
            new Ficha("Elden Ring", "Explora las Tierras Intermedias, derrota semidioses y reúne las Grandes Runas.",
                    "219.90", 10, "2022-02-25", "elden-ring", Set.of("RPG", "Acción"),
                    Set.of("PC", "PlayStation 4", "PlayStation 5", "Xbox One", "Xbox Series X/S")),
            new Ficha("Marvel's Spider-Man 2", "Recorre Nueva York con Peter Parker y Miles Morales frente a una amenaza simbionte.",
                    "209.90", 10, "2025-01-30", "marvels-spider-man-2", Set.of("Acción", "Aventura"),
                    Set.of("PC", "PlayStation 5")),
            new Ficha("Black Myth: Wukong", "Encarna al Predestinado y enfréntate a criaturas de la mitología china.",
                    "199.90", 9, "2024-08-20", "black-myth-wukong", Set.of("RPG", "Acción"),
                    Set.of("PC", "PlayStation 5")));

    private static final List<Ficha> ANTERIORES = List.of(
            new Ficha("Horizonte de Neón", "Explora una ciudad futurista y resuelve sus misterios.",
                    "79.90", 18, "2025-06-15", null, Set.of("Aventura"), Set.of("PC", "PlayStation 5")),
            new Ficha("Bastión Estelar", "Construye y defiende colonias en una campaña de estrategia.",
                    "59.90", 3, "2025-06-15", null, Set.of("Estrategia"), Set.of("PC")),
            new Ficha("Liga Relámpago", "Compite en un torneo deportivo de ritmo rápido.",
                    "99.90", 7, "2025-06-15", null, Set.of("Deportes"), Set.of("PlayStation 5", "Xbox Series X/S")),
            new Ficha("Islas de Bruma", "Reúne aliados y descubre las historias de un archipiélago.",
                    "89.90", 0, "2025-06-15", null, Set.of("RPG"), Set.of("Nintendo Switch")),
            new Ficha("Última Señal", "Investiga una estación perdida antes de que caiga la noche.",
                    "49.90", 2, "2025-06-15", null, Set.of("Terror"), Set.of("PC", "PlayStation 4")),
            new Ficha("Circuito Cenital", "Completa desafíos de acción con rutas y objetivos alternativos.",
                    "69.90", 12, "2025-06-15", null, Set.of("Acción"), Set.of("Xbox One")));

    private final JuegoRepository juegos;
    private final CategoriaRepository categorias;
    private final PlataformaRepository plataformas;
    private final DetallePedidoRepository detalles;

    public CatalogoDemo(JuegoRepository juegos, CategoriaRepository categorias,
            PlataformaRepository plataformas, DetallePedidoRepository detalles) {
        this.juegos = juegos;
        this.categorias = categorias;
        this.plataformas = plataformas;
        this.detalles = detalles;
    }

    @Transactional
    public void cargar() {
        List<String> titulos = Stream.concat(ANTERIORES.stream(), CATALOGO.stream()).map(Ficha::titulo).toList();
        List<Juego> existentes = juegos.findByTituloInOrderById(titulos);
        Map<String, Ficha> fichasAnteriores = ANTERIORES.stream()
                .collect(Collectors.toMap(Ficha::titulo, Function.identity()));
        List<Juego> reemplazables = existentes.stream()
                .filter(juego -> fichasAnteriores.containsKey(juego.getTitulo()))
                .filter(juego -> fichasAnteriores.get(juego.getTitulo()).coincide(juego))
                .filter(juego -> !detalles.existsByJuegoId(juego.getId()))
                .toList();

        if (reemplazables.isEmpty() && juegos.count() != 0) {
            return;
        }

        Map<String, Categoria> porCategoria = porNombre(categorias.findAll(), Categoria::getNombre);
        Map<String, Plataforma> porPlataforma = porNombre(plataformas.findAll(), Plataforma::getNombre);
        Set<String> titulosExistentes = existentes.stream()
                .map(juego -> juego.getTitulo().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        var pendientes = new ArrayDeque<>(CATALOGO.stream()
                .filter(ficha -> !titulosExistentes.contains(ficha.titulo().toLowerCase(Locale.ROOT)))
                .filter(ficha -> porCategoria.keySet().containsAll(ficha.categorias())
                        && porPlataforma.keySet().containsAll(ficha.plataformas()))
                .toList());

        for (Juego juego : reemplazables) {
            if (pendientes.isEmpty()) {
                break;
            }
            pendientes.removeFirst().aplicar(juego, porCategoria, porPlataforma);
        }
        for (Ficha ficha : pendientes) {
            Juego juego = new Juego();
            ficha.aplicar(juego, porCategoria, porPlataforma);
            juegos.save(juego);
        }
    }

    private static <T> Map<String, T> porNombre(List<T> elementos, Function<T, String> nombre) {
        return elementos.stream().collect(Collectors.toMap(nombre, Function.identity()));
    }

    private record Ficha(String titulo, String descripcion, String precio, int stock, String lanzamiento,
            String portada, Set<String> categorias, Set<String> plataformas) {

        private boolean coincide(Juego juego) {
            return descripcion.equals(juego.getDescripcion())
                    && new BigDecimal(precio).compareTo(juego.getPrecio()) == 0
                    && Integer.valueOf(stock).equals(juego.getStock())
                    && LocalDate.parse(lanzamiento).equals(juego.getFechaLanzamiento())
                    && juego.getImagenUrl() == null
                    && categorias.equals(juego.getCategorias().stream().map(Categoria::getNombre).collect(Collectors.toSet()))
                    && plataformas.equals(juego.getPlataformas().stream().map(Plataforma::getNombre).collect(Collectors.toSet()));
        }

        private void aplicar(Juego juego, Map<String, Categoria> porCategoria, Map<String, Plataforma> porPlataforma) {
            juego.setTitulo(titulo);
            juego.setDescripcion(descripcion);
            juego.setPrecio(new BigDecimal(precio));
            juego.setStock(stock);
            juego.setFechaLanzamiento(LocalDate.parse(lanzamiento));
            juego.setImagenUrl("/img/juegos/" + portada + ".jpg");
            juego.setCategorias(categorias.stream().map(porCategoria::get).collect(Collectors.toSet()));
            juego.setPlataformas(plataformas.stream().map(porPlataforma::get).collect(Collectors.toSet()));
        }
    }
}
