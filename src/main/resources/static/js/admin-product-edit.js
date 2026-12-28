/* 관리자 상품 정보 수정 (SCR-ADMIN-003)
 * 저장: PATCH  /api/admin/products/{id} (multipart: name, artistName, category, image 선택) → 200이면 목록으로
 * 삭제: DELETE /api/admin/products/{id} → 204이면 목록으로 */
(() => {
  'use strict';

  const form = document.getElementById('productForm');
  if (!form) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const apiUrl = form.dataset.apiUrl;
  const listUrl = form.dataset.listUrl;

  // form.name은 폼 자체의 name 속성이라 입력칸은 id로 찾는다
  const nameInput = document.getElementById('name');
  const artistInput = document.getElementById('artistName');
  const categorySelect = document.getElementById('category');
  const imageInput = document.getElementById('image');
  const preview = document.getElementById('photoPreview');
  const empty = document.getElementById('photoEmpty');
  const submitButton = document.getElementById('submitButton');
  const formError = document.getElementById('formError');

  const MAX_SIZE = 10 * 1024 * 1024;
  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

  const headers = () => {
    const h = { Accept: 'application/json' };
    if (csrfToken && csrfHeader) h[csrfHeader] = csrfToken;
    return h;
  };

  const setError = (id, message) => {
    const el = document.getElementById(id);
    el.textContent = message || '';
    el.hidden = !message;
  };

  const errorMessage = async (res, fallback) => {
    const data = await res.json().catch(() => ({}));
    return data.message || fallback[res.status] || '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.';
  };

  // ---------- 사진 미리보기 ----------
  const originalSrc = preview.getAttribute('src');
  let previewUrl = null;
  imageInput.addEventListener('change', () => {
    const file = imageInput.files[0];
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;

    if (file) {
      previewUrl = URL.createObjectURL(file);
      preview.src = previewUrl;
      preview.hidden = false;
      empty.hidden = true;
    } else {
      // 선택을 취소하면 원래 사진으로
      if (originalSrc) preview.src = originalSrc;
      preview.hidden = !originalSrc;
      empty.hidden = !!originalSrc;
    }
    setError('imageError', validateImage());
  });

  // 사진은 선택 항목. 골랐을 때만 형식·크기를 검사한다
  function validateImage() {
    const file = imageInput.files[0];
    if (!file) return '';
    if (!ALLOWED_TYPES.includes(file.type)) return 'JPG, PNG, WEBP 파일만 올릴 수 있어요.';
    if (file.size > MAX_SIZE) return '사진은 10MB 이하만 올릴 수 있어요.';
    return '';
  }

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

  // ---------- 저장 ----------
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    formError.hidden = true;
    if (!validate()) return;

    const body = new FormData();
    body.append('name', nameInput.value.trim());
    body.append('artistName', artistInput.value.trim());
    body.append('category', categorySelect.value);
    if (imageInput.files[0]) body.append('image', imageInput.files[0]);

    submitButton.disabled = true;
    try {
      const res = await fetch(apiUrl, { method: 'PATCH', headers: headers(), body });
      if (res.ok) {
        window.location.href = listUrl;
        return;
      }
      formError.textContent = await errorMessage(res, {
        400: '입력한 내용을 다시 확인해 주세요.',
        403: '관리자만 수정할 수 있어요.',
        404: '이미 삭제되었거나 없는 상품이에요.',
        409: '같은 상품명과 작가명의 상품이 이미 있어요.',
        413: '사진은 10MB 이하만 올릴 수 있어요.'
      });
      formError.hidden = false;
    } catch (e) {
      formError.textContent = '네트워크 오류가 발생했어요. 잠시 후 다시 시도해 주세요.';
      formError.hidden = false;
    } finally {
      submitButton.disabled = false;
    }
  });

  // ---------- 삭제 ----------
  const modal = document.getElementById('deleteModal');
  const deleteError = document.getElementById('deleteError');
  const deleteConfirm = document.getElementById('deleteConfirm');

  document.getElementById('deleteOpen').addEventListener('click', () => {
    deleteError.hidden = true;
    modal.showModal();
  });
  document.getElementById('deleteCancel').addEventListener('click', () => modal.close());

  deleteConfirm.addEventListener('click', async () => {
    deleteConfirm.disabled = true;
    deleteError.hidden = true;
    try {
      const res = await fetch(apiUrl, { method: 'DELETE', headers: headers() });
      if (res.status === 204) {
        window.location.href = listUrl;
        return;
      }
      deleteError.textContent = await errorMessage(res, {
        403: '관리자만 삭제할 수 있어요.',
        404: '이미 삭제되었거나 없는 상품이에요.'
      });
      deleteError.hidden = false;
    } catch (e) {
      deleteError.textContent = '네트워크 오류가 발생했어요. 잠시 후 다시 시도해 주세요.';
      deleteError.hidden = false;
    } finally {
      deleteConfirm.disabled = false;
    }
  });
})();
