/* 작품 등록 화면: 사진 선택/미리보기/삭제, 첫 번째 사진의 AI 자동 태깅, 제출 시 items[i].file 로 전송 */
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
    btnAiTag: $('btnAiTag'), tagMsg: $('tagMsg'),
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
    clearOldTags();
  }

  el.btnAdd.addEventListener('click', () => { replacing = false; el.fileInput.multiple = true; el.fileInput.click(); });
  el.btnChange.addEventListener('click', () => {
    if (!items.length) return;
    replacing = true; el.fileInput.multiple = false; el.fileInput.click();
  });
  el.fileInput.addEventListener('change', () => { if (el.fileInput.files.length) addFiles(el.fileInput.files); else replacing = false; });

  // 큰 미리보기 영역을 눌러도 사진을 추가할 수 있게
  el.preview.addEventListener('click', () => { if (!items.length) el.btnAdd.click(); });

  // AI 자동 태깅: 첫 번째 사진(대표 사진)을 분석해 색상·테마를 자동으로 고른다. 결과는 회원이 바꿀 수 있다
  const analysisField = form.elements.analysisId;
  const aiLabel = el.btnAiTag.querySelector('span');
  let analysisId;       // 시도 횟수를 이어서 세려고 다시 분석할 때 함께 보낸다
  let analyzedFile;     // 지금 고른 태그를 만든 사진

  const pickTags = (type, tags) => $(`${type.toLowerCase()}-list`).closest('[data-tag-picker]')
    .dispatchEvent(new CustomEvent('pick', { detail: tags.filter((tag) => tag.type === type) }));

  // 첫 번째 사진이 바뀌거나 지워지면 전 사진에서 추천한 태그를 지운다
  function clearOldTags() {
    if (!analyzedFile || items[0]?.file === analyzedFile) return;
    analyzedFile = undefined;
    analysisField.value = '';
    pickTags('COLOR', []);
    pickTags('THEME', []);
    el.tagMsg.textContent = '첫 번째 사진이 바뀌어서 추천 태그를 지웠어요.';
  }

  const AI_ERRORS = {
    400: '읽을 수 없는 사진이에요. 다른 사진을 골라 주세요.',
    401: '로그인이 필요해요. 다시 로그인해 주세요.',
    403: '로그인 시간이 지났어요. 새로고침한 뒤 다시 시도해 주세요.',
  };

  el.btnAiTag.addEventListener('click', async () => {
    const file = items[0]?.file;
    if (!file) { el.tagMsg.textContent = '작품 사진을 먼저 올려 주세요.'; return; }

    const body = new FormData();
    body.append('image', file);
    body.append('targetType', el.btnAiTag.dataset.targetType);
    if (analysisId) body.append('analysisId', analysisId);

    let retryAllowed = true;
    el.btnAiTag.disabled = true;
    aiLabel.textContent = '분석 중…';
    el.tagMsg.textContent = '첫 번째 사진을 분석하고 있어요. 최대 1분 30초쯤 걸릴 수 있어요.';
    try {
      const response = await fetch(el.btnAiTag.dataset.url, {
        method: 'POST',
        headers: {
          Accept: 'application/json',
          [document.querySelector('meta[name="_csrf_header"]').content]: document.querySelector('meta[name="_csrf"]').content,
        },
        body,
      });
      const result = await response.json().catch(() => ({}));
      analysisId = result.analysisId || analysisId;
      retryAllowed = result.retryAllowed ?? true;
      if (items[0]?.file !== file) {
        el.tagMsg.textContent = '첫 번째 사진이 바뀌어서 분석 결과를 넣지 않았어요.';
      } else if (response.ok) {
        pickTags('COLOR', result.tags);
        pickTags('THEME', result.tags);
        $('tagError').textContent = '';
        analysisField.value = analysisId;
        analyzedFile = file;
        el.tagMsg.textContent = '색상과 테마를 골랐어요. 확인하고 바꿀 수 있어요.';
      } else {
        el.tagMsg.textContent = (result.analysisId && result.message)
          || AI_ERRORS[response.status] || '태그를 만들지 못했어요. 태그를 직접 골라 주세요.';
      }
    } catch {
      el.tagMsg.textContent = '인터넷 연결을 확인한 뒤 다시 시도해 주세요.';
    } finally {
      aiLabel.textContent = 'AI 자동 태깅';
      el.btnAiTag.disabled = !retryAllowed;
    }
  });

  // 제출: 파일 1개씩 담은 input 을 items[i].file 이름으로 만들어 일반 multipart 폼으로 전송
  form.addEventListener('submit', (ev) => {
    if (!items.length) {
      ev.preventDefault();
      showMsg('작품 사진은 최소 1장 이상 올려 주세요.');
      return;
    }
    if (ev.defaultPrevented) return;   // 태그를 고르지 않아 막힌 경우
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
