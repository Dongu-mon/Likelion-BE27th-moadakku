/* 1:1 채팅: 이전 대화 조회, 실시간 송수신, 읽음 표시 */
(() => {
  'use strict';

  const root = document.getElementById('chatRoom');
  if (!root) return;

  const box = document.getElementById('messageBox');
  const list = document.getElementById('messageList');
  const emptyMsg = document.getElementById('messageEmpty');
  const moreWrap = document.getElementById('messageMoreWrap');
  const moreBtn = document.getElementById('messageMore');
  const notice = document.getElementById('chatNotice');

  const chatId = Number(root.dataset.chatId);
  const myId = Number(root.dataset.userId);
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const messages = new Map();   // messageId → 메시지. 같은 메시지가 두 번 와도 한 번만 보인다
  let beforeMessageId = null;

  const showNotice = (text) => {
    notice.textContent = text;
    notice.hidden = !text;
  };

  /* ---------- 화면 그리기 ---------- */
  // textContent를 쓰면 메시지에 HTML이 있어도 글자로만 보인다
  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  };

  const dateText = (date) =>
    date.toLocaleDateString('ko-KR', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' });
  const timeText = (date) =>
    date.toLocaleTimeString('ko-KR', { hour: 'numeric', minute: '2-digit' });

  const render = () => {
    const sorted = [...messages.values()].sort((a, b) => a.messageId - b.messageId);
    // "읽음"은 상대가 읽은 내 메시지 중 마지막 하나에만 붙인다
    const lastRead = sorted.findLast((message) => message.senderId === myId && message.read);

    let previousDate = '';
    const nodes = [];
    sorted.forEach((message) => {
      const date = new Date(message.createdAt);
      if (dateText(date) !== previousDate) {
        previousDate = dateText(date);
        nodes.push(el('li', 'message-date', previousDate));
      }

      const mine = message.senderId === myId;   // 내가 보낸 메시지인지
      const time = (message === lastRead ? '읽음 · ' : '') + timeText(date);
      const li = el('li', mine ? 'message message--mine' : 'message');
      li.append(el('p', 'message__text', message.content), el('span', 'message__time', time));
      // 상대가 보낸 메시지는 신고할 수 있습니다 (SCR-REPORT-001, target_type=CHAT_MSG)
      if (!mine && root.dataset.reportUrl) {
        const report = el('a', 'message__report', '신고');
        report.href = `${root.dataset.reportUrl}?targetType=CHAT_MSG&targetId=${message.messageId}`;
        report.setAttribute('aria-label', '이 메시지 신고');
        li.append(report);
      }
      nodes.push(li);
    });

    list.replaceChildren(...nodes);
    emptyMsg.hidden = sorted.length > 0;
    moreWrap.hidden = beforeMessageId === null;
  };

  const scrollToBottom = () => { box.scrollTop = box.scrollHeight; };

  /* ---------- 서버에서 대화 가져오기 ---------- */
  const fetchMessages = async (before) => {
    const query = before === null ? '' : `?beforeMessageId=${before}`;
    const res = await fetch(root.dataset.messagesUrl + query, { headers: { Accept: 'application/json' } });
    if (res.redirected || res.status === 401) {   // 로그인이 풀렸을 때
      window.location.href = root.dataset.loginUrl;
      return null;
    }
    if (!res.ok) throw new Error(res.status);
    return res.json();
  };

  // 화면을 보고 있을 때만 읽음 처리한다
  const markAsRead = () => {
    if (document.hidden) return;
    fetch(root.dataset.readUrl, { method: 'PATCH', headers: { [csrfHeader]: csrfToken } })
      // 헤더 알림 수 갱신
      .then((res) => { if (res.ok) document.dispatchEvent(new CustomEvent('notification:read')); })
      .catch(() => {});
  };

  // 최근 대화 불러오기
  const loadLatest = async () => {
    try {
      const data = await fetchMessages(null);
      if (!data) return;
      // 다시 연결됐을 때 중간이 비지 않도록, 새로 받은 것보다 오래된 대화는 비운다
      const oldestId = data.items[0]?.messageId ?? 0;
      [...messages.keys()].filter((id) => id < oldestId).forEach((id) => messages.delete(id));

      data.items.forEach((message) => messages.set(message.messageId, message));
      beforeMessageId = data.beforeMessageId;
      showNotice('');
      render();
      scrollToBottom();
      markAsRead();
    } catch (e) {
      showNotice('대화를 불러오지 못했어요. 새로고침해 주세요.');
    }
  };

  // 이전 대화 보기
  moreBtn.addEventListener('click', async () => {
    moreBtn.disabled = true;
    try {
      const data = await fetchMessages(beforeMessageId);
      if (!data) return;
      data.items.forEach((message) => messages.set(message.messageId, message));
      beforeMessageId = data.beforeMessageId;
      const fromBottom = box.scrollHeight - box.scrollTop;   // 보던 위치 기억
      render();
      box.scrollTop = box.scrollHeight - fromBottom;
    } catch (e) {
      showNotice('이전 대화를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      moreBtn.disabled = false;
    }
  });

  loadLatest();

  /* ---------- 실시간 송수신 ---------- */
  const state = document.getElementById('chatState');
  const form = document.getElementById('messageForm');   // 보낼 수 없는 대화면 없다
  const input = document.getElementById('messageInput');
  const sendBtn = document.getElementById('messageSend');
  const SESSION_REFRESH_MS = 5 * 60 * 1000;
  let lastSent = '';
  let lastRefreshAt = Date.now();

  const isAtBottom = () => box.scrollHeight - box.scrollTop - box.clientHeight < 80;

  const client = window.connectChat({
    url: root.dataset.wsUrl,
    onConnect: () => {
      state.textContent = '';
      if (sendBtn) sendBtn.disabled = false;
      loadLatest();   // 연결되기 전이나 끊긴 동안 온 메시지를 채운다
    },
    onMessage: (message) => {
      if (message.chatId !== chatId) return;   // 다른 방의 메시지
      const mine = message.senderId === myId;
      const follow = mine || isAtBottom();     // 옛날 대화를 보는 중이면 화면을 내리지 않는다
      messages.set(message.messageId, message);
      render();
      if (follow) scrollToBottom();
      if (!mine) markAsRead();
    },
    onRead: (event) => {
      if (event.chatId !== chatId) return;
      messages.forEach((message) => { if (message.senderId === myId) message.read = true; });
      render();
    },
    onError: (text) => {
      showNotice(text);
      if (input && !input.value) input.value = lastSent;   // 못 보낸 내용을 되돌려 준다
    },
    onDisconnect: () => {
      state.textContent = '연결 중…';
      if (sendBtn) sendBtn.disabled = true;
    },
  });

  form?.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const content = input.value.trim();
    if (!content || !client?.connected) return;

    showNotice('');
    lastSent = content;
    client.publish({
      destination: `/app/chat/${chatId}/messages`,   // 서버로 보낼 때 앞에 붙는 주소
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ content }),
    });
    input.value = '';

    // WebSocket만 쓰면 30분 뒤 로그인이 풀리므로, 대화 중에는 가끔 HTTP 요청을 보낸다
    if (Date.now() - lastRefreshAt > SESSION_REFRESH_MS) {
      lastRefreshAt = Date.now();
      fetchMessages(null).catch(() => {});
    }
  });

  // 다른 탭을 보다가 돌아오면 읽음 처리
  document.addEventListener('visibilitychange', markAsRead);
})();
