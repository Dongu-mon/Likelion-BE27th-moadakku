/* 아이디 찾기 화면 (SCR-MEMBER-006)
 * 1) POST /api/auth/login-id-recovery/requests  { email }                       → { verificationId, expiresIn }
 * 2) POST /api/auth/login-id-recovery/verify    { email, verificationId, code } → { loginId, kakaoAccount }
 */
(() => {
  'use strict';

  const form = document.getElementById('findIdForm');
  const API = form.dataset.api; // /api/auth

  const $ = (id) => document.getElementById(id);
  const el = {
    email: $('email'), code: $('code'),
    btnSendCode: $('btnSendCode'), btnVerifyCode: $('btnVerifyCode'),
    btnSubmit: $('btnSubmit'), btnGoLogin: $('btnGoLogin'), resultBox: $('resultBox'), codeTimer: $('codeTimer'),
  };

  const RE = {
    email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
    code: /^[0-9]{6}$/,
  };

  // 서버 오류 응답 { code } → 안내 문구 (EmailVerificationExceptionHandler 기준)
  const ERRORS = {
    ACCOUNT_NOT_FOUND: '가입된 이메일이 아니에요. 이메일을 다시 확인해 주세요.',
    RESEND_TOO_SOON: '잠시 후 다시 요청해 주세요.',
    EMAIL_SEND_FAILED: '메일 발송에 실패했어요. 잠시 후 다시 시도해 주세요.',
    ATTEMPT_LIMIT_EXCEEDED: '인증 시도 횟수를 초과했어요. 코드를 다시 발송해 주세요.',
    INVALID_CODE: '인증코드가 올바르지 않아요.',
    VERIFICATION_EXPIRED: '인증 시간이 만료됐어요. 코드를 다시 발송해 주세요.',
    VERIFICATION_NOT_FOUND: '인증 요청을 찾을 수 없어요. 코드를 다시 발송해 주세요.',
    INVALID_VERIFICATION: '유효하지 않은 인증 요청이에요. 코드를 다시 발송해 주세요.',
    ALREADY_VERIFIED: '이미 인증된 요청이에요. 코드를 다시 발송해 주세요.',
    ALREADY_USED: '이미 사용된 인증이에요. 코드를 다시 발송해 주세요.',
  };

  const DEFAULT_INFO = '인증 후 가입한 아이디를 확인할 수 있어요.';
  const state = { verificationId: null, done: false };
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

  function setResult(html, ok) {
    el.resultBox.innerHTML = html;
    el.resultBox.classList.toggle('is-ok', !!ok);
  }

  function escapeHtml(s) {
    return String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }

  /* ---------- 타이머 (5분) ---------- */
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
        stopTimer();
        el.btnVerifyCode.disabled = true;
        setMsg('code', '인증 시간이 만료됐어요. 코드를 다시 발송해 주세요.', 'error');
        return;
      }
      el.codeTimer.textContent = `남은 시간 ${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
      left -= 1;
    };
    tick();
    timerId = setInterval(tick, 1000);
  }

  function resetVerification() {
    stopTimer();
    state.verificationId = null;
    el.code.value = '';
    el.code.disabled = true;
    el.btnVerifyCode.disabled = true;
    setMsg('code', '');
    setResult(DEFAULT_INFO, false);
  }

  el.email.addEventListener('input', () => {
    if (state.done) return;
    resetVerification();
    setMsg('email', '');
  });

  /* ---------- 1) 코드 발송 ---------- */
  el.btnSendCode.addEventListener('click', async () => {
    const email = el.email.value.trim();
    if (!RE.email.test(email)) return setMsg('email', '올바른 이메일 주소를 입력해 주세요.', 'error');

    el.btnSendCode.disabled = true;
    try {
      const res = await postJson('/login-id-recovery/requests', { email });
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
      el.btnSendCode.disabled = false;
    }
  });

  /* ---------- 2) 코드 확인 → 아이디 표시 ---------- */
  async function verify() {
    if (state.done) return;
    const code = el.code.value.trim();
    if (state.verificationId == null) return setMsg('code', '먼저 인증코드를 발송해 주세요.', 'error');
    if (!RE.code.test(code)) return setMsg('code', '숫자 6자리를 입력해 주세요.', 'error');

    el.btnVerifyCode.disabled = true;
    el.btnSubmit.disabled = true;
    const requestedId = state.verificationId;
    try {
      const res = await postJson('/login-id-recovery/verify', {
        email: el.email.value.trim(),
        verificationId: state.verificationId,
        code,
      });
      const data = await readJson(res);
      // 기다리는 동안 만료되거나 코드를 다시 받았으면 이전 요청의 응답은 무시
      if (state.verificationId !== requestedId) return;
      if (!res.ok) {
        // 시도 횟수를 넘긴 코드는 더 쓸 수 없으므로 타이머를 멈추고 확인 버튼을 끈 채로 둠
        const limitExceeded = data.code === 'ATTEMPT_LIMIT_EXCEEDED';
        if (limitExceeded) stopTimer();
        el.btnVerifyCode.disabled = limitExceeded;
        return setMsg('code', ERRORS[data.code] || '인증에 실패했어요. 다시 시도해 주세요.', 'error');
      }

      // 성공: 입력 잠그고 결과 표시
      stopTimer();
      state.done = true;
      el.email.readOnly = true;
      el.code.disabled = true;
      el.btnSendCode.disabled = true;
      setMsg('code', '이메일 인증이 완료됐어요.', 'ok');

      if (data.kakaoAccount) {
        setResult('카카오로 가입한 계정이라 아이디가 없어요.<br>로그인 화면에서 <strong>카카오로 시작하기</strong>를 이용해 주세요.', true);
      } else {
        setResult('가입한 아이디는 <strong>' + escapeHtml(data.loginId) + '</strong> 입니다.', true);
      }
      el.btnSubmit.hidden = true;
      el.btnGoLogin.hidden = false;
    } catch (e) {
      el.btnVerifyCode.disabled = false;
      setMsg('code', '인증에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    } finally {
      if (!state.done) el.btnSubmit.disabled = false;
    }
  }

  el.btnVerifyCode.addEventListener('click', verify);
  form.addEventListener('submit', (ev) => { ev.preventDefault(); verify(); });
})();
