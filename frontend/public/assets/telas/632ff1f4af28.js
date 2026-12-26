export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-extrato-m');
      var themeIcon = document.getElementById('theme-icon-extrato-m');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var hidden = false;
      var eyeBtn = document.getElementById('toggle-balance-extrato-m');
      var eyeIcon = document.getElementById('eye-icon-extrato-m');
      if (eyeBtn) {
        eyeBtn.addEventListener('click', function () {
          hidden = !hidden;
          eyeIcon.textContent = hidden ? 'visibility_off' : 'visibility';
          document.querySelectorAll('.balance-mask-m').forEach(function (el) {
            el.textContent = hidden ? 'R$ ••••••' : el.getAttribute('data-real');
          });
        });
      }

      var filterBtns = document.querySelectorAll('.m-filter-btn');
      var items = document.querySelectorAll('.m-statement-item');
      filterBtns.forEach(function (btn) {
        btn.addEventListener('click', function () {
          var f = btn.getAttribute('data-filter');
          filterBtns.forEach(function (b) {
            b.className = 'm-filter-btn py-gutter-xs rounded-sm text-light-on-surface-variant dark:text-dark-on-surface-variant font-label text-label-sm';
          });
          btn.className = 'm-filter-btn py-gutter-xs rounded-sm bg-orange-vibrant text-on-orange-vibrant font-label text-label-sm';
          items.forEach(function (item) {
            if (f === 'all' || item.getAttribute('data-type') === f) {
              item.removeAttribute('hidden');
            } else {
              item.setAttribute('hidden', '');
            }
          });
        });
      });
    })();
}
