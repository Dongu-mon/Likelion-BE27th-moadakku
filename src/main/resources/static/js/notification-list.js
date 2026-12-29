/* 알림함: 탭, 목록, 더 보기, 읽음 처리 */
(() => {
  'use strict';

  const box = document.getElementById('notificationBox');
  if (!box) return;

  const { apiUrl, pageUrl, loginUrl } = box.dataset;
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const list = document.getElementById('notificationList');
  const emptyMsg = document.getElementById('notificationEmpty');
  const errorBox = document.getElementById('notificationError');
  const moreWrap = document.getElementById('notificationMoreWrap');
  const moreBtn = document.getElementById('notificationMore');
  const readAllBtn = document.getElementById('readAll');
  const tabs = Array.from(box.querySelectorAll('.noti__tab'));

  const PAGE_SIZE = 20;
  let category = '';
  let nextPage = 0;

  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;   // textContent 만 사용 → 닉네임이 HTML 로 해석되지 않음
    return node;
  };

  // 화면 설계서 표기: 방금, 12분 전, 1시간 전, 어제, 12월 10일
  const timeText = (iso) => {
    const date = new Date(iso);
    const now = new Date();
    const min = Math.floor((now - date) / 60000);
    if (min < 1) return '방금';
    if (min < 60) return `${min}분 전`;
    if (date.toDateString() === now.toDateString()) return `${Math.floor(min / 60)}시간 전`;

    const yesterday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 1);
    if (date.toDateString() === yesterday.toDateString()) return '어제';

    const monthDay = `${date.getMonth() + 1}월 ${date.getDate()}일`;
    return date.getFullYear() === now.getFullYear() ? monthDay : `${date.getFullYear()}년 ${monthDay}`;
  };

  // 보낸 회원의 프로필 사진. 사진이 없거나 시스템 알림이면 기본 아이콘
  const personIcon = (imageUrl) => {
    const icon = el('span', 'avatar');
    icon.setAttribute('aria-hidden', 'true');
    if (imageUrl) {
      const img = el('img');
      img.src = imageUrl;
      img.alt = '';
      icon.appendChild(img);
      return icon;
    }
    // 고정된 그림이라 innerHTML 을 써도 안전하다
    icon.innerHTML = '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"'
      + ' stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">'
      + '<circle cx="12" cy="8" r="4"/><path d="M5 20c0-3.9 3.1-6 7-6s7 2.1 7 6"/></svg>';
    return icon;
  };

  const buildItem = (n) => {
    const li = el('li');
    li.dataset.id = n.notificationId;

    const link = el('a', 'noti__item');
    link.href = `${pageUrl}/${n.notificationId}/target`;   // 서버가 작품·프로필 등 알맞은 화면으로 보낸다

    const text = el('span', 'noti__text', n.content);
    if (!n.isRead) {
      link.classList.add('is-unread');
      const dot = el('span', 'noti__dot');
      dot.setAttribute('role', 'img');
      dot.setAttribute('aria-label', '읽지 않음');
      text.appendChild(dot);
    }

    link.append(personIcon(n.senderProfileImageUrl), text, el('time', 'noti__time', timeText(n.createdAt)));
    li.appendChild(link);
    return li;
  };

  const findItem = (id) => list.querySelector(`li[data-id="${id}"]`);

  const showRead = (li) => {
    li.querySelector('.noti__item').classList.remove('is-unread');
    li.querySelector('.noti__dot')?.remove();
  };

  const fetchPage = async (page) => {
    const params = new URLSearchParams({ page, size: PAGE_SIZE });
    if (category) params.set('category', category);
    const res = await fetch(`${apiUrl}?${params}`, { headers: { Accept: 'application/json' } });
    if (res.status === 401) { window.location.href = loginUrl; return null; }
    if (!res.ok) throw new Error(res.status);
    return res.json();
  };

  const showResult = (data) => {
    errorBox.hidden = true;
    emptyMsg.hidden = list.children.length > 0;
    moreWrap.hidden = nextPage >= data.totalPages;
  };

  /* ---------- 첫 페이지: 처음 열 때, 탭을 바꿀 때, 새 알림이 왔을 때 ---------- */
  const loadFirst = async () => {
    const requested = category;
    try {
      const data = await fetchPage(0);
      if (!data || requested !== category) return;   // 기다리는 동안 탭을 바꿨으면 버린다

      // 이미 보이던 알림과 이어지면 위에 끼워 넣고, 아니면 목록을 새로 그린다
      const connected = data.items.some((n) => findItem(n.notificationId));
      if (!connected) { list.replaceChildren(); nextPage = 1; }
      data.items.forEach((n) => findItem(n.notificationId)?.remove());
      list.prepend(...data.items.map(buildItem));
      showResult(data);
    } catch (e) {
      // 이미 보이는 목록이 있으면 그대로 두고, 비어 있을 때만 실패를 알린다
      if (requested === category && list.children.length === 0) {
        emptyMsg.hidden = true;
        errorBox.hidden = false;
      }
    }
  };

  /* ---------- 더 보기 ---------- */
  moreBtn.addEventListener('click', async () => {
    const requested = category;
    moreBtn.disabled = true;
    try {
      const data = await fetchPage(nextPage);
      if (!data || requested !== category) return;
      nextPage += 1;
      // 그 사이 새 알림이 와서 한 칸씩 밀렸으면 같은 알림이 또 올 수 있다
      list.append(...data.items.filter((n) => !findItem(n.notificationId)).map(buildItem));
      showResult(data);
    } catch (e) {
      alert('알림을 더 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      moreBtn.disabled = false;
    }
  });

  /* ---------- 탭 ---------- */
  tabs.forEach((tab) => tab.addEventListener('click', () => {
    if (tab.dataset.category === category) return;
    category = tab.dataset.category;
    tabs.forEach((t) => t.setAttribute('aria-pressed', String(t === tab)));
    list.replaceChildren();
    emptyMsg.hidden = true;
    errorBox.hidden = true;
    moreWrap.hidden = true;
    loadFirst();
  }));

  /* ---------- 읽음 처리 ---------- */
  const patch = (url) => {
    const headers = { Accept: 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    return fetch(url, { method: 'PATCH', headers });
  };

  const markAsRead = async (li) => {
    try {
      const res = await patch(`${apiUrl}/${li.dataset.id}/read`);
      if (!res.ok) return;
      showRead(li);
      document.dispatchEvent(new CustomEvent('notification:read'));
    } catch (e) {
      // 읽음 처리에 실패해도 화면 이동은 막지 않는다
    }
  };

  list.addEventListener('click', async (ev) => {
    const link = ev.target.closest('.noti__item');
    if (!link || !link.classList.contains('is-unread')) return;

    const li = link.closest('li');
    // 새 탭으로 여는 클릭이면 이동은 브라우저에 맡긴다
    if (ev.ctrlKey || ev.metaKey || ev.shiftKey) { markAsRead(li); return; }

    // 먼저 이동하면 다음 화면의 숫자가 줄기 전 값일 수 있어서 읽음 처리를 기다린다
    ev.preventDefault();
    await markAsRead(li);
    window.location.href = link.href;
  });

  readAllBtn.addEventListener('click', async () => {
    readAllBtn.disabled = true;
    try {
      const res = await patch(`${apiUrl}/read-all`);
      if (res.status === 401) { window.location.href = loginUrl; return; }
      if (!res.ok) throw new Error(res.status);
      Array.from(list.children).forEach(showRead);
      document.dispatchEvent(new CustomEvent('notification:read'));
    } catch (e) {
      alert('읽음 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      readAllBtn.disabled = false;
    }
  });

  document.getElementById('notificationRetry').addEventListener('click', loadFirst);
  // 헤더(notification.js)가 새 알림을 받거나 다시 연결되면 알려 준다
  document.addEventListener('notification:changed', loadFirst);

  loadFirst();
})();
