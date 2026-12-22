/* 작품 등록 화면: 사진 선택/미리보기/삭제, 제출 시 items[i].file 로 전송 */
(() => {
  'use strict';

  const form = document.getElementById('writeForm');
  const MAX_FILES = Number(form.dataset.maxFiles) || 10;
  const MAX_SIZE = Number(form.dataset.maxSize) || 10 * 1024 * 1024;
  const ALLOWED_EXT = ['jpg', 'jpeg', 'png', 'webp'];
  const ALLOWED_TYPE = ['image/jpeg', 'image/png', 'image/webp'];

  const $ = (id) => document.getElementById(id);
  const el = {
    fileInput: $('fileInput'), fileInputs: $('fileInputs'),
    preview: $('preview'), previewEmpty: $('previewEmpty'), previewImg: $('previewImg'), previewBadge: $('previewBadge'),
    thumbs: $('thumbs'), btnAdd: $('btnAdd'), btnChange: $('btnChange'),
    photoCount: $('photoCount'), photoMsg: $('photoMsg'), today: $('today'),
    btnAiTag: $('btnAiTag'), btnEditTag: $('btnEditTag'), tagMsg: $('tagMsg'),
  };

  // { file, url } 목록과 현재 선택 위치
  let items = [];
  let selected = 0;
  let replacing = false;   // true 면 "사진 변경": 선택한 1장으로 현재 사진 교체

  // 오늘 날짜 (예: 2026. 12. 22.)
  const now = new Date();
  el.today.textContent = `${now.getFullYear()}. ${now.getMonth() + 1}. ${now.getDate()}.`;

  function showMsg(text) { el.photoMsg.textContent = text || ''; }

  function validate(file) {
    const ext = (file.name.split('.').pop() || '').toLowerCase();
    if (!ALLOWED_EXT.includes(ext) || !ALLOWED_TYPE.includes(file.type)) {
      return `${file.name}: jpg, png, webp만 올릴 수 있어요.`;
    }
    if (file.size > MAX_SIZE) return `${file.name}: 파일당 10MB 이하만 올릴 수 있어요.`;
    return null;
  }

  function addFiles(fileList) {
    const errors = [];
    const picked = Array.from(fileList);

    if (replacing && items.length > 0) {
      const file = picked[0];
      const err = file && validate(file);
      if (err) errors.push(err);
      else if (file) {
        URL.revokeObjectURL(items[selected].url);
        items[selected] = { file, url: URL.createObjectURL(file) };
      }
    } else {
      for (const file of picked) {
        if (items.length >= MAX_FILES) { errors.push(`사진은 최대 ${MAX_FILES}장까지 올릴 수 있어요.`); break; }
        const err = validate(file);
        if (err) { errors.push(err); continue; }
        items.push({ file, url: URL.createObjectURL(file) });
      }
      if (picked.length && errors.length < picked.length) selected = Math.min(selected, items.length - 1);
    }

    replacing = false;
    el.fileInput.value = '';
    showMsg(errors.join(' '));
    render();
  }

  function removeAt(index) {
    URL.revokeObjectURL(items[index].url);
    items.splice(index, 1);
    if (selected >= items.length) selected = Math.max(items.length - 1, 0);
    showMsg('');
    render();
  }

  function render() {
    el.photoCount.textContent = items.length;

    // 큰 미리보기
    const hasItems = items.length > 0;
    el.previewEmpty.hidden = hasItems;
    el.previewImg.hidden = !hasItems;
    el.previewBadge.hidden = !hasItems;
    if (hasItems) {
      el.previewImg.src = items[selected].url;
      el.previewBadge.textContent = `${selected + 1} / ${items.length}`;
    } else {
      el.previewImg.removeAttribute('src');
    }

    // 썸네일 (마지막의 "사진 추가" 버튼은 유지)
    el.thumbs.querySelectorAll('.thumb:not(.thumb--add)').forEach((n) => n.remove());
    items.forEach((item, i) => {
      const box = document.createElement('div');
      box.className = 'thumb' + (i === selected ? ' is-selected' : '');
      box.setAttribute('role', 'button');
      box.tabIndex = 0;
      box.setAttribute('aria-label', `${i + 1}번째 사진 선택`);

      const img = document.createElement('img');
      img.src = item.url;
      img.alt = '';
      box.appendChild(img);

      const x = document.createElement('button');
      x.type = 'button';
      x.className = 'thumb__remove';
      x.setAttribute('aria-label', `${i + 1}번째 사진 삭제`);
      x.textContent = '×';
      x.addEventListener('click', (ev) => { ev.stopPropagation(); removeAt(i); });
      box.appendChild(x);

      const select = () => { selected = i; render(); };
      box.addEventListener('click', select);
      box.addEventListener('keydown', (ev) => { if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); select(); } });

      el.thumbs.insertBefore(box, el.btnAdd);
    });

    el.btnAdd.hidden = items.length >= MAX_FILES;
    el.btnChange.disabled = !hasItems;
  }

  el.btnAdd.addEventListener('click', () => { replacing = false; el.fileInput.multiple = true; el.fileInput.click(); });
  el.btnChange.addEventListener('click', () => {
    if (!items.length) return;
    replacing = true; el.fileInput.multiple = false; el.fileInput.click();
  });
  el.fileInput.addEventListener('change', () => { if (el.fileInput.files.length) addFiles(el.fileInput.files); else replacing = false; });

  // 큰 미리보기 영역을 눌러도 사진을 추가할 수 있게
  el.preview.addEventListener('click', () => { if (!items.length) el.btnAdd.click(); });

  // 태그 기능은 서버 연동 전: 안내만 표시 (지금은 화면에서 태그 칸을 숨겨 버튼이 없다)
  [el.btnAiTag, el.btnEditTag].filter(Boolean).forEach((b) => b.addEventListener('click', () => {
    el.tagMsg.textContent = '태그 기능은 준비 중이에요.';
  }));

  // 제출: 파일 1개씩 담은 input 을 items[i].file 이름으로 만들어 일반 multipart 폼으로 전송
  form.addEventListener('submit', (ev) => {
    if (!items.length) {
      ev.preventDefault();
      showMsg('작품 사진은 최소 1장 이상 올려 주세요.');
      return;
    }
    el.fileInputs.innerHTML = '';
    items.forEach((item, i) => {
      const input = document.createElement('input');
      input.type = 'file';
      input.name = `items[${i}].file`;
      const dt = new DataTransfer();
      dt.items.add(item.file);
      input.files = dt.files;
      el.fileInputs.appendChild(input);
    });
    $('btnSubmit').disabled = true;   // 중복 제출 방지
  });

  render();
})();
