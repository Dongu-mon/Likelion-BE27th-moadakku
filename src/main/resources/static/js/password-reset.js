/* 비밀번호 재설정 화면 (SCR-MEMBER-007)
 * 1) POST /api/auth/password-resets/requests { loginId, email }                         → { verificationId, expiresIn }
 * 2) POST /api/auth/password-resets/verify   { loginId, email, verificationId, code }   → { verified, verificationId }
 *    (서버가 세션에 재설정 승인 정보를 저장 → 같은 브라우저에서만 3단계 가능)
 * 3) POST /api/auth/password-resets/confirm  { loginId, email, verificationId, newPassword, passwordConfirm } → 204
 */
(() => {
  'use strict';

  const form = document.getElementById('resetForm');
  const API = form.dataset.api;            // /api/auth
  const LOGIN_URL = form.dataset.loginUrl; // /auth/login

  const $ = (id) => document.getElementById(id);
  const el = {
    loginId: $('loginId'), email: $('email'), code: $('code'),
    newPassword: $('newPassword'), passwordConfirm: $('passwordConfirm'),
    btnSendCode: $('btnSendCode'), btnVerifyCode: $('btnVerifyCode'), btnSubmit: $('btnSubmit'),
    formError: $('formError'), formNotice: $('formNotice'), codeTimer: $('codeTimer'),
  };

  // 서버 검증 규칙(AccountRecoveryRequestDto)과 동일
  const RE = {
    loginId: /^[a-z0-9]{4,20}$/,
    email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
    code: /^[0-9]{6}$/,
    password: /^(?=.*[a-zA-Z])(?=.*[0-9])(?=.*[!@#$%^&*])[a-zA-Z0-9!@#$%^&*]{8,20}$/,
  };

  const ERRORS = {
    ACCOUNT_NOT_FOUND: '아이디와 이메일이 일치하는 회원이 없어요. 카카오로 가입한 계정은 비밀번호 재설정 대상이 아니에요.',
    RESEND_TOO_SOON: '잠시 후 다시 요청해 주세요.',
    EMAIL_SEND_FAILED: '메일 발송에 실패했어요. 잠시 후 다시 시도해 주세요.',
    ATTEMPT_LIMIT_EXCEEDED: '인증 시도 횟수를 초과했어요. 코드를 다시 발송해 주세요.',
    INVALID_CODE: '인증코드가 올바르지 않아요.',
    VERIFICATION_EXPIRED: '인증 시간이 만료됐어요. 코드를 다시 발송해 주세요.',
    VERIFICATION_NOT_FOUND: '인증 요청을 찾을 수 없어요. 코드를 다시 발송해 주세요.',
    INVALID_VERIFICATION: '유효하지 않은 인증 요청이에요. 코드를 다시 발송해 주세요.',
    ALREADY_VERIFIED: '이미 인증된 요청이에요. 코드를 다시 발송해 주세요.',
    ALREADY_USED: '이미 사용된 인증이에요. 코드를 다시 발송해 주세요.',
    PASSWORD_MISMATCH: '비밀번호가 일치하지 않아요.',
  };

  // 비밀번호 변경 단계에서 코드를 다시 받아야 하는 오류
  const RESEND_REQUIRED = ['VERIFICATION_EXPIRED', 'INVALID_VERIFICATION', 'ALREADY_USED'];

  const state = { verificationId: null, verified: false };
  let timerId = null;

  /* ---------- 공통 유틸 ---------- */
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  function postJson(path, body) {
    const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    return fetch(API + path, { method: 'POST', headers, body: JSON.stringify(body) });
  }

  async function readJson(res) {
    try { return await res.json(); } catch (e) { return {}; }
  }

  function setMsg(name, text, type) {
    const m = $('msg-' + name);
    m.textContent = text || '';
    m.className = 'msg' + (type ? ' is-' + type : '');
    const input = el[name];
    if (input) {
      input.classList.toggle('is-error', type === 'error');
      input.classList.toggle('is-ok', type === 'ok');
    }
  }

  function showFormError(text) {
    el.formError.textContent = text || '';
    el.formError.hidden = !text;
  }

  /* ---------- 타이머 (5분, 비밀번호 변경까지 이 시간 안에 끝내야 함) ---------- */
  // 남은 시간은 안내 문구(msg-code)와 다른 칸에 표시 (같은 칸이면 오류 안내가 1초 안에 덮임)
  function stopTimer() {
    if (timerId) { clearInterval(timerId); timerId = null; }
    el.codeTimer.textContent = '';
  }

  function startTimer(seconds) {
    stopTimer();
    let left = seconds;
    const tick = () => {
      if (left <= 0) {
        restartVerification();
        setMsg('code', '인증 시간이 만료됐어요. 코드를 다시 발송해 주세요.', 'error');
        return;
      }
      const remain = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
      el.codeTimer.textContent = state.verified
        ? `남은 시간 ${remain} 안에 비밀번호를 변경해 주세요.` : `남은 시간 ${remain}`;
      left -= 1;
    };
    tick();
    timerId = setInterval(tick, 1000);
  }

  function setPasswordEnabled(enabled) {
    el.newPassword.disabled = !enabled;
    el.passwordConfirm.disabled = !enabled;
    el.btnSubmit.disabled = !enabled;
  }

  function resetVerification() {
    stopTimer();
    state.verificationId = null;
    state.verified = false;
    el.code.value = '';
    el.code.disabled = true;
    el.btnVerifyCode.disabled = true;
    setPasswordEnabled(false);
    setMsg('code', '');
  }

  // 인증을 더 쓸 수 없을 때: 잠근 칸과 발송 버튼을 풀어 코드를 다시 받을 수 있게 함
  function restartVerification() {
    resetVerification();
    el.loginId.readOnly = false;
    el.email.readOnly = false;
    el.btnSendCode.disabled = false;
  }

  // 아이디·이메일을 바꾸면 인증을 처음부터 다시
  ['loginId', 'email'].forEach((name) => {
    el[name].addEventListener('input', () => {
      if (state.verified) return;
      resetVerification();
      setMsg(name, '');
    });
  });

  /* ---------- 1) 코드 발송 ---------- */
  el.btnSendCode.addEventListener('click', async () => {
    showFormError('');
    const loginId = el.loginId.value.trim();
    const email = el.email.value.trim();
    if (!RE.loginId.test(loginId)) return setMsg('loginId', '영문 소문자, 숫자 4~20자로 입력해 주세요.', 'error');
    setMsg('loginId', '');
    if (!RE.email.test(email)) return setMsg('email', '올바른 이메일 주소를 입력해 주세요.', 'error');

    el.btnSendCode.disabled = true;
    try {
      const res = await postJson('/password-resets/requests', { loginId, email });
      const data = await readJson(res);
      if (!res.ok) {
        return setMsg('email', ERRORS[data.code] || '코드 발송에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
      }
      resetVerification();
      state.verificationId = data.verificationId;
      el.code.disabled = false;
      el.btnVerifyCode.disabled = false;
      el.code.focus();
      setMsg('email', '인증코드를 발송했어요. 메일함을 확인해 주세요.', 'ok');
      startTimer(Number(data.expiresIn) || 300);
    } catch (e) {
      setMsg('email', '코드 발송에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    } finally {
      if (!state.verified) el.btnSendCode.disabled = false;
    }
  });

  /* ---------- 2) 코드 확인 ---------- */
  el.btnVerifyCode.addEventListener('click', async () => {
    const code = el.code.value.trim();
    if (state.verificationId == null) return setMsg('code', '먼저 인증코드를 발송해 주세요.', 'error');
    if (!RE.code.test(code)) return setMsg('code', '숫자 6자리를 입력해 주세요.', 'error');

    el.btnVerifyCode.disabled = true;
    const requestedId = state.verificationId;
    try {
      const res = await postJson('/password-resets/verify', {
        loginId: el.loginId.value.trim(),
        email: el.email.value.trim(),
        verificationId: state.verificationId,
        code,
      });
      const data = await readJson(res);
      // 기다리는 동안 만료되거나 코드를 다시 받았으면 이전 요청의 응답은 무시
      if (state.verificationId !== requestedId) return;
      if (!res.ok || !data.verified) {
        // 시도 횟수를 넘긴 코드는 더 쓸 수 없으므로 타이머를 멈추고 확인 버튼을 끈 채로 둠
        const limitExceeded = data.code === 'ATTEMPT_LIMIT_EXCEEDED';
        if (limitExceeded) stopTimer();
        el.btnVerifyCode.disabled = limitExceeded;
        return setMsg('code', ERRORS[data.code] || '인증에 실패했어요. 다시 시도해 주세요.', 'error');
      }

      // 인증 성공: 아이디·이메일 잠그고 비밀번호 입력 열기 (타이머는 계속 진행)
      state.verified = true;
      state.verificationId = data.verificationId ?? state.verificationId;
      el.loginId.readOnly = true;
      el.email.readOnly = true;
      el.code.disabled = true;
      el.btnSendCode.disabled = true;
      setPasswordEnabled(true);
      setMsg('code', '이메일 인증이 완료됐어요.', 'ok');
      el.newPassword.focus();
    } catch (e) {
      el.btnVerifyCode.disabled = false;
      setMsg('code', '인증에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    }
  });

  /* ---------- 비밀번호 실시간 검사 ---------- */
  function validateConfirm() {
    const c = el.passwordConfirm.value;
    if (!c) return setMsg('passwordConfirm', '');
    if (c !== el.newPassword.value) setMsg('passwordConfirm', '비밀번호가 일치하지 않아요.', 'error');
    else setMsg('passwordConfirm', '비밀번호가 일치해요.', 'ok');
  }

  el.newPassword.addEventListener('input', () => {
    const pw = el.newPassword.value;
    if (!pw) setMsg('newPassword', '');
    else if (!RE.password.test(pw)) setMsg('newPassword', '영문, 숫자, 특수문자(!@#$%^&*)를 모두 포함해 8~20자로 입력해 주세요.', 'error');
    else setMsg('newPassword', '사용할 수 있는 비밀번호예요.', 'ok');
    validateConfirm();
  });
  el.passwordConfirm.addEventListener('input', validateConfirm);

  /* ---------- 3) 비밀번호 변경 ---------- */
  form.addEventListener('submit', async (ev) => {
    ev.preventDefault();
    showFormError('');

    if (!state.verified) return showFormError('먼저 이메일 인증을 완료해 주세요.');
    if (!RE.password.test(el.newPassword.value)) {
      el.newPassword.focus();
      return setMsg('newPassword', '영문, 숫자, 특수문자(!@#$%^&*)를 모두 포함해 8~20자로 입력해 주세요.', 'error');
    }
    if (el.newPassword.value !== el.passwordConfirm.value) {
      el.passwordConfirm.focus();
      return setMsg('passwordConfirm', '비밀번호가 일치하지 않아요.', 'error');
    }

    el.btnSubmit.disabled = true;
    try {
      const res = await postJson('/password-resets/confirm', {
        loginId: el.loginId.value.trim(),
        email: el.email.value.trim(),
        verificationId: state.verificationId,
        newPassword: el.newPassword.value,
        passwordConfirm: el.passwordConfirm.value,
      });
      if (res.status === 204 || res.ok) {
        stopTimer();
        setPasswordEnabled(false);
        el.formNotice.textContent = '비밀번호가 변경됐어요. 잠시 후 로그인 화면으로 이동합니다.';
        el.formNotice.hidden = false;
        setTimeout(() => { location.href = LOGIN_URL; }, 1500);
        return;
      }
      const data = await readJson(res);
      showFormError(ERRORS[data.code] || '비밀번호 변경에 실패했어요. 처음부터 다시 시도해 주세요.');
      // 만료 등 인증 문제면 코드를 다시 받아야 하므로 잠금을 풂
      if (RESEND_REQUIRED.includes(data.code)) restartVerification();
      el.btnSubmit.disabled = !state.verified;
    } catch (e) {
      showFormError('비밀번호 변경에 실패했어요. 잠시 후 다시 시도해 주세요.');
      el.btnSubmit.disabled = !state.verified;
    }
  });
})();
