export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-extrato');
      var themeIcon = document.getElementById('theme-icon-extrato');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }

      var hidden = false;
      var eyeBtn = document.getElementById('toggle-balance-extrato');
      var eyeIcon = document.getElementById('eye-icon-extrato');
      if (eyeBtn) {
        eyeBtn.addEventListener('click', function () {
          hidden = !hidden;
          eyeIcon.textContent = hidden ? 'visibility_off' : 'visibility';
          document.querySelectorAll('.balance-mask').forEach(function (el) {
            el.textContent = hidden ? 'R$ ••••••' : el.getAttribute('data-real');
          });
        });
      }

      var filterBtns = document.querySelectorAll('.filter-btn');
      var items = document.querySelectorAll('.statement-item');
      filterBtns.forEach(function (btn) {
        btn.addEventListener('click', function () {
          var f = btn.getAttribute('data-filter');
          filterBtns.forEach(function (b) {
            b.className = 'filter-btn px-gutter-md py-gutter-xs rounded-sm text-light-on-surface-variant dark:text-dark-on-surface-variant font-label text-label-md';
          });
          btn.className = 'filter-btn px-gutter-md py-gutter-xs rounded-sm bg-orange-vibrant text-on-orange-vibrant font-label text-label-md';
          items.forEach(function (item) {
            if (f === 'all' || item.getAttribute('data-type') === f) {
              item.removeAttribute('hidden');
            } else {
              item.setAttribute('hidden', '');
            }
          });
        });
      });

      var selectedRef = document.getElementById('selected-ref');
      items.forEach(function (item) {
        item.addEventListener('click', function () {
          if (selectedRef) selectedRef.textContent = item.getAttribute('data-ref');
        });
      });

      var timelineMenuBtn = document.getElementById('timeline-menu-btn');
      var timelineMenu = document.getElementById('timeline-menu');
      if (timelineMenuBtn && timelineMenu) {
        timelineMenuBtn.addEventListener('click', function () {
          var isHidden = timelineMenu.hasAttribute('hidden');
          if (isHidden) {
            timelineMenu.removeAttribute('hidden');
            timelineMenuBtn.setAttribute('aria-expanded', 'true');
          } else {
            timelineMenu.setAttribute('hidden', '');
            timelineMenuBtn.setAttribute('aria-expanded', 'false');
          }
        });
      }
    })();
}
