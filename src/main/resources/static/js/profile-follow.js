/* 프로필 화면: 팔로우 / 팔로잉 버튼 */
(() => {
  'use strict';

  const btn = document.querySelector('.js-follow');
  if (!btn) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';
  const label = btn.querySelector('.js-follow-label');
  const countEl = document.querySelector('.js-follower-count');
  const flashEl = document.querySelector('.js-follow-flash');

  const flash = (message) => {
    if (!flashEl) return;
    flashEl.textContent = message;
    flashEl.hidden = false;
    clearTimeout(flashEl._timer);
    flashEl._timer = setTimeout(() => { flashEl.hidden = true; }, 3000);
  };

  btn.addEventListener('click', async () => {
    if (btn.disabled) return;
    btn.disabled = true;               // 연속 클릭으로 같은 요청이 두 번 가지 않게 막는다
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      // 이미 팔로잉이면 취소(DELETE), 아니면 팔로우(PUT)
      const method = btn.classList.contains('is-following') ? 'DELETE' : 'PUT';
      const res = await fetch(btn.dataset.followUrl, { method, headers });

      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      // 버튼 모양은 서버가 알려준 결과로 바꾼다
      const data = await res.json();
      btn.classList.toggle('is-following', data.following);
      btn.setAttribute('aria-pressed', String(data.following));
      label.textContent = data.following ? '팔로잉' : '팔로우';
      if (countEl) countEl.textContent = data.followerCount;
    } catch (e) {
      flash('처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      btn.disabled = false;
    }
  });
})();
