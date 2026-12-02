package com.bitsystem.bitapp.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * O painel do CVV aparece na hora, calculado no navegador (saude-shared.js) com as notas-teto
 * copiadas do backend. Se os dois lados divergirem, o painel mostrado antes da resposta do servidor
 * deixa de ser o que o servidor decide. Não executa o JavaScript: lê os dois números do arquivo.
 */
class LimitesCvvFrontendTest {

    private static final Path SAUDE_SHARED =
            Path.of(System.getProperty("basedir", ".")).resolve("../frontend/js/saude-shared.js").normalize();

    private static int constanteDoFrontend(String nome) throws IOException {
        Matcher m = Pattern.compile("\\bconst\\s+" + nome + "\\s*=\\s*(\\d+)\\s*;")
                .matcher(Files.readString(SAUDE_SHARED));
        assertThat(m.find()).as("const " + nome + " em saude-shared.js").isTrue();
        return Integer.parseInt(m.group(1));
    }

    @Test
    void notasTetoDoCvvNoNavegador_saoAsMesmasDoBackend() throws IOException {
        assertThat(constanteDoFrontend("NOTA_MAX_REFORCADO"))
                .as("NOTA_MAX_REFORCADO no navegador e no SaudeMentalService")
                .isEqualTo(SaudeMentalService.NOTA_MAX_REFORCADO);
        assertThat(constanteDoFrontend("NOTA_MAX_PREVENTIVO"))
                .as("NOTA_MAX_PREVENTIVO no navegador e no SaudeMentalService")
                .isEqualTo(SaudeMentalService.NOTA_MAX_PREVENTIVO);
    }
}
