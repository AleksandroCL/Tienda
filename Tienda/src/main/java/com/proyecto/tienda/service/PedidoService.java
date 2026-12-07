package com.proyecto.tienda.service;

import com.proyecto.tienda.dto.PedidoVista;
import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.exception.RecursoNoEncontradoException;
import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.model.Plataforma;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.repository.LicenciaDigitalRepository;
import com.proyecto.tienda.repository.PagoRepository;
import com.proyecto.tienda.repository.PedidoRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PedidoService {
    public enum ResultadoPago { APROBADO, YA_CONFIRMADO, RECHAZADO }

    private static final int MAXIMO_UNIDADES = 100;
    private static final String CAMBIO_CATALOGO = "Cambió el catálogo o el stock. Revisa el carrito antes de pagar.";

    private final PedidoRepository pedidos;
    private final JuegoRepository juegos;
    private final UsuarioRepository usuarios;
    private final PagoRepository pagos;
    private final PagoService procesador;
    private final LicenciaDigitalService entrega;
    private final LicenciaDigitalRepository licencias;
    private final Clock reloj;

    public PedidoService(PedidoRepository pedidos, JuegoRepository juegos, UsuarioRepository usuarios, PagoRepository pagos,
            PagoService procesador, LicenciaDigitalService entrega, LicenciaDigitalRepository licencias, Clock reloj) {
        this.pedidos = pedidos;
        this.juegos = juegos;
        this.usuarios = usuarios;
        this.pagos = pagos;
        this.procesador = procesador;
        this.entrega = entrega;
        this.licencias = licencias;
        this.reloj = reloj;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long preparar(Long usuarioId, Map<Long, Integer> carrito) {
        validarCarrito(carrito);
        var usuario = usuarios.bloquearPorId(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cuenta no está disponible."));
        var seleccion = juegos.bloquearPorIds(carrito.keySet());
        if (seleccion.size() != carrito.size() || seleccion.stream().anyMatch(j -> j.getStock() < carrito.get(j.getId()))) {
            throw new ConflictoException(CAMBIO_CATALOGO);
        }
        var actuales = porId(seleccion);
        var pendientes = pedidos.findByUsuarioIdAndEstadoOrderByIdDesc(usuarioId, Pedido.Estado.PENDIENTE);
        for (var pendiente : pendientes) {
            if (coincide(pendiente, carrito, actuales)) return pendiente.getId();
            pendiente.cancelar();
        }
        var rechazado = pedidos.findFirstByUsuarioIdAndEstadoOrderByIdDesc(usuarioId, Pedido.Estado.RECHAZADO);
        if (rechazado.isPresent() && coincide(rechazado.get(), carrito, actuales)) return rechazado.get().getId();

        var pedido = new Pedido("GH-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT),
                usuario, LocalDateTime.now(reloj));
        for (var juego : seleccion) {
            pedido.incluir(juego, carrito.get(juego.getId()), plataformas(juego));
        }
        return pedidos.save(pedido).getId();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResultadoPago pagar(Long id, Long usuario, Pago.Metodo metodo, Map<Long, Integer> carrito) {
        usuarios.bloquearPorId(usuario).orElseThrow(PedidoService::pedidoInexistente);
        var pedido = pedidos.bloquearPropio(id, usuario).orElseThrow(PedidoService::pedidoInexistente);
        if (pedido.getEstado() == Pedido.Estado.CONFIRMADO) return ResultadoPago.YA_CONFIRMADO;
        if (pedido.getEstado() == Pedido.Estado.CANCELADO) {
            throw new ConflictoException("Este pedido ya no está disponible para pago. Revisa el carrito.");
        }
        if (pagos.findByPedidoIdAndMetodo(id, metodo).isPresent()) return ResultadoPago.RECHAZADO;

        var ids = pedido.getDetalles().stream().map(d -> d.getJuego().getId()).toList();
        var actuales = porId(juegos.bloquearPorIds(ids));
        if (!coincide(pedido, carrito, actuales)) throw new ConflictoException(CAMBIO_CATALOGO);

        var momento = LocalDateTime.now(reloj);
        var pago = pagos.save(procesador.procesar(pedido, metodo, momento));
        if (pago.getEstado() == Pago.Estado.RECHAZADO) {
            pedido.rechazar();
            return ResultadoPago.RECHAZADO;
        }
        for (var detalle : pedido.getDetalles()) {
            var juego = actuales.get(detalle.getJuego().getId());
            juego.setStock(juego.getStock() - detalle.getCantidad());
        }
        pedido.confirmar(momento);
        entrega.entregar(pedido);
        return ResultadoPago.APROBADO;
    }

    public Page<PedidoVista> propios(Long usuario, int pagina) {
        return pedidos.findByUsuarioId(usuario, pagina(pagina)).map(this::resumen);
    }

    public PedidoVista propio(Long id, Long usuario) {
        return detalle(pedidos.findByIdAndUsuarioId(id, usuario).orElseThrow(PedidoService::pedidoInexistente));
    }

    public Page<PedidoVista> buscarAdmin(String consulta, Pedido.Estado estado, LocalDate desde, LocalDate hasta, int pagina) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new ConflictoException("La fecha final debe ser igual o posterior a la fecha inicial.");
        }
        String buscar = consulta == null || consulta.isBlank() ? null : "%" + consulta.strip().toLowerCase(Locale.ROOT) + "%";
        return pedidos.buscarAdmin(buscar, estado, desde == null ? null : desde.atStartOfDay(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay(), pagina(pagina)).map(this::resumen);
    }

    public PedidoVista detalleAdmin(Long id) {
        return detalle(pedidos.buscarDetalle(id).orElseThrow(PedidoService::pedidoInexistente));
    }

    private PedidoVista resumen(Pedido p) {
        return vista(p, List.of(), List.of(), 0);
    }

    private PedidoVista detalle(Pedido p) {
        var detalles = p.getDetalles().stream().map(d -> new PedidoVista.Linea(d.getTitulo(), d.getPlataformas(),
                d.getImagenUrl(), d.getCantidad(), d.getStockCotizado(), d.getPrecioUnitario(), d.getSubtotal())).toList();
        var intentos = pagos.findByPedidoIdOrderByIdDesc(p.getId()).stream()
                .map(a -> new PedidoVista.PagoVista(a.getReferencia(), a.getImporte(), a.getProcesadoEn(),
                    a.getMetodo().getEtiqueta(), a.getEstado())).toList();
        return vista(p, detalles, intentos, licencias.countByDetallePedidoId(p.getId()));
    }

    private PedidoVista vista(Pedido p, List<PedidoVista.Linea> detalles, List<PedidoVista.PagoVista> intentos, long entregadas) {
        return new PedidoVista(p.getId(), p.getNumero(), p.getCreadoEn(), p.getConfirmadoEn(), p.getTotal(),
                p.getEstado(), p.getUsuario().getNombre(), p.getUsuario().getEmail(), detalles, intentos, entregadas);
    }

    private boolean coincide(Pedido pedido, Map<Long, Integer> cantidades, Map<Long, Juego> actuales) {
        if (pedido.getDetalles().size() != cantidades.size()) return false;
        return pedido.getDetalles().stream().allMatch(d -> {
            var id = d.getJuego().getId();
            var juego = actuales.get(id);
            return juego != null && cantidades.getOrDefault(id, 0) == d.getCantidad()
                    && juego.getStock() == d.getStockCotizado() && juego.getStock() >= d.getCantidad()
                    && juego.getPrecio().compareTo(d.getPrecioUnitario()) == 0
                    && juego.getTitulo().equals(d.getTitulo()) && plataformas(juego).equals(d.getPlataformas());
        });
    }

    private void validarCarrito(Map<Long, Integer> carrito) {
        if (carrito.isEmpty()) throw new ConflictoException("Agrega al menos un juego al carrito para continuar.");
        if (carrito.values().stream().anyMatch(c -> c <= 0) || carrito.values().stream().mapToLong(Integer::longValue).sum() > MAXIMO_UNIDADES) {
            throw new ConflictoException("Puedes adquirir hasta " + MAXIMO_UNIDADES + " unidades por pedido.");
        }
    }

    private Map<Long, Juego> porId(List<Juego> lista) {
        return lista.stream().collect(Collectors.toMap(Juego::getId, Function.identity()));
    }

    private String plataformas(Juego juego) {
        return juego.getPlataformas().stream().map(Plataforma::getNombre).sorted().collect(Collectors.joining(" · "));
    }

    private PageRequest pagina(int pagina) {
        return PageRequest.of(Math.max(0, pagina), 10, Sort.by(Sort.Direction.DESC, "creadoEn", "id"));
    }

    private static RecursoNoEncontradoException pedidoInexistente() {
        return new RecursoNoEncontradoException("El pedido solicitado no está disponible.");
    }
}
