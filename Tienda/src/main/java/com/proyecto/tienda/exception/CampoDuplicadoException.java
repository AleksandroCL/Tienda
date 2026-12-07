package com.proyecto.tienda.exception;

public class CampoDuplicadoException extends CampoInvalidoException {
    public CampoDuplicadoException(String campo, String mensaje) {
        super(campo, mensaje);
    }
}
