/* 관리자 신고 검토·처리 (SCR-ADMIN-004): PATCH /api/admin/reports/{reportId} */
(() => {
  'use strict';

  const form = document.getElementById('handleForm');
  if (!form) return;   // 이미 처리된 신고는 폼이 없습니다

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const memo = document.getElementById('handleMemo');
  const error = document.getElementById('handleError');
  const submit = document.getElementById('handleSubmit');
  const label = form.dataset.targetLabel || '대상';

  const showError = (message) => {
    error.textContent = message;
    error.hidden = !message;
  };

  form.querySelectorAll('input[name="action"]').forEach((r) => r.addEventListener('change', () => showError('')));

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const action = form.querySelector('input[name="action"]:checked')?.value;
    if (!action) { showError('처리 방식을 선택해 주세요.'); return; }
    if (memo.value.length > 500) { showError('메모는 500자 이하로 입력해 주세요.'); return; }
    if (action === 'DELETE' && !window.confirm(`이 ${label}을(를) 삭제할까요? 되돌릴 수 없어요.`)) return;

    const headers = { Accept: 'application/json', 'Content-Type': 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    submit.disabled = true;
    showError('');
    try {
      const res = await fetch(form.dataset.url, {
        method: 'PATCH',
        headers,
        body: JSON.stringify({ action, memo: memo.value.trim() || null }),
      });
      if (res.ok) { window.location.reload(); return; }   // 처리 결과(상태·처리일·메모)를 다시 그립니다

      // 관리자 API는 오류를 {"message": "..."}로 내려 줍니다 (예: 409 이미 처리된 신고)
      const body = await res.json().catch(() => ({}));
      showError(body.message || '처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } catch (err) {
      showError('처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      submit.disabled = false;
    }
  });
})();
