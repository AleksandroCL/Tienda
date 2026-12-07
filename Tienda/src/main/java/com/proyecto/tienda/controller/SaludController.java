package com.proyecto.tienda.controller;

import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SaludController {
    private final ApplicationAvailability disponibilidad;

    public SaludController(ApplicationAvailability disponibilidad) {
        this.disponibilidad = disponibilidad;
    }

    @GetMapping("/salud")
    public ResponseEntity<Void> salud() {
        return disponibilidad.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC
                ? ResponseEntity.noContent().build() : ResponseEntity.status(503).build();
    }
}
