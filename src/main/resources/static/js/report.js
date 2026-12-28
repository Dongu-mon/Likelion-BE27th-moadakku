/* 신고 접수(SCR-REPORT-001): 사유 선택, 기타 상세 내용, 접수 요청 */
(() => {
  'use strict';

  const form = document.getElementById('reportForm');
  if (!form) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const detail = document.getElementById('reportDetail');
  const content = document.getElementById('reportContent');
  const count = document.getElementById('reportCount');
  const error = document.getElementById('reportError');
  const submit = document.getElementById('reportSubmit');
  const done = document.getElementById('reportDone');
  const targetLabel = form.dataset.targetLabel || '대상';

  const selectedReason = () => form.querySelector('input[name="reason"]:checked')?.value;

  const showError = (message) => {
    error.textContent = message;
    error.hidden = !message;
  };

  // "기타"일 때만 상세 내용 입력칸을 보여 줍니다
  const syncDetail = () => {
    const etc = selectedReason() === 'ETC';
    detail.hidden = !etc;
    if (etc) content.focus();
    showError('');
  };
  form.querySelectorAll('input[name="reason"]').forEach((r) => r.addEventListener('change', syncDetail));

  content.addEventListener('input', () => { count.textContent = content.value.length; });

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const reason = selectedReason();
    const text = content.value.trim();

    if (!reason) { showError('신고 사유를 선택해 주세요.'); return; }
    if (reason === 'ETC' && !text) { showError('기타 사유는 상세 내용을 입력해 주세요.'); content.focus(); return; }
    if (text.length > 500) { showError('상세 내용은 500자 이하로 입력해 주세요.'); return; }

    const headers = { Accept: 'application/json', 'Content-Type': 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    submit.disabled = true;
    showError('');
    try {
      const res = await fetch(form.dataset.apiUrl, {
        method: 'POST',
        headers,
        // 기타가 아니면 상세 내용은 보내지 않습니다 (명세: content 선택)
        body: JSON.stringify({ reason, content: reason === 'ETC' ? text : null }),
      });

      if (res.redirected || res.status === 401) { window.location.href = form.dataset.loginUrl; return; }
      if (res.status === 409) { showError(`이미 신고한 ${targetLabel}입니다.`); return; }
      if (res.status === 404) { showError('삭제됐거나 볼 수 없는 대상이에요.'); return; }
      if (res.status === 403) { showError('신고할 수 없는 대상이에요.'); return; }
      if (res.status === 400) { showError('입력 내용을 확인해 주세요. 본인이 작성한 글은 신고할 수 없어요.'); return; }
      if (!res.ok) throw new Error(res.status);

      form.hidden = true;
      done.hidden = false;
    } catch (err) {
      showError('신고를 접수하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      submit.disabled = false;
    }
  });
})();
