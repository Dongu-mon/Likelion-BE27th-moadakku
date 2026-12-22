/* 회원가입 화면: 중복 확인, 이메일 인증, 폼 제출 */
(() => {
  'use strict';

  const form = document.getElementById('signupForm');
  const API = form.dataset.api;               // /api/auth
  const SIGNUP_URL = form.dataset.signupUrl;  // /auth/signup
  const LOGIN_URL = form.dataset.loginUrl;    // /auth/login

  const $ = (id) => document.getElementById(id);
  const el = {
    loginId: $('loginId'), nickname: $('nickname'),
    password: $('password'), passwordConfirm: $('passwordConfirm'),
    email: $('email'), code: $('code'), verificationId: $('verificationId'),
    btnCheckLoginId: $('btnCheckLoginId'), btnCheckNickname: $('btnCheckNickname'),
    btnSendCode: $('btnSendCode'), btnVerifyCode: $('btnVerifyCode'),
    btnSubmit: $('btnSubmit'), formError: $('formError'), codeTimer: $('codeTimer'),
  };

  // 서버 검증 규칙(SignupRequestDto)과 동일하게 맞춘 정규식
  const RE = {
    loginId: /^[a-z0-9]{4,20}$/,
    nickname: /^.{2,20}$/,
    password: /^(?=.*[a-zA-Z])(?=.*[0-9])(?=.*[!@#$%^&*])[a-zA-Z0-9!@#$%^&*]{8,20}$/,
    email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
    code: /^[0-9]{6}$/,
  };

  const state = { loginIdOk: false, nicknameOk: false, emailVerified: false, verificationId: null };
  let timerId = null;

  /* ---------- 공통 유틸 ---------- */
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  function headers(extra) {
    const h = Object.assign({}, extra);
    if (csrfToken && csrfHeader) h[csrfHeader] = csrfToken;
    return h;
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

  async function readJson(res) {
    try { return await res.json(); } catch (e) { return {}; }
  }

  /* ---------- 아이디 / 닉네임 중복 확인 ---------- */
  async function checkAvailability(kind) {
    const isLoginId = kind === 'loginId';
    const input = el[kind];
    const btn = isLoginId ? el.btnCheckLoginId : el.btnCheckNickname;
    const value = input.value.trim();

    if (!RE[kind].test(value)) {
      setMsg(kind, isLoginId ? '영문 소문자, 숫자 4~20자로 입력해 주세요.' : '닉네임은 2~20자로 입력해 주세요.', 'error');
      return;
    }

    btn.disabled = true;
    try {
      const path = isLoginId ? '/login-ids/availability?loginId=' : '/nicknames/availability?nickname=';
      const res = await fetch(API + path + encodeURIComponent(value), { headers: headers({ Accept: 'application/json' }) });
      if (!res.ok) throw new Error(res.status);
      const data = await res.json();
      state[kind + 'Ok'] = !!data.available;
      setMsg(kind,
        data.available ? (isLoginId ? '사용할 수 있는 아이디예요.' : '사용할 수 있는 닉네임이에요.')
                       : (isLoginId ? '이미 사용 중인 아이디예요.' : '이미 사용 중인 닉네임이에요.'),
        data.available ? 'ok' : 'error');
    } catch (e) {
      state[kind + 'Ok'] = false;
      setMsg(kind, '확인에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    } finally {
      btn.disabled = false;
    }
  }

  el.btnCheckLoginId?.addEventListener('click', () => checkAvailability('loginId'));
  el.btnCheckNickname.addEventListener('click', () => checkAvailability('nickname'));

  // 값을 고치면 중복 확인을 다시 받도록 초기화
  el.loginId?.addEventListener('input', () => { state.loginIdOk = false; setMsg('loginId', ''); });
  el.nickname.addEventListener('input', () => { state.nicknameOk = false; setMsg('nickname', ''); });

  /* ---------- 비밀번호 ---------- */
  function validatePassword() {
    const pw = el.password.value;
    if (!pw) return setMsg('password', '');
    if (!RE.password.test(pw)) {
      setMsg('password', '영문, 숫자, 특수문자(!@#$%^&*)를 모두 포함해 8~20자로 입력해 주세요.', 'error');
    } else {
      setMsg('password', '사용할 수 있는 비밀번호예요.', 'ok');
    }
    validateConfirm();
  }

  function validateConfirm() {
    const c = el.passwordConfirm.value;
    if (!c) return setMsg('passwordConfirm', '');
    if (c !== el.password.value) setMsg('passwordConfirm', '비밀번호가 일치하지 않아요.', 'error');
    else setMsg('passwordConfirm', '비밀번호가 일치해요.', 'ok');
  }

  el.password?.addEventListener('input', validatePassword);
  el.passwordConfirm?.addEventListener('input', validateConfirm);

  /* ---------- 이메일 인증 ---------- */
  const EMAIL_ERRORS = {
    EMAIL_ALREADY_EXISTS: SIGNUP_URL
      ? '이미 가입된 이메일이에요.'
      : '이미 가입된 이메일이에요. 기존 계정으로 로그인한 뒤 마이페이지에서 카카오 계정을 연결해 주세요.',
    RESEND_TOO_SOON: '잠시 후 다시 요청해 주세요.',
    EMAIL_SEND_FAILED: '메일 발송에 실패했어요. 잠시 후 다시 시도해 주세요.',
    ATTEMPT_LIMIT_EXCEEDED: '인증 시도 횟수를 초과했어요. 코드를 다시 발송해 주세요.',
    INVALID_CODE: '인증코드가 올바르지 않아요.',
    VERIFICATION_EXPIRED: '인증 시간이 만료됐어요. 코드를 다시 발송해 주세요.',
    VERIFICATION_NOT_FOUND: '인증 요청을 찾을 수 없어요. 코드를 다시 발송해 주세요.',
    INVALID_VERIFICATION: '유효하지 않은 인증 요청이에요. 코드를 다시 발송해 주세요.',
    ALREADY_VERIFIED: '이미 인증된 이메일이에요.',
    ALREADY_USED: '이미 사용된 인증이에요. 코드를 다시 발송해 주세요.',
  };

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
      const mm = String(Math.floor(left / 60)).padStart(1, '0');
      const ss = String(left % 60).padStart(2, '0');
      el.codeTimer.textContent = `남은 시간 ${mm}:${ss}`;
      left -= 1;
    };
    tick();
    timerId = setInterval(tick, 1000);
  }

  function resetEmailVerification() {
    stopTimer();
    state.emailVerified = false;
    state.verificationId = null;
    el.verificationId.value = '';
    el.code.value = '';
    el.code.disabled = true;
    el.btnVerifyCode.disabled = true;
    setMsg('code', '');
  }

  el.email?.addEventListener('input', () => { resetEmailVerification(); setMsg('email', ''); });

  el.btnSendCode?.addEventListener('click', async () => {
    const email = el.email.value.trim();
    if (!RE.email.test(email)) return setMsg('email', '올바른 이메일 주소를 입력해 주세요.', 'error');

    el.btnSendCode.disabled = true;
    try {
      const res = await fetch(API + '/email-verifications', {
        method: 'POST',
        headers: headers({ 'Content-Type': 'application/json', Accept: 'application/json' }),
        body: JSON.stringify({ email, purpose: 'SIGNUP' }),
      });
      const data = await readJson(res);
      if (!res.ok) {
        return setMsg('email', EMAIL_ERRORS[data.code] || '코드 발송에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
      }
      resetEmailVerification();
      state.verificationId = data.verificationId;
      el.code.disabled = false;
      el.btnVerifyCode.disabled = false;
      el.code.focus();
      setMsg('email', '인증코드를 발송했어요. 메일함을 확인해 주세요.', 'ok');
      const exp = Number(data.expiresIn) || 300;
      startTimer(exp > 10000 ? Math.round(exp / 1000) : exp);   // 초/밀리초 모두 대응
    } catch (e) {
      setMsg('email', '코드 발송에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    } finally {
      el.btnSendCode.disabled = false;
    }
  });

  el.btnVerifyCode?.addEventListener('click', async () => {
    const code = el.code.value.trim();
    if (!RE.code.test(code)) return setMsg('code', '숫자 6자리를 입력해 주세요.', 'error');
    if (state.verificationId == null) return setMsg('code', '먼저 인증코드를 발송해 주세요.', 'error');

    el.btnVerifyCode.disabled = true;
    const requestedId = state.verificationId;
    try {
      const res = await fetch(API + '/email-verifications/verify', {
        method: 'POST',
        headers: headers({ 'Content-Type': 'application/json', Accept: 'application/json' }),
        body: JSON.stringify({
          email: el.email.value.trim(),
          verificationId: state.verificationId,
          code,
          purpose: 'SIGNUP',
        }),
      });
      const data = await readJson(res);
      // 기다리는 동안 코드를 다시 받았으면 이전 요청의 응답은 무시
      if (state.verificationId !== requestedId) return;
      if (!res.ok || !data.verified) {
        // 시도 횟수를 넘긴 코드는 더 쓸 수 없으므로 타이머를 멈추고 확인 버튼을 끈 채로 둠
        const limitExceeded = data.code === 'ATTEMPT_LIMIT_EXCEEDED';
        if (limitExceeded) stopTimer();
        el.btnVerifyCode.disabled = limitExceeded;
        return setMsg('code', EMAIL_ERRORS[data.code] || '인증에 실패했어요. 다시 시도해 주세요.', 'error');
      }
      stopTimer();
      state.emailVerified = true;
      state.verificationId = data.verificationId ?? state.verificationId;
      el.verificationId.value = state.verificationId;
      el.email.readOnly = true;
      el.code.disabled = true;
      el.btnSendCode.disabled = true;
      setMsg('code', '이메일 인증이 완료됐어요.', 'ok');
    } catch (e) {
      el.btnVerifyCode.disabled = false;
      setMsg('code', '인증에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    }
  });

  // 카카오 가입 폼은 브라우저가 제출하고 서버가 결과 화면을 반환합니다.
  if (!SIGNUP_URL) return;

  form.addEventListener('change', (ev) => {
    if (ev.target.name === 'colorId' || ev.target.name === 'themeId') {
      document.getElementById(ev.target.name + '-error').textContent = '';
    }
  });

  /* ---------- 제출 ---------- */
  form.addEventListener('submit', async (ev) => {
    ev.preventDefault();
    showFormError('');

    if (!RE.loginId.test(el.loginId.value.trim())) return fail('loginId', '아이디를 확인해 주세요.');
    if (!state.loginIdOk) return fail('loginId', '아이디 중복 확인을 해주세요.');
    if (!RE.nickname.test(el.nickname.value.trim())) return fail('nickname', '닉네임을 확인해 주세요.');
    if (!state.nicknameOk) return fail('nickname', '닉네임 중복 확인을 해주세요.');
    if (!RE.password.test(el.password.value)) return fail('password', '비밀번호를 확인해 주세요.');
    if (el.password.value !== el.passwordConfirm.value) return fail('passwordConfirm', '비밀번호가 일치하지 않아요.');
    if (!state.emailVerified) return fail('email', '이메일 인증을 완료해 주세요.');
    // 색상·테마 목록이 DB에 없으면 선택란도 없다
    const colorId = form.querySelector('[name="colorId"]:checked')?.value;
    const themeId = form.querySelector('[name="themeId"]:checked')?.value;
    if (!colorId && form.querySelector('[name="colorId"]')) return failPreference('colorId', '선호 색상을 골라 주세요.');
    if (!themeId && form.querySelector('[name="themeId"]')) return failPreference('themeId', '선호 테마를 골라 주세요.');

    const body = new URLSearchParams({
      loginId: el.loginId.value.trim(),
      password: el.password.value,
      passwordConfirm: el.passwordConfirm.value,
      nickname: el.nickname.value.trim(),
      email: el.email.value.trim(),
      verificationId: el.verificationId.value,
    });
    if (colorId && themeId) {
      body.set('colorId', colorId);
      body.set('themeId', themeId);
    }

    el.btnSubmit.disabled = true;
    try {
      // 서버는 성공 시 303(/auth/login), 실패 시 본문 없는 400/409 를 돌려줍니다.
      const res = await fetch(SIGNUP_URL, {
        method: 'POST',
        headers: headers({ 'Content-Type': 'application/x-www-form-urlencoded' }),
        body,
        redirect: 'manual',
      });

      if (res.type === 'opaqueredirect' || res.ok) {
        window.location.href = LOGIN_URL;
        return;
      }
      if (res.status === 409) showFormError('이미 사용 중인 아이디, 닉네임 또는 이메일이 있어요. 다시 확인해 주세요.');
      else if (res.status === 400) showFormError('입력 정보를 다시 확인해 주세요.');
      else showFormError('회원가입에 실패했어요. 잠시 후 다시 시도해 주세요.');
    } catch (e) {
      showFormError('네트워크 오류가 발생했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      el.btnSubmit.disabled = false;
    }
  });

  function fail(field, message) {
    setMsg(field, message, 'error');
    el[field].focus();
  }

  /* 색상·테마는 선택란 바로 아래에 오류를 보여주고, 하나를 고르면 지운다 */
  function failPreference(name, message) {
    document.getElementById(name + '-error').textContent = message;
    form.querySelector(`[name="${name}"]`).focus();
  }
})();
