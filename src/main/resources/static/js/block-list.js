/* 차단한 회원 목록: 차단 해제 */
(() => {
  'use strict';

  const list = document.querySelector('.js-block-list');
  const countEl = document.querySelector('.js-block-count');
  const emptyEl = document.querySelector('.js-block-empty');
  const flashEl = document.querySelector('.js-block-flash');
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';
  if (!list) return;

  const flash = (message) => {
    if (!flashEl) return;
    flashEl.textContent = message;
    flashEl.hidden = false;
    clearTimeout(flashEl._timer);
    flashEl._timer = setTimeout(() => { flashEl.hidden = true; }, 3000);
  };

  list.addEventListener('click', async (ev) => {
    const btn = ev.target.closest('.js-unblock');
    if (!btn || btn.disabled) return;

    btn.disabled = true;               // 연속 클릭 방지
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      const res = await fetch(btn.dataset.blockUrl, { method: 'DELETE', headers });

      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      // 해제에 성공하면 줄을 지우고 개수를 줄인다
      btn.closest('.blocks__row').remove();
      const remaining = list.querySelectorAll('.blocks__row').length;
      if (countEl) countEl.textContent = remaining;
      if (remaining === 0 && emptyEl) emptyEl.hidden = false;
    } catch (e) {
      btn.disabled = false;
      flash('처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    }
  });
})();
