/* 구독 해지: 한 번 더 확인한 뒤 요청하고 화면을 새로 고차ㅣㅁ*/
(() => {
  'use strict';

  const button = document.getElementById('cancelButton');
  if (!button) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  button.addEventListener('click', async () => {
    if (!window.confirm('구독을 해지할까요? 결제한 기간이 끝날 때까지는 계속 이용할 수 있어요.')) return;

    button.disabled = true;   // 두 번 눌리지 않게
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
      const res = await fetch(button.dataset.cancelUrl, { method: 'POST', headers });
      if (res.redirected || res.status === 401) {
        window.location.href = button.dataset.loginUrl;
        return;
      }
      if (!res.ok) throw new Error(res.status);
      window.location.reload();
    } catch (e) {
      alert('해지하지 못했어요. 잠시 후 다시 시도해 주세요.');
      button.disabled = false;
    }
  });
})();
