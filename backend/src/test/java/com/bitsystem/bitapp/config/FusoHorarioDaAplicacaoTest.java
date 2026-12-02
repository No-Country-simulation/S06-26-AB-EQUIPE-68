package com.bitsystem.bitapp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bitsystem.bitapp.BitappApplication;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * O fuso da aplicação é aplicado na subida, antes de qualquer bean. Cada caso sobe a aplicação
 * inteira por SpringApplicationBuilder, e não por @SpringBootTest, para definir a propriedade e o
 * fuso da JVM de cada um sem depender do cache de contextos do Spring. O fuso padrão da JVM é
 * devolvido ao valor anterior ao fim de cada caso, porque os testes compartilham a mesma JVM.
 */
class FusoHorarioDaAplicacaoTest {

    private TimeZone fusoAnterior;
    private final AtomicReference<ZoneId> fusoAoPrepararOContexto = new AtomicReference<>();

    @BeforeEach
    void guardarFusoPadraoDaJvm() {
        fusoAnterior = TimeZone.getDefault();
    }

    @AfterEach
    void devolverFusoPadraoDaJvm() {
        TimeZone.setDefault(fusoAnterior);
    }

    /** Sobe a aplicação inteira, em porta aleatória e com um H2 só deste caso. */
    private ConfigurableApplicationContext subir(String... argumentos) {
        List<String> args = new ArrayList<>(List.of(
                "--server.port=0",
                "--spring.main.banner-mode=off",
                "--spring.datasource.url=jdbc:h2:mem:fuso-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;MODE=MySQL"));
        args.addAll(List.of(argumentos));
        return new SpringApplicationBuilder(BitappApplication.class)
                .initializers(contexto -> fusoAoPrepararOContexto.set(ZoneId.systemDefault()))
                .run(args.toArray(String[]::new));
    }

    @Test
    void fusoConfigurado_viraOFusoPadraoDaJvm_antesDeQualquerBean() {
        try (ConfigurableApplicationContext contexto = subir("--app.fuso-horario=Africa/Luanda")) {
            assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Africa/Luanda"));
            assertThat(fusoAoPrepararOContexto.get())
                    .as("fuso padrão da JVM quando o contexto ainda não criou nenhum bean")
                    .isEqualTo(ZoneId.of("Africa/Luanda"));
        }
    }

    @Test
    void semAVariavel_oFusoPadraoEODeBrasilia_mesmoComAJvmEmUtc() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

        try (ConfigurableApplicationContext contexto = subir()) {
            assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Test
    void valorQueNaoEFusoValido_impedeASubida_eAMensagemCitaAVariavelEOValorRecusado() {
        assertThatThrownBy(() -> subir("--app.fuso-horario=Lugar/Inexistente").close())
                .satisfies(erro -> assertThat(mensagensDaCadeia(erro))
                        .anySatisfy(mensagem -> assertThat(mensagem)
                                .contains("APP_FUSO_HORARIO")
                                .contains("Lugar/Inexistente")));
    }

    private static List<String> mensagensDaCadeia(Throwable erro) {
        List<String> mensagens = new ArrayList<>();
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            mensagens.add(String.valueOf(causa.getMessage()));
        }
        return mensagens;
    }
}
