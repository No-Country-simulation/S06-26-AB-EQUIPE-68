package com.bitsystem.bitapp.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/rota")
public class RotaController {

    private static final Logger log = LoggerFactory.getLogger(RotaController.class);

    /** Valor de ors.api.key quando a variável ORS_API_KEY não existe (application.properties). */
    private static final String CHAVE_NAO_CONFIGURADA = "NAO_CONFIGURADA";

    private final String orsApiKey;
    private final String orsUrl;
    private final RestTemplate restTemplate;

    public RotaController(
            @Value("${ors.api.key:NAO_CONFIGURADA}") String orsApiKey,
            @Value("${ors.url}") String orsUrl,
            @Value("${ors.connect-timeout:1000}") int connectTimeout,
            @Value("${ors.timeout:8000}") int timeout) {
        this.orsApiKey = orsApiKey;
        this.orsUrl = orsUrl;
        this.restTemplate = comTempos(connectTimeout, timeout);
    }

    /** Sem tempo limite, um serviço de rotas travado deixaria a requisição presa no servidor. */
    private static RestTemplate comTempos(int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return new RestTemplate(factory);
    }

    @PostMapping
    public ResponseEntity<?> calcularRota(@RequestBody Map<String, double[]> body) {
        double[] origem = body.get("origem");   // [lng, lat]
        double[] destino = body.get("destino"); // [lng, lat]

        if (origem == null || destino == null) {
            return ResponseEntity.badRequest()
                .body(Map.of("erro", "Informe origem e destino."));
        }

        // Erro de quem chamou responde 400 mesmo sem chave configurada: o pedido é conferido antes.
        if (!pontoValido(origem) || !pontoValido(destino)) {
            return ResponseEntity.badRequest()
                .body(Map.of("erro", "Origem e destino devem ser [longitude, latitude], "
                                     + "com longitude de -180 a 180 e latitude de -90 a 90."));
        }

        // Sem chave (ausente ou em branco) não há o que pedir à ORS: responde direto, sem chamada externa.
        if (chaveNaoConfigurada()) {
            return ResponseEntity.status(503)
                .body(Map.of("erro", "ROTA_INDISPONIVEL",
                             "mensagem", "Servico de rotas temporariamente indisponivel."));
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", orsApiKey);

            Map<String, Object> payload = Map.of(
                "coordinates", new double[][]{ origem, destino }
            );

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            // Origem e destino não vão para o log: a origem é a localização do usuário.
            log.info("Chamando o serviço de rotas");
            ResponseEntity<String> resp = restTemplate.postForEntity(orsUrl, entity, String.class);

            return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(resp.getBody());

        } catch (Exception ex) {
            // Só o tipo da exceção e o código HTTP: a mensagem da exceção e o corpo da resposta do
            // serviço de rotas costumam repetir as coordenadas do pedido.
            log.warn("Falha ao chamar o serviço de rotas: {}", resumoDaFalha(ex));
            // Fallback: avisa o frontend que a rota real falhou
            return ResponseEntity.status(503)
                .body(Map.of("erro", "ROTA_INDISPONIVEL",
                             "mensagem", "Servico de rotas temporariamente indisponivel."));
        }
    }

    private boolean chaveNaoConfigurada() {
        return orsApiKey == null || orsApiKey.isBlank() || CHAVE_NAO_CONFIGURADA.equals(orsApiKey);
    }

    /** Um ponto é [longitude, latitude]: dois números, longitude de -180 a 180, latitude de -90 a 90. */
    private static boolean pontoValido(double[] ponto) {
        if (ponto.length != 2) {
            return false;
        }
        double longitude = ponto[0];
        double latitude = ponto[1];
        return longitude >= -180 && longitude <= 180 && latitude >= -90 && latitude <= 90;
    }

    private static String resumoDaFalha(Exception ex) {
        if (ex instanceof RestClientResponseException resposta) {
            return ex.getClass().getName() + " (HTTP " + resposta.getStatusCode().value() + ")";
        }
        return ex.getClass().getName();
    }
}
