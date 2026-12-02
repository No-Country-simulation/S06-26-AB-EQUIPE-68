package com.bitsystem.bitapp.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * POST /api/rota contra um serviço de rotas simulado por um servidor HTTP local (sem chamada à
 * ORS de verdade): repasse da resposta, tempo limite, log sem a localização do usuário, chave em
 * branco e validação dos pontos. O controller é criado com as propriedades {@code ors.*}, como no
 * contexto real.
 */
class RotaControllerTest {

    private static final String CAMINHO_DO_SERVICO = "/v2/directions/driving-car/geojson";
    private static final String GEOJSON =
            "{\"type\":\"FeatureCollection\",\"features\":[{\"properties\":{\"summary\":{\"distance\":1234.5,\"duration\":321.0}}}]}";
    private static final String PEDIDO_VALIDO = "{\"origem\":[-48.5497,-27.5954],\"destino\":[-48.4421,-27.5322]}";
    /** Trechos que aparecem se o log trouxer a origem ou o destino do pedido válido. */
    private static final String[] COORDENADAS_DO_PEDIDO = {"48.5497", "27.5954", "48.4421", "27.5322"};

    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpServer servico;
    private ExecutorService executorDoServico;
    private final AtomicInteger chamadasAoServico = new AtomicInteger();
    private final AtomicReference<String> authorizationRecebida = new AtomicReference<>();
    private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
    private volatile int statusDoServico = 200;
    private volatile String corpoDoServico = GEOJSON;
    private volatile long atrasoDoServicoMs = 0;

    private AnnotationConfigApplicationContext contexto;

    private Logger loggerDaRota;
    private Level nivelAnterior;
    private ListAppender<ILoggingEvent> registros;

    @BeforeEach
    void subirServicoDeRotasESuspenderOsLogs() throws IOException {
        servico = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executorDoServico = Executors.newCachedThreadPool();
        servico.setExecutor(executorDoServico);
        servico.createContext("/", troca -> {
            try {
                chamadasAoServico.incrementAndGet();
                authorizationRecebida.set(troca.getRequestHeaders().getFirst("Authorization"));
                corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                if (atrasoDoServicoMs > 0) {
                    Thread.sleep(atrasoDoServicoMs);
                }
                byte[] corpo = corpoDoServico.getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(statusDoServico, corpo.length);
                troca.getResponseBody().write(corpo);
            } catch (IOException | InterruptedException e) {
                // O cliente já desistiu (tempo limite) ou o teste terminou: nada a responder.
            } finally {
                troca.close();
            }
        });
        servico.start();

        loggerDaRota = (Logger) LoggerFactory.getLogger(RotaController.class);
        nivelAnterior = loggerDaRota.getLevel();
        loggerDaRota.setLevel(Level.ALL);
        registros = new ListAppender<>();
        registros.start();
        loggerDaRota.addAppender(registros);
    }

    @AfterEach
    void derrubarServicoDeRotasEDevolverOsLogs() {
        loggerDaRota.detachAppender(registros);
        loggerDaRota.setLevel(nivelAnterior);
        if (contexto != null) {
            contexto.close();
        }
        servico.stop(0);
        executorDoServico.shutdownNow();
    }

    /** Controller com as propriedades de um teste feliz; valor nulo em {@code ajustes} remove a propriedade. */
    private MockMvc rota(Map<String, Object> ajustes) {
        Map<String, Object> propriedades = new HashMap<>();
        propriedades.put("ors.api.key", "chave-so-de-teste");
        propriedades.put("ors.url", "http://127.0.0.1:" + servico.getAddress().getPort() + CAMINHO_DO_SERVICO);
        propriedades.put("ors.connect-timeout", 500);
        propriedades.put("ors.timeout", 3000);
        propriedades.putAll(ajustes);
        propriedades.values().removeIf(Objects::isNull);

        contexto = new AnnotationConfigApplicationContext();
        contexto.getEnvironment().getPropertySources().addFirst(new MapPropertySource("teste", propriedades));
        contexto.register(RotaController.class);
        contexto.refresh();
        return MockMvcBuilders.standaloneSetup(contexto.getBean(RotaController.class)).build();
    }

    private MockMvc rota() {
        return rota(Map.of());
    }

    private static MvcResult postar(MockMvc mvc, String corpo) throws Exception {
        return mvc.perform(post("/api/rota").contentType(MediaType.APPLICATION_JSON).content(corpo)).andReturn();
    }

    private static JsonNode corpoJson(MvcResult resultado) throws Exception {
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** Tudo o que os registros do controller imprimiram, incluindo a mensagem de uma exceção, se houver. */
    private String textoDosRegistros() {
        return registros.list.stream().map(evento -> {
            IThrowableProxy erro = evento.getThrowableProxy();
            return evento.getFormattedMessage() + (erro == null ? "" : " " + erro.getClassName() + ": " + erro.getMessage());
        }).collect(Collectors.joining("\n"));
    }

    private void assertRotaIndisponivel(MvcResult resultado) throws Exception {
        assertThat(resultado.getResponse().getStatus()).isEqualTo(503);
        JsonNode corpo = corpoJson(resultado);
        assertThat(corpo.path("erro").asText()).isEqualTo("ROTA_INDISPONIVEL");
        assertThat(corpo.path("mensagem").asText()).isNotBlank();
    }

    // ── pedido válido ───────────────────────────────────────────────────

    @Test
    void pedidoValido_repassaOCorpoDoServicoDeRotasSemAlterar_eEnviaAChaveNoCabecalhoAuthorization() throws Exception {
        MvcResult resultado = postar(rota(), PEDIDO_VALIDO);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEqualTo(GEOJSON);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(chamadasAoServico).hasValue(1);
        assertThat(authorizationRecebida.get()).isEqualTo("chave-so-de-teste");
        assertThat(JSON.readTree(corpoRecebido.get()).path("coordinates").toString())
                .isEqualTo("[[-48.5497,-27.5954],[-48.4421,-27.5322]]");
    }

    @Test
    void pedidoValido_naoRegistraAsCoordenadasDeOrigemENemDeDestino() throws Exception {
        postar(rota(), PEDIDO_VALIDO);

        assertThat(textoDosRegistros()).doesNotContain(COORDENADAS_DO_PEDIDO);
    }

    @Test
    void pontosNosLimitesDoGlobo_saoAceitos() throws Exception {
        MvcResult resultado = postar(rota(), "{\"origem\":[-180,-90],\"destino\":[180,90]}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(chamadasAoServico).hasValue(1);
    }

    // ── falha do serviço de rotas ───────────────────────────────────────

    @Test
    void servicoDeRotasMaisLentoQueOTempoLimite_responde503SemEsperarARespostaLenta() throws Exception {
        atrasoDoServicoMs = 2000;
        MockMvc mvc = rota(Map.of("ors.timeout", 300));

        long inicio = System.nanoTime();
        MvcResult resultado = postar(mvc, PEDIDO_VALIDO);
        long ms = (System.nanoTime() - inicio) / 1_000_000;

        assertRotaIndisponivel(resultado);
        assertThat(chamadasAoServico).as("o pedido chegou ao serviço de rotas").hasValue(1);
        assertThat(ms).as("desistiu antes de o serviço lento (2 s) responder").isLessThan(1500);
    }

    @Test
    void servicoDeRotasComErroQueRepeteAsCoordenadas_responde503_eOLogNaoTrazMensagemNemCorpo() throws Exception {
        statusDoServico = 500;
        corpoDoServico = "{\"error\":\"falha na rota de [-48.5497,-27.5954] ate [-48.4421,-27.5322]\"}";

        MvcResult resultado = postar(rota(), PEDIDO_VALIDO);

        assertRotaIndisponivel(resultado);
        String texto = textoDosRegistros();
        assertThat(texto).doesNotContain(COORDENADAS_DO_PEDIDO).doesNotContain("falha na rota");
        assertThat(texto).as("o log da falha traz o tipo da exceção e o código HTTP")
                .contains("HttpServerErrorException").contains("500");
    }

    // ── chave ───────────────────────────────────────────────────────────

    @ParameterizedTest(name = "chave \"{0}\"")
    @ValueSource(strings = {"", "   "})
    void chaveVaziaOuSoComEspacos_responde503SemChamarOServicoDeRotas(String chave) throws Exception {
        MvcResult resultado = postar(rota(Map.of("ors.api.key", chave)), PEDIDO_VALIDO);

        assertRotaIndisponivel(resultado);
        assertThat(chamadasAoServico).hasValue(0);
    }

    @Test
    void chaveNaoConfigurada_responde503SemChamarOServicoDeRotas() throws Exception {
        Map<String, Object> semChave = new HashMap<>();
        semChave.put("ors.api.key", null);

        MvcResult resultado = postar(rota(semChave), PEDIDO_VALIDO);

        assertRotaIndisponivel(resultado);
        assertThat(chamadasAoServico).hasValue(0);
    }

    @Test
    void pedidoInvalido_responde400MesmoSemChaveConfigurada() throws Exception {
        MvcResult resultado = postar(rota(Map.of("ors.api.key", "")), "{\"origem\":[-48.5],\"destino\":[-48.4,-27.5]}");

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(chamadasAoServico).hasValue(0);
    }

    // ── validação do pedido ─────────────────────────────────────────────

    @ParameterizedTest(name = "{0}")
    @MethodSource("pedidosSemOrigemOuDestino")
    void origemOuDestinoAusente_responde400SemChamarOServicoDeRotas(String descricao, String corpo) throws Exception {
        MvcResult resultado = postar(rota(), corpo);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(corpoJson(resultado).path("erro").asText()).isEqualTo("Informe origem e destino.");
        assertThat(chamadasAoServico).hasValue(0);
    }

    static Stream<Arguments> pedidosSemOrigemOuDestino() {
        return Stream.of(
                Arguments.of("sem origem", "{\"destino\":[-48.4,-27.5]}"),
                Arguments.of("sem destino", "{\"origem\":[-48.5,-27.6]}"),
                Arguments.of("sem nenhum dos dois", "{}"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pedidosComPontoInvalido")
    void pontoComQuantidadeDeNumerosErradaOuForaDoGlobo_responde400SemChamarOServicoDeRotas(String descricao, String corpo)
            throws Exception {
        MvcResult resultado = postar(rota(), corpo);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(400);
        assertThat(corpoJson(resultado).path("erro").asText()).isNotBlank();
        assertThat(chamadasAoServico).hasValue(0);
    }

    static Stream<Arguments> pedidosComPontoInvalido() {
        return Stream.of(
                Arguments.of("origem com 1 número", "{\"origem\":[-48.5],\"destino\":[-48.4,-27.5]}"),
                Arguments.of("origem com 3 números", "{\"origem\":[-48.5,-27.6,10],\"destino\":[-48.4,-27.5]}"),
                Arguments.of("origem sem números", "{\"origem\":[],\"destino\":[-48.4,-27.5]}"),
                Arguments.of("destino com 1 número", "{\"origem\":[-48.5,-27.6],\"destino\":[-27.5]}"),
                Arguments.of("destino com 3 números", "{\"origem\":[-48.5,-27.6],\"destino\":[-48.4,-27.5,10]}"),
                Arguments.of("longitude da origem acima de 180", "{\"origem\":[180.1,-27.6],\"destino\":[-48.4,-27.5]}"),
                Arguments.of("longitude do destino abaixo de -180", "{\"origem\":[-48.5,-27.6],\"destino\":[-180.1,-27.5]}"),
                Arguments.of("latitude da origem acima de 90", "{\"origem\":[-48.5,90.1],\"destino\":[-48.4,-27.5]}"),
                Arguments.of("latitude do destino abaixo de -90", "{\"origem\":[-48.5,-27.6],\"destino\":[-48.4,-90.1]}"));
    }
}
