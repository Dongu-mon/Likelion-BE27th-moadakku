/* 홈 피드: 작품 카드에서 바로 댓글 등록 */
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
