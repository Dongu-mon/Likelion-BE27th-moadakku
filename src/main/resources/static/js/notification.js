/* 공통 헤더: 읽지 않은 알림 수 표시, 실시간 알림(SSE) 연결 */
(() => {
  'use strict';

  const bell = document.getElementById('notificationBell');
  if (!bell) return;

  const badge = document.getElementById('notificationBadge');
  const apiUrl = bell.dataset.apiUrl;

  // 서버는 알림 유형을 이벤트 이름으로 보낸다. NotificationTypeCode 와 같게 맞춘다
  const TYPES = ['LIKE', 'COMMENT', 'REPLY', 'FOLLOW', 'CHAT', 'SUBSCRIBE',
    'SUBSCRIPTION_EXPIRE', 'PAYMENT_FAIL', 'REFUND', 'WEEKLY_SLEEP_RECO'];

  const showCount = (count) => {
    badge.textContent = count > 99 ? '99+' : String(count);
    badge.hidden = count === 0;
    bell.setAttribute('aria-label', count > 0 ? `알림, 읽지 않은 알림 ${count}개` : '알림');
  };

  const refreshCount = async () => {
    try {
      const res = await fetch(`${apiUrl}?size=1`, { headers: { Accept: 'application/json' } });
      if (!res.ok) return;
      const data = await res.json();
      showCount(data.unreadCount);
    } catch (e) {
      // 숫자를 못 불러와도 화면의 다른 기능은 그대로 쓸 수 있게 둔다
    }
  };

  // 숫자를 새로 불러오고, 알림함이 열려 있으면 목록도 갱신하게 알린다
  const refresh = () => {
    refreshCount();
    document.dispatchEvent(new CustomEvent('notification:changed'));
  };

  let source = null;

  const connect = () => {
    if (source) return;
    source = new EventSource(`${apiUrl}/stream`);
    // 처음 연결될 때와 끊겼다 다시 연결될 때마다 온다. 끊긴 동안 온 알림도 이때 반영된다
    source.addEventListener('connect', refresh);
    TYPES.forEach((type) => source.addEventListener(type, refresh));
  };

  const disconnect = () => {
    if (!source) return;
    source.close();
    source = null;
  };

  // 브라우저는 한 사이트에 동시에 6개까지만 연결한다. 탭을 많이 열어도 막히지 않게 보고 있는 탭만 연결한다
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) disconnect(); else connect();
  });

  // 알림함에서 읽음 처리하면 숫자를 다시 불러온다
  document.addEventListener('notification:read', refreshCount);

  refreshCount();
  if (!document.hidden) connect();
})();
