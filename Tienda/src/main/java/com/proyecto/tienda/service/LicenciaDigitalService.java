package com.proyecto.tienda.service;

import com.proyecto.tienda.dto.LicenciaVista;
import com.proyecto.tienda.exception.RecursoNoEncontradoException;
import com.proyecto.tienda.model.LicenciaDigital;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.repository.LicenciaDigitalRepository;
import java.security.SecureRandom;
import java.util.ArrayList;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LicenciaDigitalService {
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final LicenciaDigitalRepository licencias;
    private final SecureRandom aleatorio;

    public LicenciaDigitalService(LicenciaDigitalRepository licencias, SecureRandom aleatorio) {
        this.licencias = licencias;
        this.aleatorio = aleatorio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void entregar(Pedido pedido) {
        if (pedido.getEstado() != Pedido.Estado.CONFIRMADO) {
            throw new IllegalStateException("Se requiere un pedido confirmado para entregar los códigos.");
        }
        var nuevas = new ArrayList<LicenciaDigital>();
        for (var detalle : pedido.getDetalles()) {
            for (int unidad = 1; unidad <= detalle.getCantidad(); unidad++) {
                nuevas.add(new LicenciaDigital(detalle, unidad, generarCodigo()));
            }
        }
        licencias.saveAll(nuevas);
    }

    @Transactional(readOnly = true)
    public Page<LicenciaVista> biblioteca(Long usuario, int pagina) {
        return licencias.biblioteca(usuario, Pedido.Estado.CONFIRMADO,
                PageRequest.of(Math.max(0, pagina), 12, Sort.by(Sort.Direction.DESC, "id")));
    }

    @Transactional(readOnly = true)
    public String codigo(Long id, Long usuario) {
        return licencias.codigoPropio(id, usuario, Pedido.Estado.CONFIRMADO)
                .orElseThrow(() -> new RecursoNoEncontradoException("El código solicitado no está disponible."));
    }

    private String generarCodigo() {
        var codigo = new StringBuilder("GH");
        for (int bloque = 0; bloque < 4; bloque++) {
            codigo.append('-');
            for (int caracter = 0; caracter < 4; caracter++) {
                codigo.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
            }
        }
        return codigo.toString();
    }
}
