// Botão "Entrar com Google" (Google Identity Services), usado no login e no cadastro.
// O bloco #blocoGoogle começa escondido e só aparece se o script do Google carregar:
// sem ele, o login por senha continua funcionando como antes.
import { loginGoogle, clearAssessmentCache } from './api.js';
import { t, getIdioma, aplicarIdiomaSemRecarregar } from './i18n.js';

// Client ID é público (vai no HTML de qualquer site). O backend só aceita tokens emitidos para ele.
const CLIENT_ID = '586966454721-l22o7t2ammmdb6io3pt04jopagrv6oj4.apps.googleusercontent.com';

const bloco = document.getElementById('blocoGoogle');
const botao = document.getElementById('botaoGoogle');
const erro = document.getElementById('erroGoogle');

function mostrarErro(chave) {
    erro.textContent = t(chave);
    erro.classList.remove('hidden');
}

async function entrar({ credential }) {
    erro.classList.add('hidden');
    try {
        const data = await loginGoogle(credential, getIdioma());
        clearAssessmentCache(data.userId);
        localStorage.setItem('bitapp_usuario', JSON.stringify({
            id: data.userId,
            nome: data.nome,
            email: data.email,
            cidade: data.cidade || '',
            whatsapp: data.whatsapp || '',
            nivelProfissional: data.nivelProfissional || '',
            areaTecnologia: data.areaTecnologia || '',
            competenciasAtuais: data.competenciasAtuais || '',
        }));
        localStorage.setItem('bitapp_token', data.token);
        localStorage.setItem('bitapp_refresh', data.refreshToken);
        aplicarIdiomaSemRecarregar(data.idiomaPreferido);
        // O Google só informa nome e e-mail: sem área e nível, completa o perfil primeiro.
        const perfilVazio = !data.areaTecnologia && !data.nivelProfissional;
        window.location.href = perfilVazio ? 'perfil.html' : 'dashboard.html';
    } catch {
        mostrarErro('google.erro');
    }
}

function iniciar() {
    if (!window.google?.accounts?.id) return;
    window.google.accounts.id.initialize({ client_id: CLIENT_ID, callback: entrar });
    bloco.classList.remove('hidden');
    window.google.accounts.id.renderButton(botao, {
        theme: 'filled_black',
        size: 'large',
        shape: 'pill',
        text: 'signin_with',
        width: Math.min(botao.clientWidth || 320, 400),
        locale: getIdioma() === 'es' ? 'es' : 'pt-BR',
    });
}

if (bloco && botao && erro) {
    if (window.google?.accounts?.id) {
        iniciar();
    } else {
        document.getElementById('scriptGoogle')?.addEventListener('load', iniciar);
    }
}
