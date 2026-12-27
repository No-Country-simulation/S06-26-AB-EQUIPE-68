package com.bitsystem.bitapp.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.bitsystem.bitapp.exception.BusinessException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.junit.jupiter.api.Test;

class VerificadorGoogleTest {

    @Test
    void semClientId_recusaSemChamarOGoogle() {
        GoogleIdTokenVerifier verifier = mock(GoogleIdTokenVerifier.class);

        assertThatThrownBy(() -> new VerificadorGoogle(verifier, " ").verificar("qualquer"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> org.assertj.core.api.Assertions.assertThat(ex.getCode())
                                .isEqualTo("GOOGLE_NAO_CONFIGURADO"));
        verifyNoInteractions(verifier);
    }
}
