# 🌐 BiT App — Ecossistema Inteligente de Desenvolvimento Humano e Profissional

<p align="center">
  <strong>Conectando pessoas, oportunidades e bem-estar através da tecnologia.</strong>
</p>

<p align="center">
  Desenvolvido durante o Hackathon App BiT (Black in Tech) — Wongola EdTech<br/>
  Parceiros: Oracle Next Education (ONE) e No Country • Equipe 68
</p>

<p align="center">
  <a href="https://github.com/No-Country-simulation/S06-26-AB-EQUIPE-68/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/No-Country-simulation/S06-26-AB-EQUIPE-68/actions/workflows/ci.yml/badge.svg"/></a>
</p>

<p align="center">
  🔗 <strong>Demonstração ao vivo:</strong> <a href="https://appbit.andreteixeira.dev.br">appbit.andreteixeira.dev.br</a> (principal)<br/>
  🔗 <strong>Endereço alternativo:</strong> <a href="https://s06-26-appbit-demo.onrender.com">s06-26-appbit-demo.onrender.com</a> (o mesmo serviço)<br/>
  <em>Crie sua conta em segundos pelo "Primeiro Acesso". A instância já vem povoada com vagas, cursos e perfis de exemplo.</em><br/>
  <em>É uma demonstração: as contas criadas são apagadas automaticamente 30 dias após o cadastro, e não se devem usar dados reais.</em><br/>
  <em>Hospedado no plano gratuito do Render: o primeiro acesso após inatividade pode levar cerca de 2 minutos para o serviço acordar.</em>
</p>

---

# 🔧 Depois do hackathon

A tag `fim-hackathon-2026-07-25` marca o estado entregue ao fim do hackathon (Demo Day + Fase 2). O que foi corrigido depois, por grupo e com o motivo:

**Segurança e dados pessoais** — a revisão técnica mostrou que o servidor confiava no `usuarioId` enviado pelo navegador e que saúde mental, assessments, mentorias e a lista de usuários estavam abertos, sem login.

* `GET /api/usuarios` foi removida: devolvia nome, e-mail, cidade e WhatsApp de todos os cadastros, e nenhuma tela a usava.
* Saúde, assessment, mentorias, sugestões, rede, match de vagas, orientação e rota passaram a exigir login. O usuário vem do token; um `usuarioId` de outra pessoa responde 403 e, sem token, 401. Catálogo (vagas, cursos, roadmaps, lazer, mentores) e estáticos seguem públicos.
* `JWT_SECRET` não tem mais valor padrão (a aplicação não sobe sem ele); o CORS ficou numa só configuração, com origens vindas de `APP_CORS_ALLOWED_ORIGINS` e sem curinga; o console H2 vem desligado e fora das rotas públicas; o `X-Frame-Options` voltou.
* Texto digitado pelo usuário e texto devolvido pelos agentes (n8n/Gemini) passam por escape antes de ir para HTML; o log do n8n não registra mais o relato do check-in; o service worker deixou de guardar respostas de `/api/`.

**CVV** — o painel só aparecia depois da resposta do backend, que espera o n8n e o Gemini: a decisão sempre foi determinística, mas a entrega dependia dessa espera.

* Com nota 1 ou 3 o painel do CVV aparece na hora, calculado no navegador com os mesmos limites do backend, antes e independente da resposta. A resposta só atualiza a mensagem de acolhimento e a tendência da semana.
* Falha, timeout ou sessão vencida não tiram o painel da tela; o modal da nota 1 já traz o 188; fechar o Bit não descarta o painel.
* A chamada do frontend à API é abortada por tempo (hoje: check-in 20 s, avaliação 35 s, o resto 15 s). A regra de derivação no backend não mudou.

**Integração com o n8n** — o workflow respondia com uma lista e o backend esperava outro formato, então descartava a resposta do agente e caía no Gemini direto.

* Contrato alinhado (`{mensagem, acaoSugerida}` no acolhimento), com exemplos em `backend/src/test/resources/contracts/n8n/` e testes de contrato.
* Webhook com autenticação por cabeçalho (`X-Webhook-Token`, enviado se `N8N_WEBHOOK_TOKEN` existir); URL do app lida da variável `BITAPP_BASE_URL` do n8n; tempos por tipo de chamada (check-in 1 s + 5 s, avaliação 1 s + 23 s) e 1 tentativa por padrão; URL do n8n vazia pula o n8n: o acolhimento do check-in vai direto ao Gemini (ou às respostas locais, sem `GEMINI_API_KEY`), e a avaliação de carreira é montada pelo próprio backend, sem IA.
* O teste ponta a ponta contra o n8n real foi feito depois, em 19/10/2026, numa instância auto-hospedada na Oracle Cloud Infrastructure (OCI) (veja [n8n auto-hospedado](#n8n-auto-hospedado)).

**PWA e mapa**

* `icon-192.png` e `icon-512.png` agora respondem sem token, que é o que o manifest precisa para o app ser instalável.
* O botão de rota do mapa chamava uma variável que não existia no módulo e sempre caía no Google Maps. Agora passa por `POST /api/rota` com o token; sem login ou sem `ORS_API_KEY`, abre o Google Maps.

**Ajustes depois do teste em produção** — o teste da demonstração no Render, em 16/10, mostrou dois defeitos de tela e um de configuração.

* **Cartão do CVV recolhível.** O cartão que guarda o painel depois que o Bit é fechado não tinha como ser recolhido e, no celular, ocupava até 70% da altura da tela. Agora ele pode ser recolhido numa pílula no canto inferior direito, com "Ligar 188" sempre à mão e um botão para abrir de novo. Continua nascendo aberto, e o estado não é guardado: recarregar a página limpa o cartão.
* **Painel da semana sem contradição.** Com humor bom no dia e a semana pesada, o título "Essa semana parece pesada" aparecia na mesma caixa da mensagem e da sugestão do dia, e o texto se contradizia. Agora a caixa da semana, com os botões do CVV, vem primeiro; a mensagem e a sugestão do dia vêm depois, sob "Sobre hoje", e a sugestão do nível mais positivo fala de hoje, não da semana. Vale para o Bit e para a página Saúde Mental. A regra do CVV no backend não mudou.
* **Modelo padrão do Gemini.** O padrão passou a ser `gemini-3.5-flash-lite`: o modelo anterior responde 404 para projetos novos do Google, e quem clonasse o projeto com uma chave nova caía nesse erro (em produção já estava contornado pela variável `GEMINI_MODEL`). O workflow do n8n de produção usa o mesmo modelo; o workflow original do hackathon (`n8n/bitapp-agent-workflow.json`) ficou como estava.

**Persistência e demonstração (rodada 2)** — a demonstração rodava em H2 em memória: todo deploy apagava tudo e o seed recriava o cenário. Para ter banco persistente sem acumular o que cada visitante faz:

* **Reset das contas do cenário a cada boot** (`DEMO_SEED=true`). O seed antigo pulava tudo se a conta já existisse; com banco persistente, as 6 contas de demonstração acumulariam o que cada visitante fizesse. Agora o boot apaga check-ins, avaliações, mentorias, inscrições, candidaturas e sessões delas, devolve o perfil e a senha de demonstração, replanta os check-ins de D-5 a D-1 e garante a vaga-âncora sem duplicar, tudo numa transação. Os catálogos (vagas, cursos, mentores e antenas) já pulavam quando havia dados e não duplicam.
* **Visitantes apagados depois de 30 dias** (`DEMO_RETENCAO_DIAS`, só com `DEMO_SEED=true`), com tudo o que é deles. A demonstração é pública e o banco do plano gratuito é pequeno; o prazo também limita por quanto tempo dados digitados por visitantes ficam guardados. O cadastro avisa, em português e espanhol, que é uma demonstração, que a conta é apagada e que não se devem usar dados reais.
* **Pool de conexões que deixa o Neon dormir.** O banco do plano gratuito dorme depois de 5 minutos sem conexão e conta as horas acordado; um pool que guarda conexões ociosas nunca o deixaria dormir. O padrão passou a ser nenhuma conexão ociosa, fechamento em 1 minuto e máximo de 5 (variáveis `DB_POOL_*`).
* **Testes contra PostgreSQL real** (Testcontainers, imagem `postgres:16`, a mesma do `docker-compose.yml`) no `mvn test` e no CI. A suíte só em H2 deixou passar um defeito que só existia em Postgres (o `@Lob` em texto longo); agora o esquema, a gravação e leitura depois de reabrir o contexto, o reset e a retenção rodam no banco de produção. Sem Docker esses testes falham, não são pulados.

**CVV e consentimento (rodada 2)** — quem estava mal de verdade e não queria apoio naquele momento não conseguia registrar o check-in, e a tendência da semana deixava de ver justamente os dias mais pesados.

* **"Não quero apoio agora"** no modal da nota 1, ao lado de "Sim, quero apoio" e "Cliquei sem querer". Grava o check-in normalmente e mostra o acolhimento com uma linha discreta do 188, sem painel do CVV e sem cartão fixo depois. A recusa vale só para aquele check-in e nada fica guardado no navegador. "Cliquei sem querer", Esc, clique fora e o novo botão ✕ (no celular não há Esc) não gravam nada. O backend segue classificando a nota 1 do mesmo jeito.
* **A caixa da semana diz de onde vem o alerta** ("pelos seus check-ins dos últimos dias"), porque quem escreveu "semana boa" via "Essa semana parece pesada" enquanto a resposta gerada pelo Gemini dizia que a semana ia bem: as duas fontes discordavam sem explicação. Os prompts do Gemini (saúde mental e sugestões) e o do n8n agora mandam falar de como a pessoa está hoje, sem afirmar como foi a semana dela.
* **Posição do modal do Bit.** Quando a resposta traz o CVV, o modal trava o topo antes de o formulário sair, para as sugestões que chegam depois não subirem o botão "Ligar 188" sob o dedo de quem está em crise. Ao fechar o Bit com o painel indo para o cartão fixo, o foco vai para o botão Recolher, em vez de cair no `body`.

**Tempos de espera e erros (rodada 2)**

* **Tempos por tipo de chamada.** Um limite só (15 s) não servia ao check-in com o n8n de volta. O check-in gasta no pior caso cerca de 12 s no backend (n8n e, se falhar, Gemini, sem nova tentativa) e o frontend espera 20 s; a avaliação espera até 24 s no n8n e o frontend 35 s; o resto segue 15 s. O `GeminiClient` lia `GEMINI_TIMEOUT` e nunca o aplicava; agora aplica.
* **Erro inesperado devolve HTTP 500** com o mesmo corpo (`ERRO_INTERNO`). Antes devolvia 200 com `success: false`, o que escondia a falha de quem só olha o status. Erros do cliente que o Spring já classifica (JSON ilegível, método não aceito, rota inexistente) continuam 4xx.

**Limpezas (rodada 2)**

* Dashboard: os dois grids que faltavam começam em uma coluna no celular, como a lista de cursos (sem isso a coluna única tinha a largura do maior filho e estourava a tela).
* O `pinData` do workflow v2 do n8n foi esvaziado: guardava dados de uma execução de teste, com um endereço IP.
* `scripts/deploy-full.ps1` foi removido: sobrescrevia o `Dockerfile` e o `docker-compose.yml` a partir de modelos fixos.
* O comentário do `backend/.env.example` dizia que chaves do Gemini que começam com "AQ." não funcionam; é o formato novo do AI Studio. O texto agora manda copiar a chave exatamente como é mostrada.
* O boot não imprime mais "Using generated security password": o usuário padrão do Spring não tinha por onde entrar (só há JWT) e a linha confundia quem lê o log.
* O envio de currículo usa nome e e-mail do usuário do token; os do corpo da requisição são ignorados.
* O OpenAPI lista os endereços da demonstração no lugar de um endereço antigo.
* **Integração contínua** (GitHub Actions, `.github/workflows/ci.yml`): roda `mvn test` em todo push e pull request, inclusive os testes com PostgreSQL real, e confere que eles não foram pulados. O selo no topo mostra o resultado.

**n8n auto-hospedado (rodada 2.1)** — o período de teste do n8n Cloud acabou e o workflow do repositório não funcionava com o modelo atual do Gemini.

* **n8n auto-hospedado no lugar do n8n Cloud**, porque o trial acabou. É uma instância própria do n8n Community 2.43.7, rodando numa VM Linux na Oracle Cloud Infrastructure (OCI), com versão fixa, só `/webhook/*` público e o editor por túnel SSH (instalação em [n8n auto-hospedado](#n8n-auto-hospedado)).
* **Workflow sem `thinkingConfig`**, porque o `gemini-3.5-flash-lite` o recusa (o `thinkingBudget` é da família 2.5; a família 3 controla o raciocínio por `thinkingLevel`): o `thinkingConfig: { thinkingBudget: 0 }` dos nós "Gemini Acolhimento" e "Gemini Carreira" fazia o Google responder 400 `INVALID_ARGUMENT`. A credencial do Gemini nos dois nós passou a se chamar "Gemini API Key (n8n)", para a importação já mostrar qual criar.
* **Log de falha do n8n numa linha**, porque uma página de erro em HTML (a 404 do serviço antigo, por exemplo) despejava cerca de 6 KB por chamada no log. Agora o aviso traz o status e o corpo cortado em 200 caracteres; mensagens curtas, como `403 Forbidden: "Authorization data is wrong!"`, continuam inteiras, porque são elas que mostram um token errado.
* **Teste ponta a ponta feito** contra o n8n real, em 19/10/2026: check-in em 1,8 s e avaliação de carreira em 8,0 s.

**Fuso da aplicação, rota do mapa e resposta 405 (dezembro de 2026)**

* **Fuso da aplicação.** O servidor rodava em UTC, e o dia de cada check-in virava três horas antes do de Brasília: um check-in feito depois das 21h contava para o dia seguinte. Como a tendência da semana conta dias distintos, dois dias ruins podiam virar um e o alerta atrasava; as telas de histórico mostravam a data do dia seguinte. Agora a aplicação fixa o fuso padrão da JVM ao subir (`APP_FUSO_HORARIO`, padrão `America/Sao_Paulo`), antes de qualquer bean ser criado, e não sobe se o valor não for um fuso válido. As regras de dia continuam as mesmas; muda o fuso em que elas contam. Os check-ins gravados antes da mudança ficam em UTC e não são convertidos: nos sete dias seguintes, os noturnos antigos ainda são lidos no dia seguinte ao real.
* **Limites do CVV iguais no navegador e no backend.** O painel do CVV aparece na hora, calculado no navegador (`frontend/js/saude-shared.js`) com as notas-teto copiadas de `SaudeMentalService`, e nada conferia que os dois lados continuavam iguais. Um teste do backend lê os dois números do arquivo do frontend e falha se divergirem. A regra do CVV não mudou.
* **Rota do mapa (`POST /api/rota`).** A chamada ao OpenRouteService não tinha tempo limite, então um serviço travado prendia a requisição no servidor; o log gravava a origem (a localização do usuário) e a mensagem da exceção, que traz o corpo da resposta e costuma repetir as coordenadas; a chave em branco fazia a chamada sem chave; e um ponto com um número só, ou fora do globo, seguia para o serviço externo e voltava como 503. Agora há tempos de conexão e de leitura (`ORS_CONNECT_TIMEOUT`, 1000 ms, e `ORS_TIMEOUT`, 8000 ms, que somados ficam abaixo dos 15 s que o frontend espera); o log não leva coordenadas, mensagem nem corpo, só o tipo da exceção e o código HTTP; a chave ausente ou em branco responde 503 sem chamar o serviço; e o ponto que não tenha exatamente dois números, ou tenha longitude fora de -180 a 180 ou latitude fora de -90 a 90, responde 400 sem chamada externa, mesmo sem chave configurada.
* **Cabeçalho `Allow` no 405.** O tratador de erros devolvia o código certo para os erros do cliente que o Spring já classifica, mas montava a resposta sem os cabeçalhos da exceção, e o 405 saía sem dizer quais métodos a rota aceita. Agora os cabeçalhos da exceção são repassados (o `Allow` do 405 traz os métodos aceitos); o corpo não mudou.

**Login com Google, privacidade e mentoria (dezembro de 2026)**

* **Entrar com Google** nas telas de login e cadastro. O navegador envia o ID token do Google para `POST /api/auth/google`, e o backend confere assinatura, emissor, validade, destinatário (o Client ID) e se o e-mail é verificado, sem Client Secret. A resposta é a mesma do login com senha. No primeiro acesso, sem área e nível, a pessoa vai para "Meu Perfil".
* **Conta com senha que entra pelo Google vira conta Google.** O cadastro não confirma e-mail, então quem criou a conta pode não ser o dono do endereço: a senha é apagada, as sessões anteriores são encerradas e o perfil e o histórico são mantidos.
* **E-mail sem diferença de grafia.** `Ana@...` e `ana@...` viravam duas contas. Agora o e-mail é gravado e buscado sem espaços nas bordas e em minúsculas. Contas gravadas com maiúsculas antes da mudança não são convertidas: vale conferir o banco antes do deploy.
* **Migrações com Flyway, só no PostgreSQL.** O `ddl-auto=update` não remove um `NOT NULL` existente, e a conta do Google não tem senha. A V1 libera `password_hash` e cria `provider`; a V2 libera e esvazia `link_sala`. O Hibernate continua criando o restante do esquema.
* **Política de privacidade** (`privacidade.html`, em português e espanhol), ligada no rodapé das páginas. O aviso do cadastro passou a pedir que não se insiram dados sensíveis.
* **Link fixo da sala de mentoria removido** do código, do banco (PostgreSQL) e da API. A tela informa que o link é enviado após a confirmação da mentoria; esse envio é manual.

**Organização e documentação** — contrato OpenAPI com a coluna de acesso corrigida e o termo "RAG" trocado por "consulta à base curada", já que roadmaps e catálogo são consultas diretas, sem busca por similaridade.

---

# 📖 Sobre o Projeto

O **BiT App** é uma plataforma digital desenvolvida para promover inclusão, desenvolvimento profissional e qualidade de vida através de uma abordagem integrada e inteligente.

Diferente das plataformas tradicionais focadas apenas em empregabilidade, o BiT App atua como um **ecossistema 360°**, conectando:

✅ Formação Profissional

✅ Orientação de Carreira

✅ Empregabilidade

✅ Saúde Mental

✅ Infraestrutura Tecnológica Regional

✅ Inteligência Artificial (Google Gemini, orquestrada via n8n)

Nosso objetivo é reduzir barreiras de acesso ao mercado de trabalho, oferecendo recomendações personalizadas, suporte emocional preventivo e acesso inteligente a oportunidades compatíveis com o perfil de cada usuário.

---

# 🎯 Problema

Milhões de pessoas enfrentam desafios simultâneos ao buscar crescimento profissional:

* Falta de orientação de carreira;
* Dificuldade para identificar lacunas técnicas;
* Escassez de oportunidades compatíveis;
* Problemas emocionais causados por pressão profissional;
* Limitações de infraestrutura digital em determinadas regiões.

Atualmente essas soluções encontram-se fragmentadas em diversas plataformas.

O **BiT App unifica toda essa jornada em um único ambiente inteligente.**

---

# 💡 Nossa Solução

O BiT App utiliza Inteligência Artificial, análise geográfica e dados reais de infraestrutura de rede para criar uma experiência personalizada de desenvolvimento humano e profissional.

## Fluxo Principal

```mermaid
flowchart TD

A[Cadastro do Usuário] --> B[Mapeamento de Perfil]

B --> C[Análise por IA — Gemini via n8n]

C --> D[Identificação de Competências e Lacunas]

D --> E[Recomendação de Cursos e Trilhas]

E --> F[Match Inteligente de Vagas]

F --> G[Check-in Diário de Bem-Estar]

G --> H[Evolução Contínua]
```

---

# 🚀 Funcionalidades

## 🧠 Orientação de Carreira com IA

O sistema analisa hard skills, soft skills, experiências e objetivos do usuário, gerando mapeamento de lacunas técnicas, recomendações de estudo e plano de desenvolvimento personalizado. A análise é feita pelo agente de orientação (Gemini via n8n), enriquecida em tempo real com o catálogo de cursos da própria plataforma, consultado direto na API (sem busca por similaridade).

### Endpoint

```http
POST /api/assessment
Authorization: Bearer <token>
Content-Type: application/json

{
  "nome": "João Silva",
  "idade": 25,
  "escolaridade": "Superior incompleto",
  "experiencia": "1 ano de estágio",
  "hardSkills": ["Java", "Spring Boot", "SQL"],
  "softSkills": ["Comunicação", "Trabalho em equipe"],
  "tecnologias": ["VS Code", "Git", "Docker"],
  "area": "Java",
  "tipo": "assessment",
  "idioma": "pt"
}
```

### Resposta

```json
{
  "success": true,
  "data": {
    "compatibilidade": 72,
    "nivel": "Júnior Pleno",
    "pontosFortes": ["Java", "Spring Boot"],
    "gaps": ["Docker", "AWS"],
    "planoDesenvolvimento": ["Estudar containerização", "Certificações cloud"]
  }
}
```

---

## 💼 Match Inteligente de Oportunidades

O BiT App conecta usuários a vagas compatíveis com seu perfil por **correspondência de competências**: um tokenizador dedicado compara as skills do usuário com os requisitos de cada vaga (tratando variações como termos entre parênteses, separadores "/", "e", "ou") e calcula o percentual de compatibilidade — individual (`/api/vagas/{id}/match`) ou em lote para todas as vagas (`/api/vagas/match-lote`).

---

## ❤️ Saúde Mental com protocolo CVV

A plataforma acompanha o bem-estar do usuário com **check-ins diários por nota** (escala ordinal: 9, 7, 5, 3, 1), acolhimento humanizado gerado pelo agente de saúde mental (Gemini via n8n; com o n8n desligado ou fora do ar, pelo Gemini direto ou por mensagens locais) e encaminhamento aos canais oficiais de apoio — **CVV, Disque 188** — presente em todas as páginas da aplicação.

### 🛡️ Invariante de segurança

**A decisão de encaminhar ao CVV é 100% determinística e acontece exclusivamente no backend Java — a IA nunca participa dessa decisão.** As regras são código auditável:

* As duas notas mais baixas da escala (1 e 3) disparam a derivação. Na interface o painel do CVV aparece na hora, calculado no navegador pela nota, sem esperar a resposta do servidor;
* O sistema agrega a **pior nota de cada dia** e monitora a **tendência da semana**: se, entre os até 5 dias mais recentes com check-in com nota, dentro dos últimos 7 dias corridos, 3 ou mais tiveram pior nota ≤ 3, a resposta traz `tendenciaSemana=true` e a interface exibe o painel com o CVV;
* A IA atua apenas na camada de linguagem (mensagem de acolhimento e leitura emocional), nunca na regra. Se a IA falhar rápido, a resposta sai com a derivação e um texto local; se ficar lenta, só a mensagem de acolhimento demora (o painel do CVV já está na tela).

### Endpoints

```http
POST /api/saude
Authorization: Bearer <token>
Content-Type: application/json

{
  "nota": 9,
  "contexto": "Consegui terminar meu projeto hoje",
  "idioma": "pt"
}
```

### Resposta

```json
{
  "success": true,
  "data": {
    "mensagem": "Que ótimo saber que o dia rendeu! Comemorar as conquistas também faz parte da jornada.",
    "acaoSugerida": "Anote o que funcionou hoje para repetir amanhã.",
    "derivarCvv": false,
    "nota": 9,
    "alerta": "ESTAVEL",
    "nivelDerivacao": null,
    "leituraEmocional": "Dia produtivo e ânimo elevado.",
    "tendenciaSemana": false
  }
}
```

Quando há sinal de risco, `nivelDerivacao` é preenchido pelo backend e `derivarCvv` passa a `true`, acionando o fluxo de apoio. O histórico de check-ins do próprio usuário fica disponível em `GET /api/saude/historico`. As rotas de dados pessoais exigem o token no cabeçalho `Authorization`; o `usuarioId` é opcional e, se enviado, precisa ser o do dono do token (veja a tabela de endpoints).

---

## 📡 Infraestrutura Regional com Dados Reais

O sistema ingere o **dataset Vísent** — medições reais de antenas homologadas pela ANATEL na região de Florianópolis (132 antenas, milhares de registros de tráfego por período) — e permite consultar a qualidade de conectividade na região do usuário via `GET /api/network-status/{usuarioId}`. Esses dados contextualizam a distribuição de oportunidades e as estratégias de inclusão digital.

---

## 🗺️ Mapa de Lazer e Bem-Estar

Mapa interativo (Leaflet) com pontos reais de lazer em Florianópolis, geolocalização do usuário e **cálculo de rota** até o destino escolhido (roteamento via OpenRouteService, chamado pelo backend em `POST /api/rota` — exige login e a chave `ORS_API_KEY` nunca vai ao navegador; sem login ou sem a chave configurada, o botão abre o trajeto no Google Maps).

---

## 🎓 Cursos com Geolocalização

Catálogo de cursos com filtros por região, gratuidade e instituições beneficentes, incluindo 7 unidades **presenciais de Florianópolis com endereço e link oficial**. A tela de cursos lista e filtra o catálogo e abre o detalhe de cada curso, com o botão "Acessar o programa" para o link oficial quando o curso tem um. A inscrição pela plataforma existe na API (`POST /api/cursos/inscrever`), mas a tela de cursos ainda não a chama.

---

## 🌎 Internacionalização (PT/ES)

Interface e respostas dos agentes de IA em **português e espanhol**. A preferência é definida no cadastro, aplicada no login e enviada aos agentes pelo campo `idioma`.

---

## 🛡️ Motor Inteligente de Contingência

Caso o n8n ou o Gemini estejam indisponíveis, o backend gera respostas localmente:

```text
IA indisponível (n8n / Gemini)
          ↓
Fallback local (OrientacaoService / SaudeMentalService)
          ↓
Experiência preservada — a regra do CVV é local e
determinística: a IA só escreve a mensagem
```
Limitações conhecidas: ver a seção [Limitações Conhecidas](#limitações-conhecidas).

---

## 🎬 Modo Demonstração

Com a variável `DEMO_SEED=true`, a aplicação sobe povoada com 6 perfis realistas, check-ins históricos e uma vaga-âncora com compatibilidade 100% — ideal para avaliação sem depender de cadastro manual. Por padrão (`false`), nada é semeado além dos catálogos.

A cada boot com `DEMO_SEED=true` (e o Render refaz o deploy todo dia às 00:05 de Brasília, então isso acontece pelo menos uma vez por dia):

* as 6 contas do cenário voltam ao estado original: o que cada visitante fez nelas (check-ins, avaliações, mentorias, inscrições, candidaturas e sessões) é apagado, o perfil e a senha de demonstração são restaurados e os check-ins de D-5 a D-1 são replantados, tudo numa transação; a vaga-âncora não é duplicada;
* as contas de visitantes (as que não são do cenário) criadas há mais de `DEMO_RETENCAO_DIAS` dias (padrão 30) são apagadas, com tudo o que é delas. O log diz quantas, nunca quais.

O cadastro avisa que a conta será apagada em 30 dias; se mudar `DEMO_RETENCAO_DIAS`, ajuste também o texto `cadastro.avisoDemoTexto` em `frontend/js/i18n.js` (um teste confere que o número do texto bate com o padrão do backend).

---

# 🧩 Fase 2 — Novas Entregas

Sprint concluída com 4 requisitos em produção, complementando as funcionalidades da Fase 1 acima.

## 🗄️ Persistência: PostgreSQL no Neon

Em produção a aplicação roda sobre **PostgreSQL no Neon** (plano gratuito), apontado pelas variáveis `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`; o formato da URL e o motivo do pool sem conexões ociosas estão em [Variáveis de ambiente](#variáveis-de-ambiente-principais). O **H2 em memória é o padrão local** e a base da maior parte da suíte de testes: sem `DB_URL`, nada muda para quem só quer rodar o projeto na própria máquina. Para desenvolvimento local com Postgres, o repositório inclui um serviço `postgres` (imagem `postgres:16`) no `docker-compose.yml`.

O plano gratuito do Neon tem 100 horas de computação por mês e a computação dorme depois de 5 minutos sem conexão; por isso o primeiro acesso depois de um tempo parado é mais lento.

Com banco persistente e `DEMO_SEED=true`, a cada boot a aplicação **restaura as 6 contas do cenário de demonstração** ao estado original e **apaga os visitantes com mais de 30 dias** (`DEMO_RETENCAO_DIAS`); veja [Modo Demonstração](#-modo-demonstração). O esquema é criado pelo Hibernate (`ddl-auto=update`), e o Flyway aplica as alterações que ele não faz.

## 📈 Histórico de Orientações — "Minha Trilha"

Cada avaliação profissional (`POST /api/assessment`) passa a ficar registrada, permitindo ao usuário acompanhar sua evolução ao longo do tempo na nova página **Minha Trilha**: compatibilidade, nível e gaps identificados em cada rodada, lado a lado.

```http
GET /api/assessment/historico
```

## 🧑‍🏫 Sistema de Mentorias

Usuários podem solicitar mentoria com um dos **4 mentores voluntários da equipe**. Cada solicitação segue um fluxo de status simples — `aguardando` → `confirmada` → `concluída` — e o atendimento é por **Google Meet**: o link da sala não fica no sistema, é enviado após a confirmação da mentoria (envio manual).

```http
POST  /api/mentorias
GET   /api/mentorias/historico
PATCH /api/mentorias/{id}/status     # só o autor da solicitação
```

## 🧭 Roadmaps Curados + PWA Instalável

O agente de orientação de carreira passou a consultar, além do catálogo de cursos, uma **base de trilhas curadas por área** (`base_conhecimento.json`, 10 áreas — Java, Web, Dados, Mobile, DevOps, Cibersegurança, IA, Games, UI/UX, Infraestrutura) via `GET /api/roadmaps/{area}`, enriquecendo o plano de desenvolvimento gerado pela IA com os fundamentos e frameworks esperados para a área de interesse do usuário. Em paralelo, o App BiT ganhou **manifest + service worker** (estratégia network-first) e passou a ser **instalável como PWA** em dispositivos móveis e desktop.

### Endpoints novos da Fase 2

| Método | Endpoint | Descrição |
| --- | --- | --- |
| GET | `/api/assessment/historico` | Histórico de avaliações do usuário |
| GET | `/api/mentores` | Listar mentores voluntários disponíveis |
| POST | `/api/mentorias` | Solicitar mentoria |
| GET | `/api/mentorias/historico` | Histórico de mentorias do usuário |
| PATCH | `/api/mentorias/{id}/status` | Atualizar status da mentoria |
| GET | `/api/roadmaps/{area}` | Roadmap curado por área (consulta à base curada, usada pelo agente de carreira) |

---

# 🏗️ Arquitetura da Solução

```mermaid
graph TD

UI[Frontend — HTML/JS/Tailwind/Leaflet<br/>servido pelo próprio backend]

API[Spring Boot API — porta 8080]

DB[(H2 em memória — padrão local<br/>PostgreSQL no Neon em produção, via ambiente)]

N8N[n8n auto-hospedado na OCI — roteamento determinístico]

AI[Google Gemini]

CAT[Catálogo de cursos e roadmaps — consulta direta à API]

VISENT[Dataset Vísent — ANATEL/Florianópolis]

UI -->|HTTP| API
API --> DB
API -->|Webhook| N8N
N8N -->|Switch por 'tipo'| AI
N8N --> CAT
API -->|GeminiClient direto| AI
API --> VISENT
```

## Fluxo de Dados da IA

```text
Frontend
   │  POST /api/assessment  ou  POST /api/saude
   v
Backend Spring Boot (8080)
   │  deriva segurança do CVV localmente (determinístico)
   │  envia payload estruturado (hardSkills, humor, contexto, tipo, idioma)
   v
n8n (Community, auto-hospedado na Oracle Cloud Infrastructure — OCI) — Switch determinístico pelo campo "tipo"
   ├── agente de orientação  → Gemini (+ consulta ao catálogo de cursos e aos roadmaps)
   └── agente de saúde mental → Gemini (linguagem de acolhimento)
   v
Backend valida, persiste e responde ao Frontend
(se qualquer etapa de IA falhar → fallback local)
```

## Estrutura do Repositório

```text
/backend    → API Spring Boot (Java 21) + recursos e dados
/frontend   → páginas HTML/JS servidas pelo backend no build
/docs       → contrato OpenAPI 3 da API (openapi.yaml) e plano de testes (qa/)
/n8n        → export do workflow de produção dos agentes de IA
```

---

# 🛠️ Stack Tecnológica

## Backend

* Java 21 LTS
* Spring Boot 3.3.4
* Spring Data JPA + Hibernate
* Spring Security + JWT
* Maven

## Banco de Dados

* **H2 em memória (padrão local)** — decisão deliberada para o hackathon: zero infraestrutura, sobe em qualquer máquina. Os dados são reiniciados a cada restart; o Modo Demonstração repovoa tudo automaticamente. É a base da maior parte da suíte de testes automatizados.
* **PostgreSQL no Neon (produção)** — persistência real, configurada pelas variáveis de ambiente `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`. O esquema é criado pelo Hibernate (`ddl-auto=update`), e o Flyway aplica as alterações que ele não faz (`db/migration/postgresql`). Parte da suíte roda contra um PostgreSQL 16 real (Testcontainers). MySQL também é suportado pelo mesmo mecanismo.

## Inteligência Artificial

* Google Gemini (modelo configurável por `GEMINI_MODEL` na integração direta do Java; no workflow de produção do n8n (`n8n/bitapp-workflow-v2-producao.json`), o modelo fica na URL dos nós "Gemini Acolhimento" e "Gemini Carreira")
* n8n (Community, auto-hospedado em Docker numa VM Linux na Oracle Cloud Infrastructure — OCI) como orquestrador dos agentes (roteamento determinístico + consulta ao catálogo); veja [n8n auto-hospedado](#n8n-auto-hospedado)
* Integração direta Java → Gemini (`GeminiClient`) para orientação e sugestões

## Frontend

* HTML5 + Tailwind CSS + JavaScript (Vanilla)
* Leaflet (mapas) + OpenRouteService (rotas)
* i18n PT/ES

## Infraestrutura

* Docker (multi-stage: build Maven + runtime JRE 21)
* Deploy unificado: o Spring Boot serve o frontend — uma única porta (8080), um único serviço
* **Render** (PaaS) — hospeda o backend/frontend em container Docker
* **Neon** — PostgreSQL 16 Serverless para a persistência de produção (veja a seção "Persistência: PostgreSQL no Neon", abaixo)
* **Oracle Cloud Infrastructure (OCI)** — VM Linux (Compute Instance) hospedando o n8n auto-hospedado (veja [n8n auto-hospedado](#n8n-auto-hospedado))

---

# ⚙️ Como Executar

## Pré-requisitos

* Java 21 e Maven (caminho principal), ou Docker (caminho alternativo)
* Opcional: chave da API do Google Gemini (gratuita) para IA ao vivo — **sem ela o sistema sobe normalmente em modo contingência**, com respostas locais

## Clone o repositório

```bash
git clone https://github.com/No-Country-simulation/S06-26-AB-EQUIPE-68.git
cd S06-26-AB-EQUIPE-68
```

## Caminho 1 — Maven (recomendado)

```bash
export JWT_SECRET="$(openssl rand -base64 48)"   # obrigatório: sem ele a aplicação não sobe
cd backend
mvn spring-boot:run
```

Pronto: aplicação completa em `http://localhost:8080` (frontend incluído), com H2 em memória e contingência local. `JWT_SECRET` é obrigatório e precisa ter pelo menos 32 bytes; não há valor padrão. Para habilitar recursos, exporte variáveis antes de rodar:

```bash
export GEMINI_API_KEY=sua_chave_gemini      # IA direta (orientação/sugestões)
export N8N_ASSESSMENT_URL=https://SEU-N8N/webhook/bit/agent
export N8N_MENTAL_HEALTH_URL=https://SEU-N8N/webhook/bit/agent
export N8N_WEBHOOK_TOKEN=valor_da_credencial # se o webhook do n8n exigir o cabeçalho X-Webhook-Token
export DEMO_SEED=true                        # povoar dados de demonstração
```

## Caminho 2 — Docker

```bash
docker build -t bitapp .
docker run -p 8080:8080 -e JWT_SECRET="$(openssl rand -base64 48)" -e GEMINI_API_KEY=sua_chave_gemini -e DEMO_SEED=true bitapp
```

## Variáveis de ambiente principais

| Variável | Padrão | Função |
| --- | --- | --- |
| `JWT_SECRET` | *(sem padrão)* | **Obrigatória.** Segredo de assinatura dos tokens, com no mínimo 32 bytes; a aplicação não sobe sem ele. Gere com `openssl rand -base64 48` |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:8080` | Origens autorizadas a chamar a API pelo navegador, separadas por vírgula, sem curinga. **Obrigatória em produção atrás de proxy TLS (Render)**: o servidor vê a requisição como `http` e o navegador manda `Origin: https://…`, que o Spring trata como outra origem; sem a URL pública do app aqui, os POST do navegador (inclusive o login) recebem 403 "Invalid CORS request" |
| `APP_FUSO_HORARIO` | `America/Sao_Paulo` | Fuso horário da aplicação, fixado como padrão da JVM ao subir. Define o dia de cada check-in, a tendência da semana e o `timestamp` das respostas, para todos os usuários. Aceita qualquer identificador de fuso (`America/Sao_Paulo`, `UTC`); um valor que não seja um fuso válido impede a subida |
| `H2_CONSOLE_ENABLED` | `false` | Liga o console do H2; mesmo ligado, `/h2-console` exige token |
| `GOOGLE_OAUTH_CLIENT_ID` | *(vazio)* | Client ID OAuth do Google (público), exigido como destinatário do ID token. Vazio: `POST /api/auth/google` responde `GOOGLE_NAO_CONFIGURADO`. O mesmo valor está em `frontend/js/google-login.js`, e as origens do app precisam estar autorizadas no Google Cloud |
| `GEMINI_API_KEY` | *(vazio)* | Habilita a IA direta; vazio = modo contingência |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Modelo Gemini da integração direta (`GeminiClient`); nos workflows do n8n o modelo fica fixo na URL de cada nó |
| `GEMINI_CANDIDATE_COUNT` | `1` | Respostas candidatas pedidas ao Gemini em cada chamada da integração direta (`candidateCount`); o `GeminiClient` usa só a primeira |
| `N8N_ASSESSMENT_URL` | `http://localhost:5678/webhook/bit/agent` | Webhook do agente de orientação; **vazio desliga o n8n** e o backend monta a avaliação de carreira localmente, a partir das skills e tecnologias informadas, sem chamar o Gemini |
| `N8N_MENTAL_HEALTH_URL` | `http://localhost:5678/webhook/bit/agent` | Webhook do agente de saúde mental; vazio desliga o n8n |
| `N8N_WEBHOOK_TOKEN` | *(vazio)* | Valor do cabeçalho `X-Webhook-Token`; só é enviado se estiver definido |
| `N8N_CONNECT_TIMEOUT` | `1000` | Tempo (ms) para conectar ao n8n, em qualquer chamada |
| `N8N_CHECKIN_TIMEOUT` | `5000` | Tempo (ms) de leitura da resposta do n8n no **check-in** (agente de saúde mental) |
| `N8N_ASSESSMENT_TIMEOUT` | `23000` | Tempo (ms) de leitura da resposta do n8n na **avaliação de carreira** |
| `N8N_MAX_RETRIES` | `1` | Tentativas por chamada ao n8n (1 = sem nova tentativa; subir multiplica os tempos acima) |
| `GEMINI_CONNECT_TIMEOUT` | `1000` | Tempo (ms) para conectar ao Gemini |
| `GEMINI_CHECKIN_TIMEOUT` | `5000` | Tempo (ms) de leitura do Gemini quando ele responde no lugar do n8n no check-in |
| `GEMINI_TIMEOUT` | `10000` | Tempo (ms) de leitura do Gemini nas demais chamadas (sugestões, como resolver). Antes valia 30000, mas nunca era aplicado |
| `ORS_API_KEY` | *(não configurada)* | Chave do OpenRouteService para a rota no mapa; sem ela, ou com ela em branco, o backend responde 503 sem chamar o serviço e o botão abre o Google Maps |
| `ORS_CONNECT_TIMEOUT` | `1000` | Tempo (ms) para conectar ao OpenRouteService |
| `ORS_TIMEOUT` | `8000` | Tempo (ms) de leitura da resposta do OpenRouteService; estourado o tempo, a rota responde 503 e o botão abre o Google Maps |
| `DB_URL` | H2 em memória | URL JDBC do banco. Em produção, o PostgreSQL do Neon: `jdbc:postgresql://<host>/<banco>?sslmode=require` (veja "Banco de dados e pool de conexões", abaixo) |
| `DB_USERNAME` | `sa` | Usuário do banco (o padrão serve ao H2) |
| `DB_PASSWORD` | *(vazio)* | Senha do banco; segredo, só pelo ambiente |
| `DB_POOL_MAX_SIZE` | `5` | Máximo de conexões do pool (HikariCP) |
| `DB_POOL_MIN_IDLE` | `0` | Conexões ociosas mantidas abertas; `0` = nenhuma |
| `DB_POOL_IDLE_TIMEOUT_MS` | `60000` | Tempo (ms) até uma conexão ociosa ser fechada |
| `DEMO_SEED` | `false` | `true` = a cada boot, restaura as 6 contas do cenário de demonstração e apaga visitantes vencidos (veja `DEMO_RETENCAO_DIAS`) |
| `DEMO_RETENCAO_DIAS` | `30` | Só com `DEMO_SEED=true`: contas de visitantes (fora do cenário) com mais de tantos dias são apagadas no boot, com tudo o que é delas; menor que 1 desliga. O texto do aviso no cadastro cita 30 dias |
| `VISENT_ENABLED` | `true` | Ingestão do dataset Vísent na inicialização |

### Banco de dados e pool de conexões

Sem `DB_URL`, a aplicação usa H2 em memória: nada sobrevive a um reinício. Para persistir, aponte `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` para um PostgreSQL. No **Neon** (plano gratuito) a URL tem este formato, com o `host` e o nome do banco que o painel do Neon mostra:

```
DB_URL=jdbc:postgresql://<host>/<banco>?sslmode=require
```

O Neon só aceita conexão com TLS, por isso o `sslmode=require`. O painel do Neon costuma entregar uma string no formato `postgresql://usuario:senha@host/banco`; no Spring, use o formato JDBC acima e ponha o usuário e a senha em `DB_USERNAME` e `DB_PASSWORD`, sem repeti-los na URL.

**Por que o pool não guarda conexões ociosas.** A computação do Neon gratuito dorme depois de 5 minutos sem nenhuma conexão aberta, e o plano dá 100 horas de computação por mês. Um pool que mantém conexões abertas sem uso nunca deixaria o banco dormir, e as horas acabariam no meio do mês. Por isso o padrão é `DB_POOL_MIN_IDLE=0` (nenhuma conexão parada), `DB_POOL_IDLE_TIMEOUT_MS=60000` (o HikariCP fecha uma conexão ociosa em cerca de 1 minuto; a limpeza dele roda a cada 30 s) e `DB_POOL_MAX_SIZE=5`. O custo é que a primeira requisição depois de um tempo parado reabre a conexão e, se o banco dormiu, espera ele acordar.

As variáveis padrão do Spring `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` e `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE` também são lidas (há teste para isso) e **vencem** as `DB_POOL_*`, porque variável de ambiente tem precedência sobre o arquivo de configuração. Se existirem no ambiente, ou apague-as ou deixe-as com `5` e `0`.

No `docker-compose.yml` o frontend sai de um nginx em `http://localhost:3000` e chama o backend em `http://localhost:8080`, que é outra origem: defina `APP_CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:8080` e `JWT_SECRET` no `.env.production` do serviço `backend`.

Variáveis do **n8n** (não do backend): `BITAPP_BASE_URL`, a URL pública do app, lida pelos nós "Buscar Catálogo" e "Buscar Roadmap" do workflow, e `N8N_BLOCK_ENV_ACCESS_IN_NODE=false`, que deve ser definida no container do n8n 2.x: a documentação do n8n 2.0 diz que o acesso a variáveis de ambiente nos nós vem bloqueado por padrão. Testado na 2.43.7: com o valor `false`, `$env.BITAPP_BASE_URL` funciona nas expressões (a avaliação de carreira passou pelos nós "Buscar Catálogo" e "Buscar Roadmap", que dependem dela). O restante da instalação está em [n8n auto-hospedado](#n8n-auto-hospedado), logo abaixo.

### n8n auto-hospedado

O workflow roda numa instância própria do n8n Community, numa VM Linux na **Oracle Cloud Infrastructure (OCI)**, no lugar do serviço em nuvem usado antes, cujo período de teste acabou. O que segue é o que foi testado, na versão 2.43.7, em 19/10/2026.

**Como roda**

* Imagem oficial `docker.n8n.io/n8nio/n8n` com **versão fixa** (`2.43.7`). O n8n trocou a tag `latest` por `stable` e recomenda fixar a versão; fixar também faz com que nenhuma atualização entre sem ser escolhida.
* Volume nomeado para `/home/node/.n8n`, onde ficam workflows, credenciais e execuções. Sem o volume, recriar o container apaga tudo.
* O n8n escuta só em `127.0.0.1` (`N8N_LISTEN_ADDRESS`): a porta dele não fica exposta.
* Na frente dele, um proxy reverso com HTTPS deixa passar só `/webhook/*`; qualquer outro caminho responde 404. O equivalente em Caddy, com `n8n.SEU-DOMINIO` no lugar do domínio:

  ```
  n8n.SEU-DOMINIO {
      handle /webhook/* {
          reverse_proxy 127.0.0.1:5678
      }
      handle {
          respond 404
      }
  }
  ```

* O editor e o login não são públicos. Acesse-os por túnel SSH, `ssh -L 5678:localhost:5678 <usuario>@<servidor>`, e abra `http://localhost:5678` no navegador.
* No backend, aponte `N8N_ASSESSMENT_URL` e `N8N_MENTAL_HEALTH_URL` para `https://n8n.SEU-DOMINIO/webhook/bit/agent` e defina `N8N_WEBHOOK_TOKEN`.

**Subir o container**

```bash
docker run -d --name n8n --restart unless-stopped --network host --env-file /opt/n8n/n8n.env -v n8n_data:/home/node/.n8n docker.n8n.io/n8nio/n8n:2.43.7
```

* **`--network host`.** O n8n escuta só no `127.0.0.1` da própria máquina (`N8N_LISTEN_ADDRESS`), sem publicar porta pelo Docker. O proxy reverso alcança o n8n em `127.0.0.1:5678`, e o Docker não precisa mexer nas regras de encaminhamento do firewall da máquina. Com a rede padrão do Docker, o `127.0.0.1` seria o do container e o proxy não chegaria ao n8n.
* **`--env-file /opt/n8n/n8n.env`.** As variáveis da tabela abaixo ficam nesse arquivo, uma por linha, no formato `CHAVE=valor`, com permissão `600`.
* **`--restart unless-stopped`** sobe o container de novo depois de um reinício da máquina; **`-v n8n_data:/home/node/.n8n`** é o volume nomeado citado acima.

**Variáveis do container**

| Variável | Valor | Por quê |
| --- | --- | --- |
| `WEBHOOK_URL` | `https://n8n.SEU-DOMINIO/` | Atrás de um proxy o n8n não descobre sozinho o endereço público dos webhooks. |
| `N8N_LISTEN_ADDRESS` | `127.0.0.1` | O n8n só aceita conexões da própria máquina; o único caminho de fora é o proxy. |
| `N8N_PROXY_HOPS` | `1` | Há um proxy (o Caddy) na frente do n8n, e ele precisa confiar nos cabeçalhos `X-Forwarded-*` que o proxy envia. |
| `N8N_SECURE_COOKIE` | `false` | **Só porque** o editor é acessado por `http://localhost` dentro do túnel SSH, que já é criptografado. Com o editor público, o valor deve ser `true`. |
| `GENERIC_TIMEZONE` e `TZ` | `America/Sao_Paulo` | Fuso horário do n8n e do container: o de Brasília. |
| `BITAPP_BASE_URL` | URL pública do app | Lida pelos nós "Buscar Catálogo" e "Buscar Roadmap" para consultar a API do app. |
| `N8N_BLOCK_ENV_ACCESS_IN_NODE` | `false` | Libera o `$env` nas expressões: a documentação do n8n 2.0 diz que o acesso vem bloqueado por padrão. Testado na 2.43.7 com `false`. |
| `EXECUTIONS_DATA_SAVE_ON_SUCCESS` | `none` | **As execuções carregam o texto do check-in, que é dado de saúde mental**; as que dão certo não são guardadas. |
| `EXECUTIONS_DATA_SAVE_ON_ERROR` | `all` | Guarda as execuções com erro, para diagnosticar. Elas podem conter o texto do check-in (veja "Limitações Conhecidas"). |
| `EXECUTIONS_DATA_PRUNE` | `true` | Apaga as execuções antigas automaticamente. |
| `EXECUTIONS_DATA_MAX_AGE` | `168` | Idade máxima, em horas, das execuções guardadas: 7 dias. |
| `N8N_DIAGNOSTICS_ENABLED` | `false` | Desliga o envio de diagnósticos do n8n. |
| `N8N_PERSONALIZATION_ENABLED` | `false` | Desliga as perguntas de personalização do primeiro acesso. |

**Importar o workflow**

1. Importe `n8n/bitapp-workflow-v2-producao.json`.
2. Crie duas credenciais do tipo Header Auth:
   * **"BiT Webhook Token"**: Name `X-Webhook-Token`, valor igual ao `N8N_WEBHOOK_TOKEN` do backend.
   * **"Gemini API Key (n8n)"**: Name `x-goog-api-key`, valor a chave de um projeto próprio do AI Studio, com "Allowed HTTP Request Domains" restrito a `generativelanguage.googleapis.com`.
3. Ligue as credenciais aos três nós: "Webhook Entrada" (BiT Webhook Token), "Gemini Acolhimento" e "Gemini Carreira" (Gemini API Key).
4. Clique em **Publish**. No n8n 2.x, ele substitui o antigo "Activate".

A chave do Gemini do n8n é de um projeto separado da `GEMINI_API_KEY` do backend porque a cota gratuita do Gemini é por projeto (o n8n e o backend não disputam o mesmo limite) e porque as duas chaves podem ser trocadas de forma independente.

**Como conferir**

* `POST` no webhook **sem** o cabeçalho `X-Webhook-Token` responde `403`.
* `POST` **com** o cabeçalho e `{"tipo":"mental-health", ...}` responde `200` com `{mensagem, acaoSugerida}`:

  ```bash
  curl -i -X POST https://n8n.SEU-DOMINIO/webhook/bit/agent \
    -H 'Content-Type: application/json' \
    -H "X-Webhook-Token: $N8N_WEBHOOK_TOKEN" \
    -d '{"tipo":"mental-health","userId":1,"nota":3,"humor":"Triste","idioma":"pt","message":"Semana puxada, muita coisa para entregar."}'
  ```

* Tempos medidos em 19/10/2026, de ponta a ponta: check-in 1,8 s ("Acolhimento via Mental Health Agent (n8n)") e avaliação de carreira 8,0 s ("Assessment processado via N8N").

## Testes

```bash
cd backend
mvn test
```

Suíte com **311 execuções de teste** (contando os casos parametrizados), cobrindo, entre outros, as regras determinísticas de derivação ao CVV, o match de vagas, os serviços de domínio, a matriz de autorização por rota (sem token 401, token de outro usuário 403, dono 200), o contrato com o n8n, o JSON do workflow versionado, os tempos de espera e o reset e a retenção das contas de demonstração. Os testes não rodam no build Docker (`-DskipTests`).

**Docker é necessário para rodar a suíte inteira.** 16 testes sobem um PostgreSQL 16 real com Testcontainers (a mesma imagem do `docker-compose.yml`); sem Docker eles falham com uma mensagem clara, não são pulados em silêncio. O restante usa H2. No GitHub Actions o Docker já vem no runner, e a última etapa do CI confere que os testes com PostgreSQL rodaram.

---

# 📡 Endpoints da API

O contrato completo (OpenAPI 3) acompanha o repositório na pasta `docs/`.

Rotas marcadas como **login** exigem `Authorization: Bearer <token>`; sem token a resposta é 401. O usuário é sempre o dono do token: um `usuarioId` informado por parâmetro, caminho ou corpo só vale se for o dele, e o de outra pessoa responde 403. As rotas **públicas** são os estáticos, `register`/`login`/`google`/`logout` e o catálogo (vagas, cursos, roadmaps, lazer e mentores).

| Método | Endpoint | Acesso | Descrição | IA |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | público | Cadastro de usuário | — |
| POST | `/api/auth/login` | público | Login (JWT) | — |
| POST | `/api/auth/google` | público | Login com Google (ID token) | — |
| GET | `/api/auth/me` | login | Dados do usuário logado | — |
| PUT | `/api/auth/profile` | login | Atualização de perfil | — |
| POST | `/api/auth/logout` | público | Logout | — |
| POST | `/api/assessment` | login | Avaliação profissional | n8n + Gemini |
| GET | `/api/assessment/historico` | login | Histórico de avaliações do usuário | — |
| POST | `/api/orientar` | login | Orientação de carreira | Gemini direto |
| POST | `/api/saude` | login | Check-in diário de bem-estar | n8n + Gemini (linguagem) · derivação CVV local |
| GET | `/api/saude/historico` | login | Histórico de check-ins | — |
| GET | `/api/sugestoes/{usuarioId}` | login | Sugestões personalizadas | Gemini direto |
| GET | `/api/roadmaps/{area}` | público | Roadmap curado por área (consulta à base curada, usada pelo agente de carreira) | — |
| GET | `/api/network-status/{usuarioId}` | login | Conectividade na região (Vísent) | — |
| GET | `/api/mentores` | público | Listar mentores voluntários | — |
| POST | `/api/mentorias` | login | Solicitar mentoria | — |
| GET | `/api/mentorias/historico` | login | Histórico de mentorias do usuário | — |
| PATCH | `/api/mentorias/{id}/status` | login | Atualizar status da mentoria | — |
| PUT | `/api/usuarios/{id}/localizacao` | login | Atualizar a própria localização | — |
| GET | `/api/vagas` | público | Listar vagas | — |
| GET | `/api/vagas/{id}` | público | Detalhe da vaga | — |
| GET | `/api/vagas/{id}/match` | login | Compatibilidade perfil × vaga | Gemini direto (texto "como resolver", só quando faltam skills da vaga) · percentual do match calculado local |
| GET | `/api/vagas/match-lote` | login | Match de todas as vagas | — |
| POST | `/api/vagas/enviar-curriculo` | login | Envio de currículo | — |
| GET | `/api/vagas/regioes` | público | Vagas por região | — |
| GET | `/api/vagas/stats` | público | Estatísticas de vagas | — |
| GET | `/api/cursos` | público | Listar cursos | — |
| GET | `/api/cursos/{id}` | público | Detalhe do curso | — |
| POST | `/api/cursos/inscrever` | login | Inscrição em curso | — |
| GET | `/api/cursos/regioes` | público | Cursos por região | — |
| GET | `/api/cursos/gratuitos` | público | Cursos gratuitos | — |
| GET | `/api/cursos/beneficentes` | público | Cursos beneficentes | — |
| GET | `/api/cursos/stats` | público | Estatísticas de cursos | — |
| GET | `/api/lazer/pontos` | público | Pontos de lazer no mapa | — |
| POST | `/api/rota` | login | Cálculo de rota até o destino | — |

---

# Limitações Conhecidas

Registradas para não parecerem mais do que são. Algumas já vinham do hackathon; outras surgiram ou ficaram visíveis na revisão posterior.

**Do que já estava registrado**

* O **match de compatibilidade** do assessment é uma estimativa gerada pelo modelo (Gemini), informada pelo perfil do usuário, pelo catálogo de cursos e pelo roadmap da área — sem fórmula determinística. Validada como direcionalmente sensível ao perfil nos testes manuais. Evolução prevista: score via embeddings + similaridade de cosseno, com o LLM restrito à análise qualitativa (gaps e plano de desenvolvimento).
* A transição de status de mentoria (`aguardando` → `confirmada` → `concluída`) é feita via API (`PATCH /api/mentorias/{id}/status`), sem painel dedicado para o mentor. Como ainda não existe conta de mentor, só quem fez a solicitação (dono do token) consegue alterar o status.
* As mentorias passaram a validar a posse pelo token; a revisão do restante do modelo de autorização (perfis, restrição por papel) segue como evolução.

**Servidor e dados**

* `spring.jpa.open-in-view` está no padrão do Spring (ligado): a conexão do pool fica presa durante toda a requisição, inclusive enquanto o backend espera o n8n ou o Gemini. Com várias chamadas lentas ao mesmo tempo, o pool pode esgotar.
* A aplicação fixa o próprio fuso ao subir (`APP_FUSO_HORARIO`, padrão `America/Sao_Paulo`), e o dia dos check-ins, a tendência semanal e o `timestamp` das respostas seguem esse fuso. O fuso é um só para todos os usuários: para quem está em outro fuso, o dia vira à meia-noite de Brasília. Angola, por exemplo, fica 4 horas à frente, então um check-in feito lá entre 0h e 4h conta para o dia anterior. Calcular o dia no fuso de cada pessoa não está implementado.
* Não há limite de requisições (rate limiting) em nenhuma rota, inclusive as que chamam IA.
* O Google retira modelos Gemini de projetos novos sem aviso: um modelo que funcionava pode passar a responder 404 para quem cria uma chave agora. Na integração direta do Java, o modelo se troca pela variável `GEMINI_MODEL`, sem mudar código; nos workflows do n8n, o modelo está fixo na URL dos nós que chamam o Gemini e se troca no próprio workflow (o workflow original do hackathon, `n8n/bitapp-agent-workflow.json`, segue com o modelo anterior). Cada check-in feito pelo Bit faz duas chamadas ao Gemini (acolhimento e sugestões); na página Saúde Mental as sugestões são buscadas uma vez, ao abrir a página. Isso pesa no limite do plano gratuito do Google.
* O esquema do banco é criado pelo Hibernate (`spring.jpa.hibernate.ddl-auto=update`), que acrescenta tabelas e colunas, mas não renomeia nem remove. As poucas mudanças incompatíveis viram migrações do Flyway, escritas só para PostgreSQL: num MySQL criado por uma versão anterior, `password_hash` continua obrigatório (o login com Google falha ao criar a conta) e o link antigo da sala continua gravado, embora a API não o mostre.
* O banco do plano gratuito do Neon dorme depois de 5 minutos sem conexão (e, se as 100 horas mensais acabarem, fica suspenso até o mês seguinte): o primeiro acesso depois de um tempo parado é mais lento, porque espera o banco acordar.
* Quando o banco cai, parte dos serviços grava em memória (`FallbackStorage`); esses dados somem no restart e não são sincronizados quando o banco volta.
* Os tempos de espera são por tipo de chamada. No backend, o check-in gasta no pior caso cerca de 12 s (n8n com 1 s para conectar e 5 s para ler e, se ele falhar, Gemini com a mesma conta), sem nova tentativa; a avaliação de carreira gasta até cerca de 24 s no n8n. O frontend espera 20 s no check-in, 35 s na avaliação e 15 s no resto, sempre mais que o pior caso do backend. Se o Gemini ou o n8n responderem mais devagar que isso, o check-in não perde a derivação ao CVV (ela não depende do Gemini nem do n8n): só a mensagem de acolhimento cai para o texto local. Subir `N8N_MAX_RETRIES` ou os tempos de leitura pode estourar o limite do frontend, e aí um check-in sem derivação (notas 5, 7 e 9) mostra erro embora o servidor termine e grave: reenviar duplicaria o registro.
* O n8n roda numa VM só (Oracle Cloud Infrastructure — OCI), sem redundância. Se ele cair, a pessoa não vê erro, mas cada fluxo reage de um jeito: o acolhimento do check-in segue direto para o Gemini (ou para as respostas locais, sem `GEMINI_API_KEY`), e a avaliação de carreira passa a ser montada pelo próprio backend, a partir das skills e tecnologias informadas, sem IA.
* A atualização do n8n é manual, por causa da versão fixa (`2.43.7`): nenhuma versão nova entra sem alguém trocar a tag da imagem.

**Privacidade e LGPD**

* O aviso de privacidade existe, mas faltam o consentimento registrado e a exclusão de conta e de dados pela própria pessoa. A única retenção que existe é a da demonstração (visitantes apagados depois de 30 dias, só com `DEMO_SEED=true`); fora dela, check-ins e avaliações ficam sem prazo. O texto livre do check-in é enviado ao n8n e ao Gemini.
* No n8n, as execuções **com erro** ficam guardadas por 7 dias (`EXECUTIONS_DATA_MAX_AGE=168`) e podem conter o texto do check-in. As que dão certo não são guardadas (`EXECUTIONS_DATA_SAVE_ON_SUCCESS=none`).
* As contas do Modo Demonstração (`DEMO_SEED=true`) usam uma senha fixa e pública no código; ligue o modo só em ambiente de demonstração. Como a senha é pública, qualquer pessoa pode entrar nelas e ver o que a anterior fez até o reset do próximo boot.

**Frontend**

* Sem Content-Security-Policy, e o Tailwind vem do Play CDN (`cdn.tailwindcss.com`), que a própria ferramenta não recomenda para produção e que depende de um serviço externo.
* O indicador de rede mostra "4G" como texto fixo quando não há dado de conectividade, e as vagas da demonstração são geradas por seed, não vêm de uma fonte real.
* Acessibilidade e internacionalização ficaram incompletas: placeholders, rótulos acessíveis e mensagens de erro do backend seguem em português.
* Em `localhost` o `api.js` chama sempre `http://localhost:8080`; rodar o backend em outra porta exige abrir o app por outro host.

**Testes e processo**

* A maior parte da suíte roda em H2; só os testes do esquema, da persistência, do reset e da retenção rodam em PostgreSQL real (Testcontainers), e o `Dockerfile` usa `-DskipTests`. O n8n só é simulado nos testes do cliente e do contrato (servidor HTTP local e exemplos JSON); o workflow real não roda na suíte automática, mas foi conferido manualmente em 19/10/2026 contra o n8n 2.43.7 (check-in e avaliação de carreira, de ponta a ponta), e o Gemini só é simulado no teste dos tempos de espera (servidor HTTP local lento), nunca com resposta de modelo real.
* O frontend não tem testes automatizados: não há arquivo de teste em `frontend/`, e a suíte (`mvn test`) cobre o backend. Três classes de teste do backend leem arquivos do frontend como texto, sem executar o JavaScript: conferem os tempos de espera de `api.js` e o prazo do aviso de cadastro contra os padrões do backend, e os textos do CVV.
* O histórico do git tem autores com nomes e e-mails diferentes para a mesma pessoa; um `.mailmap` resolveria.
* O projeto está no Spring Boot 3.3.4; a atualização para uma linha mais nova não foi feita e deve ser planejada (vale a versão declarada no `pom.xml`).

---

# 📈 Diferenciais

| Diferencial | BiT App |
| --- | --- |
| Visão 360° (carreira + formação + bem-estar + infraestrutura) | ✅ |
| Protocolo de segurança CVV **determinístico e auditável** — IA fora da decisão | ✅ |
| Motor de contingência: funciona mesmo com a IA fora do ar | ✅ |
| Dados reais de infraestrutura (ANATEL/Vísent) na experiência | ✅ |
| Interface e agentes bilíngues (PT/ES) | ✅ |

---

# 🔮 Evoluções Futuras

* Aplicativo mobile nativo (PWA já disponível)
* Dashboard Analítico Avançado
* Gamificação
* Integração com LinkedIn
* Recomendação Preditiva de Carreira

---

# 👨‍💻 Equipe de Desenvolvimento

| Integrante | Papel | Contribuições |
|---|---|---|
| **[André Teixeira](https://github.com/AndreTeixeir)** | Backend Developer & Tech Lead | 💻 🔧 🚀 |
| **[Carlos Alexandre](https://github.com/Carlosaleee)** | Full Stack Developer | 💻 🎨 |
| **Tiago Farias** | AI Engineer | 🤖 |
| **Daniela Vieira** | QA Engineer | 🧪 |

<sub>💻 Código · 🔧 Backend · 🚀 Infra/Deploy · 🎨 Frontend · 🤖 IA · 🧪 QA</sub>

---

# 🏆 Hackathon App BiT 2026

Projeto desenvolvido durante o Hackathon App BiT (Black in Tech), idealizado e organizado pela **Wongola EdTech**, em parceria com a **Oracle Next Education (ONE)** e a **No Country** (simulação de ambiente profissional), entre outros apoiadores.

O BiT App demonstra como Inteligência Artificial, inclusão digital e desenvolvimento humano podem trabalhar juntos para gerar impacto social real.

---

# 📄 Licença

Projeto desenvolvido exclusivamente para fins acadêmicos, educacionais e de avaliação dentro do Hackathon App BiT / No Country Simulation 2026.
