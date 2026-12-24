/* 채팅 WebSocket(STOMP) 연결. 끊기면 3초 뒤 자동으로 다시 연결합니다. */
(() => {
  'use strict';

  window.connectChat = ({ url, onConnect, onMessage, onRead, onError, onDisconnect }) => {
    // 라이브러리를 받지 못해도 이전 대화는 볼 수 있어야 한다
    if (!window.StompJs) {
      onDisconnect?.();
      return null;
    }

    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const client = new window.StompJs.Client({
      brokerURL: `${protocol}//${window.location.host}${url}`,
      reconnectDelay: 3000,
      onConnect: () => {
        client.subscribe('/user/queue/chat', (frame) => onMessage?.(JSON.parse(frame.body)));
        client.subscribe('/user/queue/read', (frame) => onRead?.(JSON.parse(frame.body)));
        client.subscribe('/user/queue/errors', (frame) => onError?.(JSON.parse(frame.body).message));
        onConnect?.();
      },
      onWebSocketClose: () => onDisconnect?.(),
    });
    client.activate();
    return client;
  };
})();
