/* 모아다꾸 관리자 - 회원 상태 변경 (FUNC-ADMIN-003)
 * "상태 변경" 버튼 → 모달에서 정상/정지 선택 → PATCH /api/admin/users/{userId}/status → 새로고침
 */
(function () {
  'use strict';

  const dialog = document.getElementById('status-dialog');
  if (!dialog) return;

  const form = document.getElementById('status-form');
  const target = document.getElementById('status-target');
  const select = document.getElementById('status-select');
  const errorBox = document.getElementById('status-error');
  const saveBtn = document.getElementById('status-save');
  const cancelBtn = document.getElementById('status-cancel');

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  // 서버 응답 코드별 안내 문구 (명세서 주요 오류 코드 기준)
  const ERROR_MESSAGES = {
    400: '변경할 수 없는 상태 값입니다.',
    401: '로그인이 필요합니다. 다시 로그인해 주세요.',
    403: '관리자만 변경할 수 있습니다.',
    404: '회원을 찾을 수 없습니다.',
    409: '탈퇴 회원이나 관리자 계정은 상태를 변경할 수 없습니다.',
  };

  let currentUserId = null;

  function showError(message) {
    errorBox.textContent = message;
    errorBox.hidden = false;
  }

  function openDialog(button) {
    currentUserId = button.dataset.userId;
    target.textContent = button.dataset.label;
    // 현재 상태와 반대 값을 기본 선택 (정상 → 정지, 정지 → 정상)
    select.value = button.dataset.status === 'SUSPENDED' ? 'ACTIVE' : 'SUSPENDED';
    errorBox.hidden = true;
    saveBtn.disabled = false;
    dialog.showModal();
  }

  document.querySelectorAll('.js-status-open').forEach(function (button) {
    button.addEventListener('click', function () { openDialog(button); });
  });

  cancelBtn.addEventListener('click', function () { dialog.close(); });

  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    if (!currentUserId) return;

    const headers = { 'Content-Type': 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    saveBtn.disabled = true;
    try {
      const response = await fetch('/api/admin/users/' + currentUserId + '/status', {
        method: 'PATCH',
        headers: headers,
        body: JSON.stringify({ status: select.value }),
      });

      if (response.ok) {
        location.reload(); // 목록의 상태 칩을 최신 값으로 다시 그림
        return;
      }
      showError(ERROR_MESSAGES[response.status] || '상태 변경에 실패했습니다. 잠시 후 다시 시도해 주세요.');
    } catch (e) {
      showError('서버에 연결할 수 없습니다.');
    } finally {
      saveBtn.disabled = false;
    }
  });
})();
