package com.bitsystem.bitapp.service;

import com.bitsystem.bitapp.domain.Emails;
import com.bitsystem.bitapp.exception.BusinessException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import java.io.IOException;
import java.security.GeneralSecurityException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Transforma o ID token enviado pelo navegador na identidade confirmada pelo Google. */
@Component
public class VerificadorGoogle {

    private static final Logger log = LoggerFactory.getLogger(VerificadorGoogle.class);

    public record Identidade(String email, String nome) {}

    private final GoogleIdTokenVerifier verifier;
    private final boolean configurado;

    public VerificadorGoogle(GoogleIdTokenVerifier verifier,
            @Value("${google.oauth.client-id:}") String clientId) {
        this.verifier = verifier;
        this.configurado = !clientId.isBlank();
    }

    public Identidade verificar(String credential) {
        if (!configurado) {
            throw new BusinessException("GOOGLE_NAO_CONFIGURADO", "Login com Google não está configurado.");
        }

        GoogleIdToken token;
        try {
            token = verifier.verify(credential);
        } catch (IOException ex) {
            log.warn("[VerificadorGoogle] Não foi possível falar com o Google: {}", ex.getClass().getSimpleName());
            throw new BusinessException("GOOGLE_INDISPONIVEL",
                    "Não foi possível confirmar o login com o Google. Tente novamente.");
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw tokenInvalido();
        }
        if (token == null) {
            throw tokenInvalido();
        }

        GoogleIdToken.Payload payload = token.getPayload();
        String email = Emails.normalizar(payload.getEmail());
        if (email == null || email.isBlank() || !Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw new BusinessException("GOOGLE_EMAIL_NAO_VERIFICADO", "O e-mail da conta Google não é verificado.");
        }

        String nome = payload.get("name") instanceof String n && !n.isBlank()
                ? n
                : email.substring(0, email.indexOf('@'));
        return new Identidade(email, nome);
    }

    private static BusinessException tokenInvalido() {
        return new BusinessException("GOOGLE_TOKEN_INVALIDO", "Não foi possível validar o login com o Google.");
    }
}
