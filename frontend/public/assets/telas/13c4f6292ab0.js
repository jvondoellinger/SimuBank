export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-onb-desktop');
      var themeIcon = document.getElementById('theme-icon-onb-desktop');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var s1 = document.getElementById('panel-step-1-d');
      var s2 = document.getElementById('panel-step-2-d');
      var s3 = document.getElementById('panel-step-3-d');
      var err1 = document.getElementById('err-step-1-d');

      function showStep(n) {
        s1.setAttribute('hidden', '');
        s2.setAttribute('hidden', '');
        s3.setAttribute('hidden', '');
        if (n === 1) s1.removeAttribute('hidden');
        if (n === 2) s2.removeAttribute('hidden');
        if (n === 3) s3.removeAttribute('hidden');
      }

      document.getElementById('btn-next-1-d').addEventListener('click', function () {
        var ok = document.getElementById('input-name-d').value.trim() &&
                 document.getElementById('input-cpf-d').value.trim() &&
                 document.getElementById('input-email-d').value.trim() &&
                 document.getElementById('input-pass-d').value.trim() &&
                 document.getElementById('chk-priv-d').checked &&
                 document.getElementById('chk-cookies-d').checked &&
                 document.getElementById('chk-terms-d').checked;
        if (!ok) {
          err1.removeAttribute('hidden');
          return;
        }
        err1.setAttribute('hidden', '');
        showStep(2);
      });

      document.getElementById('btn-back-2-d').addEventListener('click', function () { showStep(1); });
      document.getElementById('btn-next-2-d').addEventListener('click', function () { showStep(3); });

      var policies = {
        privacidade: {
          title: 'Política de Privacidade (LGPD — Lei nº 13.709/2018)',
          body: 'O SimuBank coleta apenas os dados necessários para abertura de conta, prevenção a fraudes, autenticação e execução de transações (Pix, boletos e transferências). Você pode solicitar confirmação, correção, portabilidade ou exclusão dos seus dados a qualquer momento na área Conta e Sessões.'
        },
        cookies: {
          title: 'Política de Cookies e Sessões JWE',
          body: 'Utilizamos cookies estritamente necessários (HttpOnly, SameSite) para manter sua sessão autenticada via JWE com renovação segura e lembrar sua preferência de tema claro ou escuro. Não utilizamos cookies de rastreamento publicitário de terceiros.'
        },
        termos: {
          title: 'Termos de Uso e Encerramento de Conta',
          body: 'Ao criar sua conta no SimuBank, você concorda com as regras de uso do simulador financeiro. Caso solicite a exclusão da conta, o encerramento ocorre de imediato e você dispõe de um prazo de 30 dias para recuperá-la antes da eliminação definitiva dos dados, ressalvadas as obrigações legais de guarda fiscal no Brasil.'
        }
      };

      var modal = document.getElementById('modal-policy-d');
      var mTitle = document.getElementById('modal-policy-title-d');
      var mBody = document.getElementById('modal-policy-body-d');
      document.querySelectorAll('[data-open-policy]').forEach(function (btn) {
        btn.addEventListener('click', function () {
          var p = policies[btn.getAttribute('data-open-policy')];
          if (p) {
            mTitle.textContent = p.title;
            mBody.textContent = p.body;
            modal.removeAttribute('hidden');
          }
        });
      });
      document.getElementById('close-policy-d').addEventListener('click', function () {
        modal.setAttribute('hidden', '');
      });
    })();
}
