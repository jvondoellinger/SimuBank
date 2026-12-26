export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-pix');
      var themeIcon = document.getElementById('theme-icon-pix');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var hidden = false;
      var eyeBtn = document.getElementById('toggle-balance-pix');
      var eyeIcon = document.getElementById('eye-icon-pix');
      if (eyeBtn) {
        eyeBtn.addEventListener('click', function () {
          hidden = !hidden;
          eyeIcon.textContent = hidden ? 'visibility_off' : 'visibility';
          document.querySelectorAll('.balance-mask').forEach(function (el) {
            el.textContent = hidden ? 'Disponível: R$ ••••••' : el.getAttribute('data-real');
          });
        });
      }

      var scanBtn = document.getElementById('scan-qr-desktop');
      var destInput = document.getElementById('pix-dest-desktop');
      var amountInput = document.getElementById('pix-amount-desktop');
      var descInput = document.getElementById('pix-desc-desktop');
      if (scanBtn) {
        scanBtn.addEventListener('click', function () {
          destInput.value = '00020126580014br.gov.bcb.pix0136cafecentral@simubank.dev';
          amountInput.value = 'R$ 48,90';
          descInput.value = 'QR Pix — Café Central';
        });
      }

      var sendBtn = document.getElementById('send-pix-desktop');
      var feedback = document.getElementById('pix-feedback-desktop');
      if (sendBtn && feedback) {
        sendBtn.addEventListener('click', function () {
          feedback.classList.remove('hidden');
        });
      }

      var clearBtn = document.getElementById('clear-pix-desktop');
      var dateSelect = document.getElementById('pix-date-desktop');
      if (clearBtn) {
        clearBtn.addEventListener('click', function () {
          if (destInput) destInput.value = '';
          if (amountInput) amountInput.value = '';
          if (descInput) descInput.value = '';
          if (dateSelect) dateSelect.selectedIndex = 0;
          if (feedback) feedback.classList.add('hidden');
        });
      }
    })();
}
