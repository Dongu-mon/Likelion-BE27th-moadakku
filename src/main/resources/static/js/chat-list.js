/* 채팅 목록: 방 목록 조회, 더 보기, 새 메시지가 오면 목록 갱신 */
(() => {
  'use strict';

  const root = document.getElementById('chatList');
  if (!root) return;

  const list = document.getElementById('roomList');
  const emptyMsg = document.getElementById('roomEmpty');
  const moreWrap = document.getElementById('roomMoreWrap');
  const moreBtn = document.getElementById('roomMore');
  const notice = document.getElementById('chatNotice');

  const PAGE_SIZE = 20;
  const rooms = new Map();   // chatId → 방. 순서가 바뀌어도 같은 방이 두 번 보이지 않는다
  let loadedPages = 0;
  let totalPages = 0;

  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  };

  const timeText = (iso) => {
    const date = new Date(iso);
    const min = Math.floor((Date.now() - date.getTime()) / 60000);
    if (min < 1) return '방금';
    if (min < 60) return `${min}분 전`;
    if (date.toDateString() === new Date().toDateString()) return `${Math.floor(min / 60)}시간 전`;
    return `${date.getFullYear()}. ${date.getMonth() + 1}. ${date.getDate()}.`;
  };

  const render = () => {
    // 최근에 대화한 방이 위로
    const sorted = [...rooms.values()].sort((a, b) =>
      new Date(b.updatedAt) - new Date(a.updatedAt) || b.chatId - a.chatId);

    list.replaceChildren(...sorted.map((room) => {
      const link = el('a', 'room-item');
      link.href = `${root.dataset.roomPageUrl}/${room.chatId}`;   // 누르면 열릴 방 번호

      const { nickname, profileImageUrl } = room.otherUser;
      // 프로필 사진이 없으면 닉네임 첫 글자를 보여 준다
      const avatar = el('span', 'avatar', profileImageUrl ? '' : nickname.charAt(0));
      avatar.setAttribute('aria-hidden', 'true');
      if (profileImageUrl) {
        const img = el('img');
        img.src = profileImageUrl;
        img.alt = '';
        avatar.append(img);
      }
      const text = el('span', 'room-item__text');
      text.append(
        el('strong', 'room-item__name', nickname),
        el('span', 'room-item__last', room.lastMessage));
      link.append(avatar, text, el('span', 'room-item__time', timeText(room.updatedAt)));

      const li = el('li');
      li.append(link);
      return li;
    }));
    list.hidden = sorted.length === 0;
    emptyMsg.hidden = sorted.length > 0;
    moreWrap.hidden = loadedPages >= totalPages;
  };

  const load = async (page) => {
    try {
      const res = await fetch(`${root.dataset.roomsUrl}?page=${page}&size=${PAGE_SIZE}`,
        { headers: { Accept: 'application/json' } });
      if (res.redirected || res.status === 401) {   // 로그인이 풀렸을 때
        window.location.href = root.dataset.loginUrl;
        return;
      }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();
      data.items.forEach((room) => rooms.set(room.chatId, room));
      loadedPages = Math.max(loadedPages, page + 1);
      totalPages = data.totalPages;
      notice.hidden = true;
      render();
    } catch (e) {
      notice.textContent = '채팅 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.';
      notice.hidden = false;
    }
  };

  moreBtn.addEventListener('click', async () => {
    moreBtn.disabled = true;
    await load(loadedPages);
    moreBtn.disabled = false;
  });

  load(0);
  window.connectChat({
    url: root.dataset.wsUrl,
    onConnect: () => load(0),   // 끊긴 동안 온 메시지를 반영한다
    onMessage: () => load(0),   // 새 메시지가 오면 목록을 다시 가져온다
  });
})();
