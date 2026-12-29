/* 작품 상세: 썸네일 전환·사진 저장, 좋아요, 삭제 확인, 댓글(목록/등록/수정/삭제), 답글(목록/등록/수정/삭제) */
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
  const downloadBtn = document.getElementById('btnDownload');

  thumbs.forEach((btn) => btn.addEventListener('click', () => {
    if (!main) return;
    main.src = btn.dataset.src;
    if (downloadBtn && btn.dataset.downloadUrl) downloadBtn.href = btn.dataset.downloadUrl;   // "사진 저장"은 지금 보는 사진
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
    let p = li.querySelector(':scope > .comment__error');
    if (!p) { p = el('p', 'comment__error'); li.insertBefore(p, li.querySelector(':scope > .reply-list')); }
    p.textContent = message;
  };

  const iconUser = '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="4"/><path d="M5 20c0-3.9 3.1-6 7-6s7 2.1 7 6"/></svg>';

  const button = (className, label) => {
    const b = el('button', className, label);
    b.type = 'button';
    return b;
  };

  // 댓글·답글 한 줄의 공통 모양: 작성자, 시각, 내용, (본인이면) 수정·삭제
  // kind: 'comment' → /api/comments/{id}, 'reply' → /api/replies/{id}
  const buildItem = ({ id, author, content, createdAt }, kind) => {
    const li = el('li', kind === 'reply' ? 'comment comment--reply' : 'comment');
    li.dataset.id = id;

    const meta = el('div', 'comment__meta');
    const avatar = el('span', 'avatar avatar--xs');
    avatar.setAttribute('aria-hidden', 'true');
    if (author?.profileImageUrl) {
      const img = el('img');
      img.src = author.profileImageUrl;
      img.alt = '';
      avatar.appendChild(img);
    } else {
      avatar.innerHTML = iconUser;   // 고정된 아이콘만 innerHTML 로 넣습니다
    }
    meta.append(avatar, el('strong', 'comment__author', author?.nickname ?? '알 수 없음'), el('span', 'comment__time', createdAt ? timeAgo(createdAt) : ''));
    li.appendChild(meta);

    const text = el('p', 'comment__text', content);
    li.appendChild(text);

    const actions = el('div', 'comment__actions');
    li.appendChild(actions);

    const mine = myId !== null && author?.userId === myId;
    if (mine) {
      const own = el('span', 'comment__own');
      const editBtn = button('comment__btn', '수정');
      const delBtn = button('comment__btn', '삭제');
      own.append(editBtn, delBtn);
      actions.appendChild(own);
      const baseUrl = kind === 'reply' ? card.dataset.replyBaseUrl : card.dataset.commentBaseUrl;
      editBtn.addEventListener('click', () => startEdit(li, text, actions, `${baseUrl}/${id}`));
      delBtn.addEventListener('click', () => removeItem(li, `${baseUrl}/${id}`, kind));
    } else if (myId !== null && card.dataset.reportUrl) {
      // 다른 회원의 댓글·답글은 신고할 수 있습니다 (답글도 COMMENT 대상)
      const report = document.createElement('a');
      report.className = 'comment__btn comment__report';
      report.textContent = '신고';
      report.href = `${card.dataset.reportUrl}?targetType=COMMENT&targetId=${id}`;
      actions.appendChild(report);
    }
    return li;
  };

  // 원댓글이 삭제·숨김 처리돼도 답글은 남습니다. 원댓글 자리는 안내 문구로 바꾸고 답글 보기만 남깁니다
  const markDeleted = (li, message = '삭제된 댓글입니다.') => {
    li.classList.add('is-deleted');
    li.querySelector(':scope > .comment__meta')?.remove();
    li.querySelector(':scope > .comment__text')?.remove();
    li.querySelector(':scope > .comment__edit')?.remove();
    li.querySelector(':scope > .reply-form')?.remove();
    const actions = li.querySelector(':scope > .comment__actions');
    actions?.querySelector('.comment__own')?.remove();
    actions?.querySelector('.comment__report')?.remove();
    actions?.querySelector('.js-write-reply')?.remove();
    if (actions) actions.hidden = false;
    li.prepend(el('p', 'comment__deleted', message));
  };

  // 댓글 한 개 + 답글 영역(답글 N개 펼치기, 답글 쓰기)
  const buildComment = (c) => {
    const li = buildItem({ id: c.commentId, author: c.author, content: c.content, createdAt: c.createdAt }, 'comment');
    const actions = li.querySelector('.comment__actions');

    const writeBtn = button('comment__btn js-write-reply', '답글 쓰기');
    actions.prepend(writeBtn);

    const replies = el('ul', 'reply-list');
    replies.hidden = true;
    li.appendChild(replies);

    // 답글 목록은 처음엔 접어 두고, "답글 N개 보기"를 누르면 불러옵니다 (인스타그램 방식)
    const state = { count: Number(c.replyCount) || 0, loaded: false, nextPage: 0, hasMore: false };
    const toggleBtn = button('comment__btn comment__toggle', '');
    const moreBtn = button('comment__btn reply-more', '답글 더 보기');
    moreBtn.hidden = true;
    li.appendChild(moreBtn);

    // 답글 수에 맞춰 "답글 N개 보기 / 답글 숨기기 / 답글 N개 더 보기" 문구와 표시 여부를 맞춥니다
    const renderToggle = () => {
      li.dataset.replyCount = String(state.count);   // 원댓글 삭제 시 댓글 수에서 함께 빼기 위해 보관
      toggleBtn.hidden = state.count === 0;
      toggleBtn.textContent = replies.hidden ? `↳ 답글 ${state.count}개 보기` : '답글 숨기기';
      const remaining = state.count - replies.children.length;
      moreBtn.hidden = replies.hidden || !state.hasMore || remaining <= 0;
      moreBtn.textContent = `↳ 답글 ${remaining}개 더 보기`;
    };
    actions.insertBefore(toggleBtn, writeBtn.nextSibling);
    renderToggle();

    const loadReplies = async () => {
      moreBtn.disabled = true;
      try {
        const res = await request(`${card.dataset.commentBaseUrl}/${c.commentId}/replies?page=${state.nextPage}&size=${PAGE_SIZE}`);
        if (needLogin(res)) { window.location.href = loginUrl; return; }
        if (!res.ok) throw new Error(res.status);
        const data = await res.json();
        data.items
          // 펼친 뒤에 새로 쓴 답글은 이미 붙어 있으므로 다음 페이지에서 다시 오면 건너뜁니다
          .filter((r) => !replies.querySelector(`:scope > [data-id="${r.replyId}"]`))
          .forEach((r) => replies.appendChild(buildReply(r, li, state, renderToggle)));
        state.nextPage = data.page + 1;
        state.hasMore = state.nextPage < data.totalPages;
        state.loaded = true;
      } catch (e) {
        showError(li, '답글을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
      } finally {
        moreBtn.disabled = false;
        renderToggle();
      }
    };

    const openReplies = async () => {
      replies.hidden = false;
      if (!state.loaded) await loadReplies();
      renderToggle();
    };

    toggleBtn.addEventListener('click', async () => {
      if (replies.hidden) {
        await openReplies();
      } else {
        replies.hidden = true;
        renderToggle();
      }
    });
    moreBtn.addEventListener('click', loadReplies);

    writeBtn.addEventListener('click', () => openReplyForm(li, c.commentId, replies, state, openReplies, renderToggle));
    // 서버가 "삭제·숨김됐지만 답글이 남은 원댓글"로 내려준 경우 (status: DELETED / HIDDEN)
    if (c.status === 'HIDDEN') markDeleted(li, '숨겨진 댓글입니다.');
    else if (c.status === 'DELETED') markDeleted(li, '삭제된 댓글입니다.');
    return li;
  };

  const buildReply = (r, parentLi, state, renderToggle) => {
    const li = buildItem({ id: r.replyId, author: r.author, content: r.content, createdAt: r.createdAt }, 'reply');
    li.addEventListener('item-removed', () => {
      state.count = Math.max(0, state.count - 1);
      changeCount(-1);   // 댓글 수에는 답글도 포함됩니다
      // 목록에서 빠진 뒤에 문구를 다시 계산합니다
      setTimeout(() => {
        // 삭제·숨김된 원댓글 아래 답글이 하나도 안 남으면 안내 자리도 지웁니다 (새로고침해도 서버가 안 내려줌)
        if (parentLi.classList.contains('is-deleted') && state.count === 0) {
          parentLi.remove();
          refreshEmpty();
          return;
        }
        renderToggle();
      });
    });
    return li;
  };

  // 댓글 아래에 답글 입력칸을 엽니다 (한 번에 하나만)
  const openReplyForm = (li, commentId, replies, state, openReplies, renderToggle) => {
    if (li.querySelector('.reply-form')) { li.querySelector('.reply-form input').focus(); return; }
    document.querySelectorAll('.reply-form').forEach((f) => f.remove());

    const formEl = el('form', 'comment__edit reply-form');
    const field = document.createElement('input');
    field.type = 'text';
    field.maxLength = 300;
    field.placeholder = '답글 입력 (최대 300자)';
    field.setAttribute('aria-label', '답글 입력');
    const save = el('button', 'btn btn--dark btn--sm', '등록');
    save.type = 'submit';
    const cancel = button('btn btn--light btn--sm', '취소');
    formEl.append(field, save, cancel);
    li.insertBefore(formEl, replies);
    field.focus();

    cancel.addEventListener('click', () => formEl.remove());

    formEl.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      li.querySelector('.comment__error')?.remove();
      const content = field.value.trim();
      if (!content) { showError(li, '답글 내용을 입력해 주세요.'); return; }
      if (content.length > 300) { showError(li, '답글은 300자 이하로 작성해 주세요.'); return; }

      save.disabled = true;
      try {
        const res = await request(`${card.dataset.commentBaseUrl}/${commentId}/replies`, {
          method: 'POST', body: JSON.stringify({ content })
        });
        if (needLogin(res)) { window.location.href = loginUrl; return; }
        if (res.status === 400) { showError(li, '답글은 1~300자로 입력해 주세요.'); return; }
        if (res.status === 403) { showError(li, '이 댓글에는 답글을 달 수 없어요.'); return; }
        if (res.status === 404) { showError(li, '삭제된 댓글이에요.'); return; }
        if (!res.ok) throw new Error(res.status);

        const created = await res.json();
        formEl.remove();
        // 목록을 아직 안 불러왔으면 펼치면서 불러오고(방금 쓴 답글 포함), 이미 펼쳤으면 맨 아래에 붙입니다
        state.count += 1;
        changeCount(1);   // 댓글 수에는 답글도 포함됩니다
        if (state.loaded) {
          replies.appendChild(buildReply(created, li, state, renderToggle));
          replies.hidden = false;
          renderToggle();
        } else {
          await openReplies();
        }
      } catch (e) {
        showError(li, '답글을 등록하지 못했어요. 잠시 후 다시 시도해 주세요.');
      } finally {
        save.disabled = false;
      }
    });
  };

  // 댓글·답글 수정 (url: /api/comments/{id} 또는 /api/replies/{id})
  const startEdit = (li, text, actions, url) => {
    const wrap = el('form', 'comment__edit');
    const field = document.createElement('input');
    field.type = 'text';
    field.maxLength = 300;
    field.value = text.textContent;
    field.setAttribute('aria-label', '수정할 내용');
    const save = el('button', 'btn btn--dark btn--sm', '저장');
    save.type = 'submit';
    const cancel = button('btn btn--light btn--sm', '취소');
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
      if (!content) { showError(li, '내용을 입력해 주세요.'); return; }
      if (content.length > 300) { showError(li, '300자 이하로 작성해 주세요.'); return; }

      save.disabled = true;
      try {
        const res = await request(url, { method: 'PATCH', body: JSON.stringify({ content }) });
        if (needLogin(res)) { window.location.href = loginUrl; return; }
        if (res.status === 403) { showError(li, '본인이 쓴 글만 수정할 수 있어요.'); return; }
        if (res.status === 404) { showError(li, '이미 삭제된 글이에요.'); return; }
        if (res.status === 400) { showError(li, '1~300자로 입력해 주세요.'); return; }
        if (!res.ok) throw new Error(res.status);

        const data = await res.json();
        text.textContent = data.content;
        li.querySelector(':scope > .comment__error')?.remove();
        close();
      } catch (e) {
        showError(li, '수정하지 못했어요. 잠시 후 다시 시도해 주세요.');
      } finally {
        save.disabled = false;
      }
    });
  };

  // 댓글·답글 삭제. 원댓글을 지워도 답글은 남으므로 댓글 수에서는 지운 1개만 뺍니다
  const removeItem = async (li, url, kind) => {
    if (!confirm(kind === 'reply' ? '이 답글을 삭제할까요?' : '이 댓글을 삭제할까요?')) return;
    try {
      const res = await request(url, { method: 'DELETE' });
      if (needLogin(res)) { window.location.href = loginUrl; return; }
      if (res.status === 403) { showError(li, '본인이 쓴 글만 삭제할 수 있어요.'); return; }
      if (!res.ok && res.status !== 404) throw new Error(res.status);

      if (kind === 'reply') {
        li.dispatchEvent(new CustomEvent('item-removed'));   // 댓글 수 -1, 원댓글의 답글 수 -1 (buildReply)
        li.remove();
        return;
      }
      changeCount(-1);
      if ((Number(li.dataset.replyCount) || 0) > 0) {
        markDeleted(li);   // 답글이 남아 있으면 자리를 남깁니다
      } else {
        li.remove();
        refreshEmpty();
      }
    } catch (e) {
      showError(li, '삭제하지 못했어요. 잠시 후 다시 시도해 주세요.');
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
