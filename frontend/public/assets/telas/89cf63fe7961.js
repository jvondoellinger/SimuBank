export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-boleto');
      var themeIcon = document.getElementById('theme-icon-boleto');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var hidden = false;
      var eyeBtn = document.getElementById('toggle-balance-boleto');
      var eyeIcon = document.getElementById('eye-icon-boleto');
      if (eyeBtn) {
        eyeBtn.addEventListener('click', function () {
          hidden = !hidden;
          eyeIcon.textContent = hidden ? 'visibility_off' : 'visibility';
          document.querySelectorAll('.balance-mask').forEach(function (el) {
            el.textContent = hidden ? 'R$ ••••••' : el.getAttribute('data-real');
          });
        });
      }

      var scanBtn = document.getElementById('scan-barcode-desktop');
      var barcodeInput = document.getElementById('barcode-input-desktop');
      if (scanBtn && barcodeInput) {
        scanBtn.addEventListener('click', function () {
          barcodeInput.value = '34191.79001 01043.510047 91020.150008 8 92410000038900';
        });
      }

      var payBtn = document.getElementById('pay-bill-desktop');
      var feedback = document.getElementById('bill-feedback-desktop');
      if (payBtn && feedback) {
        payBtn.addEventListener('click', function () {
          feedback.classList.remove('hidden');
        });
      }

      var clearBtn = document.getElementById('clear-bill-desktop');
      if (clearBtn) {
        clearBtn.addEventListener('click', function () {
          if (barcodeInput) barcodeInput.value = '';
          if (feedback) feedback.classList.add('hidden');
        });
      }
    })();
}
