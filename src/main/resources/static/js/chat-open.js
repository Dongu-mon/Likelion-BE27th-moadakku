/* 채팅하기 버튼: data-chat-user-id 회원과의 채팅방을 열고 그 화면으로 이동 */
(() => {
  'use strict';

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  document.querySelectorAll('[data-chat-user-id]').forEach((btn) => btn.addEventListener('click', async () => {
    btn.disabled = true;   // 두 번 눌리지 않게
    try {
      const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
      const res = await fetch(btn.dataset.roomsUrl, {
        method: 'Post',   // 채팅방 열기 API
        headers,
        body: JSON.stringify({ userId: Number(btn.dataset.chatUserId) }),
      });
      if (res.redirected || res.status === 401) {   // 로그인이 풀렸을 때
        window.location.href = btn.dataset.loginUrl;
        return;
      }
      if (!res.ok) throw new Error(res.status);

      const { chatId } = await res.json();
      window.location.href = `${btn.dataset.roomPageUrl}/${chatId}`;
    } catch (e) {
      alert('채팅을 시작하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      btn.disabled = false;
    }
  }));
})();
