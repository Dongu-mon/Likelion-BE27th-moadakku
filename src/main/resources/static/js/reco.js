// 조합 추천: 기준 문구를 누르면 JSON API로 추천을 요청하고, 저장된 결과 화면으로 이동한다
(() => {
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';
  const message = document.getElementById('recoMessage');
  const buttons = document.querySelectorAll('[data-reco-base]');
  if (!buttons.length) return;

  // 오류 코드마다 보여 줄 안내 (서버 메시지가 있으면 그것을 먼저 쓴다)
  const MESSAGES = {
    400: '조합을 만들 수 없어요. 보유 중인 문구 수를 확인해 주세요.',
    404: '고를 수 없는 문구예요. 목록을 새로고침해 주세요.',
    409: '같은 요청이 겹쳤어요. 잠시 뒤에 다시 눌러 주세요.',
    429: '오늘 무료 추천 횟수를 모두 사용했어요.',
  };

  // 같은 요청을 다시 보내도 한 번만 처리되게 하는 식별값
  const newRequestKey = () => (window.crypto?.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`);

  const show = (text) => {
    message.textContent = text;
    message.hidden = false;
  };
  const setBusy = (busy) => buttons.forEach((b) => { b.disabled = busy; });

  let busy = false;
  buttons.forEach((button) => button.addEventListener('click', async () => {
    if (busy) return;   // 빠르게 두 번 눌러도 요청은 한 번만 보낸다
    busy = true;
    setBusy(true);
    message.hidden = true;

    const headers = { 'Content-Type': 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    try {
      const res = await fetch('/api/me/recommendations/combinations', {
        method: 'POST',
        headers,
        body: JSON.stringify({ baseItemId: Number(button.dataset.recoBase), requestKey: newRequestKey() }),
      });
      if (res.redirected || res.status === 401 || res.status === 403) { window.location.href = loginUrl; return; }

      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        show(data.message || MESSAGES[res.status] || '추천을 만들지 못했어요. 잠시 뒤에 다시 시도해 주세요.');
        busy = false;
        setBusy(false);
        return;
      }
      // 성공: 저장된 결과를 보여 주는 화면으로 이동 (새로고침해도 다시 추천되지 않는다)
      window.location.href = `/recommend?session=${data.sessionId}`;
    } catch (e) {
      show('네트워크 오류가 났어요. 잠시 뒤에 다시 시도해 주세요.');
      busy = false;
      setBusy(false);
    }
  }));
})();
