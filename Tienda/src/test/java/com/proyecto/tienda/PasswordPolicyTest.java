package com.proyecto.tienda;

import static org.junit.jupiter.api.Assertions.*;

import com.proyecto.tienda.validation.PasswordPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Corta1!", "nominuscula1!", "SinNumero!", "SinSimbolo9", "SinSimbolo9 "})
    void rechazaContrasenasQueIncumplenLaPolitica(String candidata) {
        assertFalse(PasswordPolicy.isValid(candidata));
    }

    @Test
    void verificaLimiteUtf8DeBCrypt() {
        assertTrue(PasswordPolicy.isValid("Ú1!" + "é".repeat(34)));
        assertFalse(PasswordPolicy.isValid("Ú1!" + "é".repeat(35)));
    }
}
