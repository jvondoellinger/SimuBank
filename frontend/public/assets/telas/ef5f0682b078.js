export function initializeStitchScreen() {
(function () {
      var themeBtn = document.getElementById('theme-toggle-conta-m');
      var themeIcon = document.getElementById('theme-icon-conta-m');
      if (themeBtn && themeIcon) {
        themeBtn.addEventListener('click', function () {
          var isDark = document.documentElement.classList.toggle('dark');
          themeIcon.textContent = isDark ? 'light_mode' : 'dark_mode';
        });
      }
      var delBtn = document.getElementById('delete-account-mobile');
      var delModal = document.getElementById('modal-delete-mobile');
      var closeDelBtn = document.getElementById('close-delete-mobile');
      var recoverBtn = document.getElementById('recover-account-mobile');
      if (delBtn && delModal) {
        delBtn.addEventListener('click', function () {
          delModal.removeAttribute('hidden');
        });
      }
      if (closeDelBtn && delModal) {
        closeDelBtn.addEventListener('click', function () {
          delModal.setAttribute('hidden', '');
        });
      }
      if (recoverBtn && delModal) {
        recoverBtn.addEventListener('click', function () {
          delModal.setAttribute('hidden', '');
        });
      }
    })();
}
