export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-pix-m');
      var themeIcon = document.getElementById('theme-icon-pix-m');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }
      var scanBtn = document.getElementById('scan-qr-mobile');
      var dest = document.getElementById('pix-dest-mobile');
      var amount = document.getElementById('pix-amount-mobile');
      if (scanBtn) {
        scanBtn.addEventListener('click', function () {
          dest.value = 'cafecentral@simubank.dev';
          amount.value = 'R$ 48,90';
        });
      }
      var sendBtn = document.getElementById('send-pix-mobile');
      var fb = document.getElementById('pix-feedback-mobile');
      if (sendBtn && fb) {
        sendBtn.addEventListener('click', function () { fb.classList.remove('hidden'); });
      }
      var clearBtn = document.getElementById('clear-pix-mobile');
      if (clearBtn) {
        clearBtn.addEventListener('click', function () {
          if (dest) dest.value = '';
          if (amount) amount.value = '';
          if (fb) fb.classList.add('hidden');
        });
      }
    })();
}
