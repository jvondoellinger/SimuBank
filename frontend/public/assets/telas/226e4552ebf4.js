export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-onb-mobile');
      var themeIcon = document.getElementById('theme-icon-onb-mobile');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var s1 = document.getElementById('panel-step-1-m');
      var s2 = document.getElementById('panel-step-2-m');
      var s3 = document.getElementById('panel-step-3-m');
      var err1 = document.getElementById('err-step-1-m');
      var label = document.getElementById('step-label-m');
      var b2 = document.getElementById('bar-2-m');
      var b3 = document.getElementById('bar-3-m');

      function showStep(n) {
        s1.setAttribute('hidden', '');
        s2.setAttribute('hidden', '');
        s3.setAttribute('hidden', '');
        if (n === 1) {
          s1.removeAttribute('hidden');
          label.textContent = 'Etapa 1 de 3 • Criar usuário';
          b2.className = 'h-1.5 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high';
          b3.className = 'h-1.5 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high';
        }
        if (n === 2) {
          s2.removeAttribute('hidden');
          label.textContent = 'Etapa 2 de 3 • Criar conta';
          b2.className = 'h-1.5 rounded-full bg-orange-vibrant';
          b3.className = 'h-1.5 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high';
        }
        if (n === 3) {
          s3.removeAttribute('hidden');
          label.textContent = 'Etapa 3 de 3 • Tudo pronto';
          b2.className = 'h-1.5 rounded-full bg-orange-vibrant';
          b3.className = 'h-1.5 rounded-full bg-orange-vibrant';
        }
      }

      document.getElementById('btn-next-1-m').addEventListener('click', function () {
        var ok = document.getElementById('input-name-m').value.trim() &&
                 document.getElementById('input-cpf-m').value.trim() &&
                 document.getElementById('input-email-m').value.trim() &&
                 document.getElementById('input-pass-m').value.trim() &&
                 document.getElementById('chk-priv-m').checked &&
                 document.getElementById('chk-cookies-m').checked &&
                 document.getElementById('chk-terms-m').checked;
        if (!ok) {
          err1.removeAttribute('hidden');
          return;
        }
        err1.setAttribute('hidden', '');
        showStep(2);
      });

      document.getElementById('btn-back-2-m').addEventListener('click', function () { showStep(1); });
      document.getElementById('btn-next-2-m').addEventListener('click', function () { showStep(3); });

      var policies = {
        privacidade: {
          title: 'Política de Privacidade (LGPD)',
          body: 'Seus dados são tratados conforme a Lei nº 13.709/2018 (LGPD) exclusivamente para operação bancária, prevenção a fraudes e cumprimento regulatório.'
        },
        cookies: {
          title: 'Política de Cookies',
          body: 'Utilizamos apenas cookies essenciais e tokens JWE HttpOnly para manter sua sessão segura e salvar sua preferência de tema.'
        },
        termos: {
          title: 'Termos de Uso e Encerramento',
          body: 'Ao solicitar a exclusão da conta, o encerramento é imediato, com prazo de 30 dias para recuperação antes da eliminação definitiva dos dados pessoais, ressalvadas obrigações legais no Brasil.'
        }
      };

      var modal = document.getElementById('modal-policy-m');
      var mTitle = document.getElementById('modal-policy-title-m');
      var mBody = document.getElementById('modal-policy-body-m');
      document.querySelectorAll('[data-open-policy-m]').forEach(function (btn) {
        btn.addEventListener('click', function () {
          var p = policies[btn.getAttribute('data-open-policy-m')];
          if (p) {
            mTitle.textContent = p.title;
            mBody.textContent = p.body;
            modal.removeAttribute('hidden');
          }
        });
      });
      document.getElementById('close-policy-m').addEventListener('click', function () {
        modal.setAttribute('hidden', '');
      });
    })();
}
