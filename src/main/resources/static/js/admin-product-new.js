/* 관리자 상품 등록 (SCR-ADMIN-002 상품 등록)
 * POST /api/admin/products (multipart: name, artistName, category, image) → 201이면 목록으로 이동 */
(() => {
  'use strict';

  const form = document.getElementById('productForm');
  if (!form) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const imageInput = document.getElementById('image');
  const preview = document.getElementById('photoPreview');
  const empty = document.getElementById('photoEmpty');
  const photoButtonLabel = document.getElementById('photoButtonLabel');
  const submitButton = document.getElementById('submitButton');
  const formError = document.getElementById('formError');
  // form.name은 폼 자체의 name 속성이라 입력칸은 id로 찾는다
  const nameInput = document.getElementById('name');
  const artistInput = document.getElementById('artistName');
  const categorySelect = document.getElementById('category');

  const MAX_SIZE = 10 * 1024 * 1024;
  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

  const setError = (id, message) => {
    const el = document.getElementById(id);
    el.textContent = message || '';
    el.hidden = !message;
  };

  // 사진을 고르면 미리보기를 보여 준다
  let previewUrl = null;
  imageInput.addEventListener('change', () => {
    const file = imageInput.files[0];
    setError('imageError', '');
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;

    if (!file) {
      preview.hidden = true;
      empty.hidden = false;
      photoButtonLabel.textContent = '사진 선택';
      return;
    }
    previewUrl = URL.createObjectURL(file);
    preview.src = previewUrl;
    preview.hidden = false;
    empty.hidden = true;
    photoButtonLabel.textContent = '사진 변경';
    setError('imageError', validateImage());
  });

  function validateImage() {
    const file = imageInput.files[0];
    if (!file) return '문구 사진을 선택해 주세요.';
    if (!ALLOWED_TYPES.includes(file.type)) return 'JPG, PNG, WEBP 파일만 올릴 수 있어요.';
    if (file.size > MAX_SIZE) return '사진은 10MB 이하만 올릴 수 있어요.';
    return '';
  }

  // 서버와 같은 기준으로 먼저 검사한다 (최종 검사는 서버가 한다)
  function validate() {
    const name = nameInput.value.trim();
    const artistName = artistInput.value.trim();
    const errors = {
      imageError: validateImage(),
      nameError: !name ? '상품명을 입력해 주세요.' : [...name].length > 100 ? '상품명은 100자까지 입력할 수 있어요.' : '',
      artistNameError: !artistName ? '작가명을 입력해 주세요.' : [...artistName].length > 30 ? '작가명은 30자까지 입력할 수 있어요.' : '',
      categoryError: !categorySelect.value ? '종류를 선택해 주세요.' : ''
    };
    Object.entries(errors).forEach(([id, message]) => setError(id, message));
    return Object.values(errors).every((message) => !message);
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    formError.hidden = true;
    if (!validate()) return;

    const body = new FormData();
    body.append('name', nameInput.value.trim());
    body.append('artistName', artistInput.value.trim());
    body.append('category', categorySelect.value);
    body.append('image', imageInput.files[0]);

    // multipart는 브라우저가 Content-Type(경계값 포함)을 직접 붙이므로 지정하지 않는다
    const headers = { Accept: 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    submitButton.disabled = true;
    try {
      const res = await fetch(form.dataset.apiUrl, { method: 'POST', headers, body });
      if (res.status === 201) {
        window.location.href = form.dataset.listUrl;
        return;
      }
      const data = await res.json().catch(() => ({}));
      showFormError(res.status, data.message);
    } catch (e) {
      showFormError(0);
    } finally {
      submitButton.disabled = false;
    }
  });

  function showFormError(status, message) {
    const fallback = {
      0: '네트워크 오류가 발생했어요. 잠시 후 다시 시도해 주세요.',
      400: '입력한 내용을 다시 확인해 주세요.',
      403: '관리자만 등록할 수 있어요.',
      409: '같은 상품명과 작가명의 상품이 이미 있어요.',
      413: '사진은 10MB 이하만 올릴 수 있어요.'
    };
    formError.textContent = message || fallback[status] || '상품을 등록하지 못했어요. 잠시 후 다시 시도해 주세요.';
    formError.hidden = false;
  }
})();
