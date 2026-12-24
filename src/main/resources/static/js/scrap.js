/* 스크랩 버튼 (홈 피드, 작품 상세 공용). .js-scrap 버튼이면 어디서든 동작한다. */
(() => {
  'use strict';

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';

  document.addEventListener('click', async (ev) => {
    const btn = ev.target.closest('.js-scrap');
    if (!btn || btn.disabled) return;

    btn.disabled = true;               // 연속 클릭 방지
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      // 이미 스크랩한 상태면 해제(DELETE), 아니면 등록(PUT)
      const method = btn.classList.contains('is-scrapped') ? 'DELETE' : 'PUT';
      const res = await fetch(btn.dataset.scrapUrl, { method, headers });

      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();   // { postId, scrapped }
      btn.classList.toggle('is-scrapped', data.scrapped);
      btn.setAttribute('aria-pressed', String(data.scrapped));
      btn.setAttribute('aria-label', data.scrapped ? '스크랩 해제' : '스크랩');
    } catch (e) {
      window.alert('스크랩을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      btn.disabled = false;
    }
  });
})();
