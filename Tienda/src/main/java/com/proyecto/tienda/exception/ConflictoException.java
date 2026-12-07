package com.proyecto.tienda.exception;

public class ConflictoException extends IllegalStateException {
    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
