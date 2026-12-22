/* 홈 피드: 작품 카드에서 바로 좋아요, 댓글 등록 */
(() => {
  'use strict';

  const feed = document.querySelector('.feed');
  if (!feed) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';

  const flash = (card, message, isError) => {
    const el = card.querySelector('.js-comment-flash');
    if (!el) return;
    el.textContent = message;
    el.classList.toggle('is-error', !!isError);
    el.hidden = false;
    clearTimeout(el._timer);
    el._timer = setTimeout(() => { el.hidden = true; }, 3000);
  };

  /* ---------- 좋아요 ---------- */
  feed.addEventListener('click', async (ev) => {
    const btn = ev.target.closest('.js-like');
    if (!btn || btn.disabled) return;

    btn.disabled = true;
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      // 이미 눌렀으면 취소(DELETE), 아니면 등록(PUT)
      const method = btn.getAttribute('aria-pressed') === 'true' ? 'DELETE' : 'PUT';
      const res = await fetch(btn.dataset.likeUrl, { method, headers });

      // 로그인하지 않았으면 서버가 로그인 화면으로 보냅니다 → 그대로 이동
      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();
      btn.classList.toggle('is-liked', data.liked);
      btn.setAttribute('aria-pressed', String(data.liked));
      btn.querySelector('.js-like-count').textContent = data.likeCount;
    } catch (e) {
      const card = btn.closest('.post-card');
      flash(card, '좋아요를 처리하지 못했어요. 잠시 후 다시 시도해 주세요.', true);
    } finally {
      btn.disabled = false;
    }
  });

  feed.addEventListener('submit', async (ev) => {
    const form = ev.target.closest('.js-comment-form');
    if (!form) return;
    ev.preventDefault();

    const card = form.closest('.post-card');
    const input = form.querySelector('input[name="content"]');
    const button = form.querySelector('button');
    const content = input.value.trim();

    if (!content) { flash(card, '댓글 내용을 입력해 주세요.', true); input.focus(); return; }
    if (content.length > 300) { flash(card, '댓글은 300자 이하로 작성해 주세요.', true); return; }

    button.disabled = true;
    try {
      const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      const res = await fetch(card.dataset.commentsUrl, {
        method: 'POST', headers, body: JSON.stringify({ content })
      });

      if (res.redirected || res.status === 401) { window.location.href = loginUrl; return; }
      if (res.status === 400) { flash(card, '댓글은 1~300자로 입력해 주세요.', true); return; }
      if (res.status === 404) { flash(card, '삭제되었거나 없는 작품이에요.', true); return; }
      if (!res.ok) throw new Error(res.status);

      input.value = '';
      const counter = card.querySelector('.js-comment-count');
      if (counter) counter.textContent = String((Number(counter.textContent) || 0) + 1);
      flash(card, '댓글이 등록되었어요.', false);
    } catch (e) {
      flash(card, '댓글을 등록하지 못했어요. 잠시 후 다시 시도해 주세요.', true);
    } finally {
      button.disabled = false;
    }
  });
})();
