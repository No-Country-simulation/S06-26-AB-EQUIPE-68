package com.bitsystem.bitapp.dto;

import com.bitsystem.bitapp.domain.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public class AuthDto {

    public record RegisterRequest(
        @NotBlank String nome,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 6) String password,
        String cidade,
        String whatsapp,
        String nivelProfissional,
        String areaTecnologia,
        String competenciasAtuais,
        String idioma
    ) {
        public RegisterRequest {
            email = Emails.normalizar(email); // antes da validação
        }
    }

    public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password
    ) {
        public LoginRequest {
            email = Emails.normalizar(email); // antes da validação
        }
    }

    public record GoogleLoginRequest(
        @NotBlank String credential,
        String idioma // idioma da tela; só vale ao criar a conta
    ) {}

    public record ProfileUpdateRequest(
        String nome,
        String cidade,
        String whatsapp,
        String nivelProfissional,
        String areaTecnologia,
        String competenciasAtuais,
        String idiomaPreferido
    ) {}

    public record Response(
        String token,
        String refreshToken,
        Long userId,
        String nome,
        String email,
        String cidade,
        String whatsapp,
        String nivelProfissional,
        String areaTecnologia,
        String competenciasAtuais,
        String idiomaPreferido
    ) {}

    public record UserResponse(
        Long id,
        String nome,
        String email,
        String cidade,
        String whatsapp,
        String nivelProfissional,
        String areaTecnologia,
        String competenciasAtuais,
        String idiomaPreferido,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
    ) {}
}
