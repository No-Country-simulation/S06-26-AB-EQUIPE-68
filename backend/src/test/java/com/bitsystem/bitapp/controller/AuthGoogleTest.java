package com.bitsystem.bitapp.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.bitsystem.bitapp.domain.AuthProvider;
import com.bitsystem.bitapp.domain.User;
import com.bitsystem.bitapp.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** POST /api/auth/google com o verificador do Google simulado (nenhuma chamada externa). */
@SpringBootTest(properties = "google.oauth.client-id=client-id-de-teste")
@AutoConfigureMockMvc
class AuthGoogleTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository usuarios;
    @MockBean private GoogleIdTokenVerifier verifier;

    @Test
    void emailNovo_criaContaSemSenhaEDevolveTokenValido() throws Exception {
        String email = emailNovo();
        googleConfirma("tok-novo", email, "Pessoa Google", true);

        MvcResult res = entrarComGoogle("tok-novo");

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(corpo(res).path("data").path("nome").asText()).isEqualTo("Pessoa Google");
        assertThat(statusDoMe(token(res))).isEqualTo(200);
        User criado = usuarios.findByEmail(email).orElseThrow();
        assertThat(criado.getProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(criado.getPasswordHash()).isNull();
    }

    @Test
    void segundoAcesso_reaproveitaAContaEEncerraASessaoAnterior() throws Exception {
        String email = emailNovo();
        googleConfirma("tok-duas-vezes", email, "Pessoa", true);

        MvcResult primeiro = entrarComGoogle("tok-duas-vezes");
        MvcResult segundo = entrarComGoogle("tok-duas-vezes");

        assertThat(corpo(segundo).path("data").path("userId").asLong())
                .isEqualTo(corpo(primeiro).path("data").path("userId").asLong());
        assertThat(statusDoMe(token(primeiro))).isEqualTo(401);
        assertThat(statusDoMe(token(segundo))).isEqualTo(200);
    }

    @Test
    void contaComSenha_viraGoogleMantemOPerfilESenhaETokenAntigosDeixamDeValer() throws Exception {
        String email = emailNovo();
        MvcResult cadastro = postar("/api/auth/register", Map.of("nome", "Nome Cadastrado", "email", email,
                "password", "123456", "areaTecnologia", "Java"));
        googleConfirma("tok-conversao", email, "Nome no Google", true);

        MvcResult res = entrarComGoogle("tok-conversao");

        assertThat(corpo(res).path("data").path("userId").asLong())
                .isEqualTo(corpo(cadastro).path("data").path("userId").asLong());
        assertThat(corpo(res).path("data").path("nome").asText()).isEqualTo("Nome Cadastrado");
        assertThat(corpo(res).path("data").path("areaTecnologia").asText()).isEqualTo("Java");
        assertThat(statusDoMe(token(cadastro))).isEqualTo(401);
        User convertido = usuarios.findByEmail(email).orElseThrow();
        assertThat(convertido.getProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(convertido.getPasswordHash()).isNull();

        MvcResult comSenha = postar("/api/auth/login", Map.of("email", email, "password", "123456"));
        assertThat(comSenha.getResponse().getStatus()).isEqualTo(422);
        assertThat(corpo(comSenha).path("codigo").asText()).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void tokenRecusadoPeloGoogle_devolve422() throws Exception {
        when(verifier.verify("tok-ruim")).thenReturn(null);

        assertErro(entrarComGoogle("tok-ruim"), "GOOGLE_TOKEN_INVALIDO");
    }

    @Test
    void tokenMalFormado_devolve422() throws Exception {
        when(verifier.verify("lixo")).thenThrow(new IllegalArgumentException("formato"));

        assertErro(entrarComGoogle("lixo"), "GOOGLE_TOKEN_INVALIDO");
    }

    @Test
    void googleForaDoAr_devolve422ComCodigoProprio() throws Exception {
        when(verifier.verify("tok-sem-rede")).thenThrow(new IOException("sem rede"));

        assertErro(entrarComGoogle("tok-sem-rede"), "GOOGLE_INDISPONIVEL");
    }

    @Test
    void emailNaoVerificado_naoCriaConta() throws Exception {
        String email = emailNovo();
        googleConfirma("tok-nao-verificado", email, "Pessoa", false);

        assertErro(entrarComGoogle("tok-nao-verificado"), "GOOGLE_EMAIL_NAO_VERIFICADO");
        assertThat(usuarios.findByEmail(email)).isEmpty();
    }

    @Test
    void credentialVazio_devolve400() throws Exception {
        assertThat(entrarComGoogle("").getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void idiomaDaTela_valeSoNaCriacaoDaConta() throws Exception {
        googleConfirma("tok-idioma", emailNovo(), "Persona", true);

        MvcResult criacao = postar("/api/auth/google", Map.of("credential", "tok-idioma", "idioma", "es"));
        MvcResult depois = postar("/api/auth/google", Map.of("credential", "tok-idioma", "idioma", "pt"));

        assertThat(corpo(criacao).path("data").path("idiomaPreferido").asText()).isEqualTo("es");
        assertThat(corpo(depois).path("data").path("idiomaPreferido").asText()).isEqualTo("es");
    }

    // ── e-mail em outra grafia é a mesma conta ──────────────────────────

    @Test
    void cadastroNumaGrafia_loginComSenhaEmOutra_entraNaMesmaConta() throws Exception {
        String email = emailNovo();
        MvcResult cadastro = cadastrar("  " + email.toUpperCase() + " ");

        MvcResult login = postar("/api/auth/login",
                Map.of("email", " Google" + email.substring(6) + "  ", "password", "123456"));

        assertThat(cadastro.getResponse().getStatus()).isEqualTo(201);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        assertThat(userId(login)).isEqualTo(userId(cadastro));
        assertThat(corpo(login).path("data").path("email").asText()).isEqualTo(email);
    }

    @Test
    void cadastroNumaGrafia_googleEmOutra_entraNaMesmaConta() throws Exception {
        String email = emailNovo();
        MvcResult cadastro = cadastrar("Google" + email.substring(6));
        googleConfirma("tok-grafia", email.toUpperCase(), "Pessoa", true);

        MvcResult google = entrarComGoogle("tok-grafia");

        assertThat(userId(google)).isEqualTo(userId(cadastro));
        assertThat(usuarios.findAll()).filteredOn(u -> u.getEmail().equalsIgnoreCase(email)).hasSize(1);
    }

    @Test
    void segundoCadastroEmOutraGrafia_ehRecusado() throws Exception {
        String email = emailNovo();
        cadastrar(email);

        MvcResult repetido = cadastrar(email.toUpperCase());

        assertErro(repetido, "EMAIL_EXISTS");
    }

    private MvcResult cadastrar(String email) throws Exception {
        return postar("/api/auth/register", Map.of("nome", "Pessoa", "email", email, "password", "123456"));
    }

    private long userId(MvcResult res) throws Exception {
        return corpo(res).path("data").path("userId").asLong();
    }

    private void googleConfirma(String credential, String email, String nome, boolean verificado) throws Exception {
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload().setEmail(email).setEmailVerified(verificado);
        payload.set("name", nome);
        GoogleIdToken token = mock(GoogleIdToken.class);
        when(token.getPayload()).thenReturn(payload);
        when(verifier.verify(credential)).thenReturn(token);
    }

    private static String emailNovo() {
        return "google-" + UUID.randomUUID() + "@teste.com";
    }

    private MvcResult entrarComGoogle(String credential) throws Exception {
        return postar("/api/auth/google", Map.of("credential", credential));
    }

    private MvcResult postar(String caminho, Map<String, String> dados) throws Exception {
        return mvc.perform(post(caminho).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(dados))).andReturn();
    }

    private int statusDoMe(String token) throws Exception {
        return mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getStatus();
    }

    private String token(MvcResult res) throws Exception {
        return corpo(res).path("data").path("token").asText();
    }

    private JsonNode corpo(MvcResult res) throws Exception {
        return json.readTree(res.getResponse().getContentAsString());
    }

    private void assertErro(MvcResult res, String codigo) throws Exception {
        assertThat(res.getResponse().getStatus()).isEqualTo(422);
        assertThat(corpo(res).path("codigo").asText()).isEqualTo(codigo);
    }
}
