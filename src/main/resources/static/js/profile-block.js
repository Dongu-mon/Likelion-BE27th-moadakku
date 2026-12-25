/* 프로필 화면: 회원 차단 / 차단 해제 */
(() => {
  'use strict';

  const btn = document.querySelector('.js-block');
  if (!btn) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';
  const flashEl = document.querySelector('.js-block-flash');

  const flash = (message) => {
    if (!flashEl) return;
    flashEl.textContent = message;
    flashEl.hidden = false;
    clearTimeout(flashEl._timer);
    flashEl._timer = setTimeout(() => { flashEl.hidden = true; }, 3000);
  };

  btn.addEventListener('click', async () => {
    if (btn.disabled) return;

    const isBlocked = btn.classList.contains('is-blocked');
    // 차단하면 서로의 팔로우가 끊어지고 작품을 볼 수 없으므로 한 번 더 확인한다
    if (!isBlocked && !window.confirm(`${btn.dataset.nickname}님을 차단할까요?\n서로의 팔로우가 끊어지고, 서로의 작품을 볼 수 없어요.`)) {
      return;
    }

    btn.disabled = true;               // 연속 클릭 방지
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      const res = await fetch(btn.dataset.blockUrl, { method: isBlocked ? 'DELETE' : 'PUT', headers });

      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      // 팔로우 버튼 · 팔로워 수 · 버튼 문구가 한꺼번에 바뀌므로 서버 값으로 화면을 다시 그린다
      window.location.reload();
    } catch (e) {
      flash('처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
      btn.disabled = false;
    }
  });
})();
