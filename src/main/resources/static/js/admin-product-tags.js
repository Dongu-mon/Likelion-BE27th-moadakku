/* 관리자 등록 문구 검수 (SCR-ADMIN-003 등록 문구 검수)
 * 조회: GET   /api/admin/auto-tags/PRODUCT/{id}
 * 저장: PATCH /api/admin/auto-tags/PRODUCT/{id}  {colors:[{colorId,colorType,colorRatio}], themeIds:[]}
 * 화면의 목록으로 전체 교체한다. 그대로 둔 AI 태그만 AI로 남고, 바꾸거나 추가한 태그는 직접 입력이 된다 */
(() => {
  'use strict';

  const root = document.getElementById('tagReview');
  if (!root) return;

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const apiUrl = root.dataset.apiUrl;
  const backUrl = root.dataset.backUrl;

  const colorRows = document.getElementById('colorRows');
  const themeRows = document.getElementById('themeRows');
  const colorEmpty = document.getElementById('colorEmpty');
  const themeEmpty = document.getElementById('themeEmpty');
  const addColorButton = document.getElementById('addColor');
  const addThemeButton = document.getElementById('addTheme');
  const ratioBar = document.getElementById('ratioBar');
  const ratioText = document.getElementById('ratioText');
  const ratioTotal = document.getElementById('ratioTotal');
  const formError = document.getElementById('formError');
  const saveButton = document.getElementById('saveButton');

  const colorOptionsHtml = document.getElementById('colorOptions').innerHTML;
  const themeOptionsHtml = document.getElementById('themeOptions').innerHTML;

  // 처음 불러온 값. 출처(AI/직접 입력)를 계산하는 기준이다
  const initialColors = new Map(); // colorId -> {colorType, ratio(천분율 정수), isAi}
  const initialThemes = new Map(); // themeId -> isAi

  // 비율은 0~1 소수(DECIMAL(4,3)). 화면에서는 %로 보여 주고, 비교는 천분율 정수로 한다
  const toPermille = (ratio) => Math.round(Number(ratio) * 1000);
  const permilleToPercentText = (p) => String(p / 10);

  const headers = (json) => {
    const h = { Accept: 'application/json' };
    if (json) h['Content-Type'] = 'application/json';
    if (csrfToken && csrfHeader) h[csrfHeader] = csrfToken;
    return h;
  };

  const showError = (message) => {
    formError.textContent = message || '';
    formError.hidden = !message;
  };

  const removeIcon = '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>';

  // ---------- 색상 행 ----------
  function addColorRow(color) {
    const row = document.createElement('div');
    row.className = 'tag-row color-grid';
    row.innerHTML = `
      <div class="color-select">
        <span class="color-dot" aria-hidden="true"></span>
        <select class="select" aria-label="색상명">${colorOptionsHtml}</select>
      </div>
      <select class="select" aria-label="구분">
        <option value="MAIN">대표색</option>
        <option value="SUB">보조색</option>
      </select>
      <label class="ratio-input">
        <input class="input" type="number" min="0" max="100" step="0.1" inputmode="decimal" aria-label="비율">
        <span>%</span>
      </label>
      <span class="tag-source"></span>
      <button class="icon-btn" type="button" aria-label="색상 삭제">${removeIcon}</button>`;

    const [colorSelect, typeSelect] = row.querySelectorAll('select');
    const ratioInput = row.querySelector('input');

    if (color) {
      colorSelect.value = String(color.colorId);
      typeSelect.value = color.colorType;
      ratioInput.value = permilleToPercentText(toPermille(color.colorRatio));
    } else {
      // 첫 색상이면 대표색, 이후는 보조색으로 시작
      typeSelect.value = colorRows.children.length === 0 ? 'MAIN' : 'SUB';
      ratioInput.value = '';
    }

    row.addEventListener('input', refresh);
    row.addEventListener('change', refresh);
    row.querySelector('.icon-btn').addEventListener('click', () => {
      row.remove();
      refresh();
    });
    colorRows.appendChild(row);
  }

  function readColorRow(row) {
    const [colorSelect, typeSelect] = row.querySelectorAll('select');
    const ratioInput = row.querySelector('input');
    const option = colorSelect.selectedOptions[0];
    const percent = ratioInput.value === '' ? NaN : Number(ratioInput.value);
    return {
      row,
      colorId: colorSelect.value ? Number(colorSelect.value) : null,
      name: option && colorSelect.value ? option.dataset.name : '',
      colorType: typeSelect.value,
      percent,
      permille: Number.isNaN(percent) ? NaN : Math.round(percent * 10)
    };
  }

  // ---------- 테마 행 (최대 3개) ----------
  function addThemeRow(theme) {
    const row = document.createElement('div');
    row.className = 'tag-row theme-grid';
    row.innerHTML = `
      <select class="select" aria-label="테마명">${themeOptionsHtml}</select>
      <span class="tag-source"></span>
      <button class="icon-btn" type="button" aria-label="테마 삭제">${removeIcon}</button>`;
    const select = row.querySelector('select');
    if (theme) select.value = String(theme.themeId);
    select.addEventListener('change', refresh);
    row.querySelector('.icon-btn').addEventListener('click', () => {
      row.remove();
      refresh();
    });
    themeRows.appendChild(row);
  }

  const readThemeIds = () => [...themeRows.querySelectorAll('select')]
    .map((s) => (s.value ? Number(s.value) : null));

  // ---------- 화면 갱신: 출처, 비율 막대, 합계 ----------
  function refresh() {
    const colors = [...colorRows.children].map(readColorRow);

    colors.forEach((c) => {
      const dot = c.row.querySelector('.color-dot');
      dot.dataset.color = c.name;
      const initial = c.colorId != null ? initialColors.get(c.colorId) : null;
      const keptAi = initial && initial.isAi && initial.colorType === c.colorType && initial.permille === c.permille;
      c.row.querySelector('.tag-source').textContent = keptAi ? 'AI' : '직접 입력';
    });

    [...themeRows.children].forEach((row) => {
      const value = row.querySelector('select').value;
      const keptAi = value && initialThemes.get(Number(value)) === true;
      row.querySelector('.tag-source').textContent = keptAi ? 'AI' : '직접 입력';
    });

    // 비율 막대와 요약
    const valid = colors.filter((c) => c.name && !Number.isNaN(c.permille) && c.permille > 0);
    ratioBar.innerHTML = '';
    valid.forEach((c) => {
      const seg = document.createElement('span');
      seg.className = 'ratio-bar__seg';
      seg.dataset.color = c.name;
      seg.style.width = `${Math.min(c.permille, 1000) / 10}%`;
      ratioBar.appendChild(seg);
    });
    ratioText.textContent = valid.map((c) => `${c.name} ${permilleToPercentText(c.permille)}%`).join(' · ');
    const total = colors.reduce((sum, c) => sum + (Number.isNaN(c.permille) ? 0 : c.permille), 0);
    ratioTotal.textContent = colors.length ? `합계 ${permilleToPercentText(total)}%` : '';
    // AI 분석은 사진 전체 중 대표·보조색 비율만 저장하므로 합계가 100%보다 작을 수 있다. 넘을 때만 경고
    ratioTotal.classList.toggle('is-warn', total > 1000);

    colorEmpty.hidden = colors.length > 0;
    themeEmpty.hidden = themeRows.children.length > 0;
    addThemeButton.disabled = themeRows.children.length >= 3;
  }

  // ---------- 저장 전 검사 (서버와 같은 기준) ----------
  function validate(colors, themeIds) {
    if (colors.some((c) => c.colorId == null)) return '색상을 선택해 주세요.';
    if (new Set(colors.map((c) => c.colorId)).size !== colors.length) return '같은 색상을 두 번 고를 수 없어요.';
    if (colors.some((c) => Number.isNaN(c.percent) || c.percent < 0 || c.percent > 100)) return '비율은 0~100% 사이로 입력해 주세요.';
    if (colors.length > 0 && colors.filter((c) => c.colorType === 'MAIN').length !== 1) return '대표색은 1개만 고를 수 있어요.';
    if (colors.reduce((sum, c) => sum + c.permille, 0) > 1000) return '색상 비율의 합계는 100%를 넘을 수 없어요.';
    if (themeIds.some((id) => id == null)) return '테마를 선택해 주세요.';
    if (themeIds.length > 3) return '테마는 3개까지 고를 수 있어요.';
    return '';
  }

  saveButton.addEventListener('click', async () => {
    showError('');
    const colors = [...colorRows.children].map(readColorRow);
    const themeIds = readThemeIds();
    const message = validate(colors, themeIds);
    if (message) {
      showError(message);
      return;
    }

    const body = {
      colors: colors.map((c) => ({ colorId: c.colorId, colorType: c.colorType, colorRatio: c.permille / 1000 })),
      themeIds
    };

    saveButton.disabled = true;
    try {
      const res = await fetch(apiUrl, { method: 'PATCH', headers: headers(true), body: JSON.stringify(body) });
      if (res.ok) {
        window.location.href = backUrl;
        return;
      }
      const data = await res.json().catch(() => ({}));
      showError(data.message || {
        400: '입력한 내용을 다시 확인해 주세요.',
        403: '관리자만 검수할 수 있어요.',
        404: '이미 삭제되었거나 없는 대상이에요.'
      }[res.status] || '검수 내용을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } catch (e) {
      showError('네트워크 오류가 발생했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      saveButton.disabled = false;
    }
  });

  addColorButton.addEventListener('click', () => {
    addColorRow(null);
    refresh();
  });
  addThemeButton.addEventListener('click', () => {
    if (themeRows.children.length >= 3) return;
    addThemeRow(null);
    refresh();
  });

  // ---------- 처음 불러오기 ----------
  (async () => {
    try {
      const res = await fetch(apiUrl, { headers: headers(false) });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        showError(data.message || '검수 정보를 불러오지 못했어요.');
        return;
      }
      const data = await res.json();
      (data.colors || []).forEach((c) => {
        initialColors.set(c.colorId, { colorType: c.colorType, permille: toPermille(c.colorRatio), isAi: c.isAi });
        addColorRow(c);
      });
      (data.themes || []).forEach((t) => {
        initialThemes.set(t.themeId, t.isAi);
        addThemeRow(t);
      });
      refresh();
      saveButton.disabled = false;
    } catch (e) {
      showError('네트워크 오류가 발생했어요. 새로고침해 주세요.');
    }
  })();
})();
