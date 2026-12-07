package com.proyecto.tienda.service;

import com.proyecto.tienda.exception.CampoInvalidoException;
import com.proyecto.tienda.model.TokenRecuperacion;
import com.proyecto.tienda.repository.TokenRecuperacionRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import com.proyecto.tienda.validation.PasswordPolicy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecuperacionService {
    private final UsuarioRepository usuarios;
    private final TokenRecuperacionRepository tokens;
    private final PasswordEncoder passwords;
    private final SecureRandom aleatorio;
    private final Clock reloj;
    private final CorreoRecuperacionService correo;
    private final ApplicationEventPublisher eventos;

    public RecuperacionService(UsuarioRepository usuarios, TokenRecuperacionRepository tokens, PasswordEncoder passwords,
            SecureRandom aleatorio, Clock reloj, CorreoRecuperacionService correo, ApplicationEventPublisher eventos) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.passwords = passwords;
        this.aleatorio = aleatorio;
        this.reloj = reloj;
        this.correo = correo;
        this.eventos = eventos;
    }

    public boolean disponible() {
        return correo.disponible();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void solicitar(String email) {
        if (!disponible()) return;
        var cuenta = usuarios.buscarIdPorEmail(email).flatMap(usuarios::bloquearPorId)
                .filter(u -> u.getEmail().equalsIgnoreCase(email)).orElse(null);
        if (cuenta == null) return;
        var ahora = LocalDateTime.now(reloj);
        var vigente = tokens.findById(cuenta.getId()).orElse(null);
        if (vigente != null && vigente.getEmitidoEn().plusMinutes(1).isAfter(ahora)) return;

        var bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String secreto = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var token = vigente == null ? new TokenRecuperacion(cuenta) : vigente;
        token.renovar(hash(secreto), ahora, ahora.plusMinutes(15));
        tokens.save(token);
        eventos.publishEvent(new CorreoRecuperacionService.RecuperacionSolicitada(cuenta.getEmail(), secreto));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean restablecer(String secreto, String password) {
        if (!PasswordPolicy.isValid(password)) throw new CampoInvalidoException("password", PasswordPolicy.MESSAGE);
        if (secreto == null || !secreto.matches("[A-Za-z0-9_-]{43}")) return false;

        String digest = hash(secreto);
        var usuario = tokens.buscarUsuario(digest).flatMap(usuarios::bloquearPorId).orElse(null);
        if (usuario == null) return false;

        var token = tokens.findById(usuario.getId()).orElse(null);
        if (token == null || !token.getHashToken().equals(digest)
                || !token.getVenceEn().isAfter(LocalDateTime.now(reloj))) return false;

        usuario.setPassword(passwords.encode(password));
        usuario.setVersionSesion(usuario.getVersionSesion() + 1);
        tokens.delete(token);
        return true;
    }

    private static String hash(String secreto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(secreto.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo inicializar SHA-256.", e);
        }
    }
}
