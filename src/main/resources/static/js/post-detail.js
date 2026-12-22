/* 작품 상세: 썸네일 전환, 좋아요, 삭제 확인, 댓글(목록/등록/수정/삭제) */
(() => {
  'use strict';

  const card = document.querySelector('.detail-card');
  if (!card) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = card.dataset.loginUrl;

  const request = (url, options = {}) => {
    const headers = { Accept: 'application/json', ...(options.headers || {}) };
    if (options.body) headers['Content-Type'] = 'application/json';
    if (options.method && options.method !== 'GET' && csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    return fetch(url, { ...options, headers });
  };
  const needLogin = (res) => res.redirected || res.status === 401;

  /* ---------- 사진 전환 ---------- */
  const main = document.getElementById('galleryMain');
  const badge = document.getElementById('galleryBadge');
  const thumbs = Array.from(document.querySelectorAll('.gallery__thumb'));

  thumbs.forEach((btn) => btn.addEventListener('click', () => {
    if (!main) return;
    main.src = btn.dataset.src;
    thumbs.forEach((b) => b.classList.toggle('is-selected', b === btn));
    if (badge) badge.textContent = `${Number(btn.dataset.index) + 1} / ${thumbs.length}`;
  }));

  /* ---------- 좋아요 ---------- */
  const likeBtn = document.getElementById('btnLike');
  const likeCount = document.getElementById('likeCount');

  likeBtn.addEventListener('click', async () => {
    likeBtn.disabled = true;
    try {
      // 이미 눌렀으면 취소(DELETE), 아니면 등록(PUT)
      const method = likeBtn.getAttribute('aria-pressed') === 'true' ? 'DELETE' : 'PUT';
      const res = await request(card.dataset.likeUrl, { method });
      if (needLogin(res) || res.status === 403) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();
      likeBtn.classList.toggle('is-liked', data.liked);
      likeBtn.setAttribute('aria-pressed', String(data.liked));
      likeCount.textContent = data.likeCount;
    } catch (e) {
      alert('좋아요를 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      likeBtn.disabled = false;
    }
  });

  /* ---------- 작품 삭제 확인 ---------- */
  const deleteForm = document.getElementById('deleteForm');
  if (deleteForm) {
    deleteForm.addEventListener('submit', (ev) => {
      if (!confirm('이 작품을 삭제할까요? 댓글과 좋아요도 함께 삭제되고, 되돌릴 수 없어요.')) ev.preventDefault();
    });
  }

  /* ---------- 댓글 ---------- */
  const list = document.getElementById('commentList');
  const emptyMsg = document.getElementById('commentEmpty');
  const moreWrap = document.getElementById('commentMoreWrap');
  const moreBtn = document.getElementById('commentMore');
  const countEl = document.getElementById('commentCount');
  const form = document.getElementById('commentForm');
  const input = document.getElementById('commentInput');

  const myId = card.dataset.userId ? Number(card.dataset.userId) : null;
  const PAGE_SIZE = 20;
  let nextPage = 0;
  let hasMore = false;

  const timeAgo = (iso) => {
    const t = new Date(iso).getTime();
    if (Number.isNaN(t)) return '';
    const min = Math.floor((Date.now() - t) / 60000);
    if (min < 1) return '방금 전';
    if (min < 60) return `${min}분 전`;
    const hours = Math.floor(min / 60);
    if (hours < 24) return `${hours}시간 전`;
    const days = Math.floor(hours / 24);
    if (days < 7) return `${days}일 전`;
    const d = new Date(t);
    return `${d.getFullYear()}. ${d.getMonth() + 1}. ${d.getDate()}.`;
  };

  const changeCount = (delta) => {
    if (!countEl) return;
    countEl.textContent = String(Math.max(0, (Number(countEl.textContent) || 0) + delta));
  };

  const refreshEmpty = () => {
    emptyMsg.hidden = list.children.length > 0;
  };

  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;   // textContent 만 사용 → 댓글 내용이 HTML 로 해석되지 않음
    return node;
  };

  const showError = (li, message) => {
    let p = li.querySelector('.comment__error');
    if (!p) { p = el('p', 'comment__error'); li.appendChild(p); }
    p.textContent = message;
  };

  const buildComment = (c) => {
    const li = el('li', 'comment');
    li.dataset.commentId = c.commentId;

    const meta = el('div', 'comment__meta');
    meta.append(el('strong', 'comment__author', c.author?.nickname ?? '알 수 없음'), el('span', '', timeAgo(c.createdAt)));
    li.appendChild(meta);

    const text = el('p', 'comment__text', c.content);
    li.appendChild(text);

    const mine = myId !== null && c.author?.userId === myId;
    if (mine) {
      const actions = el('div', 'comment__actions');
      const editBtn = el('button', 'comment__btn', '수정');
      editBtn.type = 'button';
      const delBtn = el('button', 'comment__btn', '삭제');
      delBtn.type = 'button';
      actions.append(editBtn, delBtn);
      li.appendChild(actions);

      editBtn.addEventListener('click', () => startEdit(li, text, actions));
      delBtn.addEventListener('click', () => removeComment(li, c.commentId));
    }
    return li;
  };

  const startEdit = (li, text, actions) => {
    const wrap = el('form', 'comment__edit');
    const field = document.createElement('input');
    field.type = 'text';
    field.maxLength = 300;
    field.value = text.textContent;
    field.setAttribute('aria-label', '댓글 수정');
    const save = el('button', 'btn btn--dark btn--sm', '저장');
    save.type = 'submit';
    const cancel = el('button', 'btn btn--light btn--sm', '취소');
    cancel.type = 'button';
    wrap.append(field, save, cancel);

    text.hidden = true;
    actions.hidden = true;
    li.insertBefore(wrap, actions);
    field.focus();

    const close = () => { wrap.remove(); text.hidden = false; actions.hidden = false; };
    cancel.addEventListener('click', close);

    wrap.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const content = field.value.trim();
      if (!content) { showError(li, '댓글 내용을 입력해 주세요.'); return; }
      if (content.length > 300) { showError(li, '댓글은 300자 이하로 작성해 주세요.'); return; }

      save.disabled = true;
      try {
        const res = await request(`${card.dataset.commentBaseUrl}/${li.dataset.commentId}`, {
          method: 'PATCH', body: JSON.stringify({ content })
        });
        if (needLogin(res)) { window.location.href = loginUrl; return; }
        if (res.status === 403) { showError(li, '본인이 쓴 댓글만 수정할 수 있어요.'); return; }
        if (res.status === 404) { showError(li, '이미 삭제된 댓글이에요.'); return; }
        if (res.status === 400) { showError(li, '댓글은 1~300자로 입력해 주세요.'); return; }
        if (!res.ok) throw new Error(res.status);

        const data = await res.json();
        text.textContent = data.content;
        li.querySelector('.comment__error')?.remove();
        close();
      } catch (e) {
        showError(li, '댓글을 수정하지 못했어요. 잠시 후 다시 시도해 주세요.');
      } finally {
        save.disabled = false;
      }
    });
  };

  const removeComment = async (li, id) => {
    if (!confirm('이 댓글을 삭제할까요?')) return;
    try {
      const res = await request(`${card.dataset.commentBaseUrl}/${id}`, { method: 'DELETE' });
      if (needLogin(res)) { window.location.href = loginUrl; return; }
      if (res.status === 403) { showError(li, '본인이 쓴 댓글만 삭제할 수 있어요.'); return; }
      if (!res.ok && res.status !== 404) throw new Error(res.status);

      li.remove();
      changeCount(-1);
      refreshEmpty();
    } catch (e) {
      showError(li, '댓글을 삭제하지 못했어요. 잠시 후 다시 시도해 주세요.');
    }
  };

  const loadComments = async () => {
    moreBtn.disabled = true;
    try {
      const res = await request(`${card.dataset.commentsUrl}?page=${nextPage}&size=${PAGE_SIZE}`);
      if (!res.ok) throw new Error(res.status);
      const data = await res.json();

      data.items.forEach((c) => list.appendChild(buildComment(c)));
      nextPage = data.page + 1;
      hasMore = nextPage < data.totalPages;
    } catch (e) {
      const p = el('p', 'comment__error', '댓글을 불러오지 못했어요. 새로고침해 주세요.');
      list.after(p);
    } finally {
      moreBtn.disabled = false;
      moreWrap.hidden = !hasMore;
      refreshEmpty();
    }
  };

  moreBtn.addEventListener('click', loadComments);

  if (form) {
    form.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const content = input.value.trim();
      const submit = form.querySelector('button[type="submit"]');
      form.querySelector('.comment__error')?.remove();

      const fail = (msg) => { const p = el('p', 'comment__error', msg); form.appendChild(p); };
      if (!content) { fail('댓글 내용을 입력해 주세요.'); input.focus(); return; }
      if (content.length > 300) { fail('댓글은 300자 이하로 작성해 주세요.'); return; }

      submit.disabled = true;
      try {
        const res = await request(card.dataset.commentsUrl, { method: 'POST', body: JSON.stringify({ content }) });
        if (needLogin(res)) { window.location.href = loginUrl; return; }
        if (res.status === 400) { fail('댓글은 1~300자로 입력해 주세요.'); return; }
        if (res.status === 404) { fail('삭제되었거나 없는 작품이에요.'); return; }
        if (!res.ok) throw new Error(res.status);

        const created = await res.json();
        list.appendChild(buildComment(created));   // 오래된 순 정렬이므로 맨 아래에 추가
        input.value = '';
        changeCount(1);
        refreshEmpty();
      } catch (e) {
        fail('댓글을 등록하지 못했어요. 잠시 후 다시 시도해 주세요.');
      } finally {
        submit.disabled = false;
      }
    });
  }

  loadComments();
})();
