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
