// 프로필 사진을 고르면 형식·크기를 확인하고 미리 보여준다
(() => {
  const MAX_SIZE = 10 * 1024 * 1024;
  const TYPES = ['image/jpeg', 'image/png', 'image/webp'];
  const input = document.getElementById('profileImage');
  const preview = document.getElementById('photo-preview');
  const error = document.getElementById('photo-error');
  const original = preview.innerHTML;
  let previewUrl = null;

  input.addEventListener('change', () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;
    error.textContent = '';
    preview.innerHTML = original;

    const file = input.files[0];
    if (!file) return;

    if (!TYPES.includes(file.type) || file.size === 0 || file.size > MAX_SIZE) {
      input.value = '';
      error.textContent = '10MB 이하의 jpg, png, webp만 올릴 수 있습니다.';
      return;
    }

    previewUrl = URL.createObjectURL(file);
    const img = document.createElement('img');
    img.src = previewUrl;
    img.alt = '새 프로필 사진 미리보기';
    preview.replaceChildren(img);
  });
})();

// 닉네임 중복 확인과 저장
(() => {
  const profileForm = document.getElementById('profile-form');
  const preferenceForm = document.getElementById('preference-form');
  const nickname = document.getElementById('nickname');
  const checkButton = document.getElementById('btnCheckNickname');
  const saveButton = document.getElementById('btnSave');
  const saveError = document.getElementById('save-error');

  // 지금 쓰는 내 닉네임은 다시 확인하지 않아도 된다
  let checkedNickname = nickname.dataset.current;

  const showNickname = (text, type) => {
    const message = document.getElementById('nickname-error');
    message.textContent = text;
    message.className = 'msg' + (type ? ` is-${type}` : '');
    nickname.classList.toggle('is-error', type === 'error');
    nickname.classList.toggle('is-ok', type === 'ok');
  };

  nickname.addEventListener('input', () => showNickname('', ''));

  checkButton.addEventListener('click', async () => {
    const value = nickname.value.trim();
    if (value.length < 2 || value.length > 20) {
      showNickname('닉네임은 2~20자로 입력해 주세요.', 'error');
      return;
    }

    checkButton.disabled = true;
    try {
      const response = await fetch(`${checkButton.dataset.url}?nickname=${encodeURIComponent(value)}`,
        { headers: { Accept: 'application/json' } });
      if (!response.ok) throw new Error(response.status);
      const { available } = await response.json();

      // 확인하는 동안 닉네임을 바꿨으면 결과를 버린다
      if (nickname.value.trim() !== value) return;
      if (available) checkedNickname = value;
      else if (checkedNickname === value) checkedNickname = null;
      showNickname(available ? '사용할 수 있는 닉네임이에요.' : '이미 사용 중인 닉네임입니다.', available ? 'ok' : 'error');
    } catch (e) {
      showNickname('확인에 실패했어요. 잠시 후 다시 시도해 주세요.', 'error');
    } finally {
      checkButton.disabled = false;
    }
  });

  // 폼 하나를 저장한다. 성공하면 서버가 다른 화면으로 보내고, 입력값이 잘못되면 오류가 담긴 화면을 돌려준다
  const submit = async (form, errorIds) => {
    errorIds.forEach((id) => { document.getElementById(id).textContent = ''; });
    const body = form.enctype === 'multipart/form-data' ? new FormData(form) : new URLSearchParams(new FormData(form));
    const response = await fetch(form.action, { method: 'POST', body, redirect: 'manual' });
    if (response.type === 'opaqueredirect') return true;

    const page = new DOMParser().parseFromString(await response.text(), 'text/html');
    const messages = errorIds
      .map((id) => [id, page.getElementById(id)?.textContent.trim()])
      .filter(([, text]) => text);
    if (messages.length === 0) throw new Error(response.status);

    messages.forEach(([id, text]) => {
      if (id === 'nickname-error') showNickname(text, 'error');
      else document.getElementById(id).textContent = text;
    });
    return false;
  };

  const save = async (event) => {
    event.preventDefault();
    if (saveButton.disabled) return;
    saveError.textContent = '';
    if (!profileForm.reportValidity() || !preferenceForm.reportValidity()) return;

    if (nickname.value.trim() !== checkedNickname) {
      showNickname('닉네임 중복 확인을 해주세요.', 'error');
      nickname.focus();
      return;
    }

    saveButton.disabled = true;
    let profileSaved = false;
    let leaving = false;
    try {
      // 프로필이 저장됐을 때만 취향을 저장한다
      profileSaved = await submit(profileForm, ['photo-error', 'nickname-error', 'bio-error']);
      if (!profileSaved) return;

      const hasPreference = preferenceForm.querySelector('[name="colorId"]') !== null;
      if (hasPreference && !await submit(preferenceForm, ['colorId-error', 'themeId-error'])) {
        saveError.textContent = '프로필은 저장했지만 취향은 저장하지 못했어요.';
        return;
      }
      leaving = true;
      window.location.href = saveButton.dataset.next;
    } catch (e) {
      saveError.textContent = profileSaved
        ? '프로필은 저장했지만 취향은 저장하지 못했어요. 잠시 후 다시 시도해 주세요.'
        : '저장하지 못했어요. 잠시 후 다시 시도해 주세요.';
    } finally {
      saveButton.disabled = leaving;
    }
  };

  profileForm.addEventListener('submit', save);
  preferenceForm.addEventListener('submit', save);
})();
