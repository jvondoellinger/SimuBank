export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-mobile');
      var themeIcon = document.getElementById('theme-icon-mobile');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var hidden = false;
      var btn = document.getElementById('toggle-balance-mobile');
      var icon = document.getElementById('eye-icon-mobile');
      var values = [
        { el: document.getElementById('available-balance-mobile'), real: 'R$ 14.820,50' },
        { el: document.getElementById('total-balance-mobile'), real: 'R$ 16.070,50' },
        { el: document.getElementById('reserved-balance-mobile'), real: 'R$ 1.250,00' }
      ];
      if (btn) {
        btn.addEventListener('click', function () {
          hidden = !hidden;
          icon.textContent = hidden ? 'visibility_off' : 'visibility';
          values.forEach(function (item) {
            if (item.el) item.el.textContent = hidden ? 'R$ ••••••' : item.real;
          });
        });
      }

      var tabExtrato = document.getElementById('tab-extrato-mobile');
      var tabAgend = document.getElementById('tab-agendamentos-mobile');
      var panelExtrato = document.getElementById('panel-extrato-mobile');
      var panelAgend = document.getElementById('panel-agendamentos-mobile');

      function selectTab(activeBtn, inactiveBtn, showPanel, hidePanel) {
        activeBtn.setAttribute('aria-selected', 'true');
        activeBtn.setAttribute('tabindex', '0');
        activeBtn.className = 'py-gutter-sm rounded-sm bg-light-surface-container-high dark:bg-dark-surface-container-high text-light-on-surface dark:text-dark-on-surface border border-light-outline-variant dark:border-dark-outline-variant font-label text-label-md transition-colors duration-state-change ease-state-change';

        inactiveBtn.setAttribute('aria-selected', 'false');
        inactiveBtn.setAttribute('tabindex', '-1');
        inactiveBtn.className = 'py-gutter-sm rounded-sm text-light-on-surface-variant dark:text-dark-on-surface-variant font-label text-label-md transition-colors duration-state-change ease-state-change';

        showPanel.removeAttribute('hidden');
        hidePanel.setAttribute('hidden', '');
      }

      if (tabExtrato && tabAgend) {
        tabExtrato.addEventListener('click', function () {
          selectTab(tabExtrato, tabAgend, panelExtrato, panelAgend);
        });
        tabAgend.addEventListener('click', function () {
          selectTab(tabAgend, tabExtrato, panelAgend, panelExtrato);
        });
      }

      var openCardsBtn = document.getElementById('open-cards-mobile');
      var closeCardsBtn = document.getElementById('close-cards-mobile');
      var cardsModal = document.getElementById('modal-cards-mobile');
      if (openCardsBtn && cardsModal) {
        openCardsBtn.addEventListener('click', function () {
          cardsModal.removeAttribute('hidden');
        });
      }
      if (closeCardsBtn && cardsModal) {
        closeCardsBtn.addEventListener('click', function () {
          cardsModal.setAttribute('hidden', '');
        });
      }
    })();
}
