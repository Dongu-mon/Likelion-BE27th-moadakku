/* 팔로워/팔로잉 목록: 탭 전환, 목록 안의 팔로우 버튼 */
(() => {
  'use strict';

  const tabs = document.querySelectorAll('.js-tab');
  const panels = document.querySelectorAll('.js-panel');
  const flashEl = document.querySelector('.js-flash');
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';

  /* ---------- 탭 전환 (서버에 다시 요청하지 않고 화면만 바꾼다) ---------- */
  const selectTab = (name) => {
    tabs.forEach((t) => {
      const on = t.dataset.tab === name;
      t.classList.toggle('is-active', on);
      t.setAttribute('aria-selected', String(on));
    });
    panels.forEach((p) => { p.hidden = p.dataset.panel !== name; });
    // 새로고침해도 같은 탭이 열리도록 주소의 ?tab= 만 바꾼다
    const url = new URL(window.location.href);
    url.searchParams.set('tab', name);
    history.replaceState(null, '', url);
  };
  tabs.forEach((t) => t.addEventListener('click', () => selectTab(t.dataset.tab)));

  /* ---------- 팔로우 / 팔로잉 버튼 ---------- */
  const flash = (message) => {
    if (!flashEl) return;
    flashEl.textContent = message;
    flashEl.hidden = false;
    clearTimeout(flashEl._timer);
    flashEl._timer = setTimeout(() => { flashEl.hidden = true; }, 3000);
  };

  // 같은 회원이 팔로워/팔로잉 탭에 모두 있을 수 있어서 버튼을 전부 같이 바꾼다
  const applyState = (userId, following) => {
    document.querySelectorAll(`.js-follow[data-user-id="${userId}"]`).forEach((b) => {
      b.classList.toggle('is-following', following);
      b.setAttribute('aria-pressed', String(following));
      b.textContent = following ? '팔로잉' : '팔로우';
    });
  };

  document.addEventListener('click', async (ev) => {
    const btn = ev.target.closest('.js-follow');
    if (!btn || btn.disabled) return;

    const userId = btn.dataset.userId;
    const buttons = document.querySelectorAll(`.js-follow[data-user-id="${userId}"]`);
    buttons.forEach((b) => { b.disabled = true; });      // 연속 클릭 방지
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      const method = btn.classList.contains('is-following') ? 'DELETE' : 'PUT';
      const res = await fetch(btn.dataset.followUrl, { method, headers });

      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();                      // { userId, following, followerCount }
      applyState(userId, data.following);
    } catch (e) {
      flash('처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      buttons.forEach((b) => { b.disabled = false; });
    }
  });
})();
