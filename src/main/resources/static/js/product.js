// 문구 화면: 사진 미리보기, 색상·테마 고르기, 내 문구함에 담기, 상태 변경, 사용 기록, 잠자는 문구 설정
(() => {
  const MAX_SIZE = 10 * 1024 * 1024;
  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const ERROR_MESSAGES = {
    401: '로그인이 필요해요. 다시 로그인해 주세요.',
    403: '로그인 시간이 지났어요. 새로고침한 뒤 다시 시도해 주세요.',
    404: '문구를 찾을 수 없어요.',
    409: '이미 문구함에 있는 상품입니다.',
  };

  const send = (url, method, body) => fetch(url, {
    method,
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', [csrfHeader]: csrfToken },
    body: JSON.stringify(body),
  });

  // 문구 상세의 담기·상태 저장. data-method가 있는 폼을 API로 보낸다
  document.querySelectorAll('form[data-method]').forEach((form) => {
    const message = form.querySelector('[data-message]');
    const buttons = form.querySelectorAll('button');

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      const button = event.submitter;
      if (button?.dataset.confirm && !window.confirm(button.dataset.confirm)) return;

      // 버튼에 정해진 상태가 있으면 그 값을, 없으면 고른 상태를 보낸다
      const status = button?.value || new FormData(form).get('status');
      const body = { status };
      if (form.dataset.productId) body.productId = Number(form.dataset.productId);

      message.textContent = '';
      buttons.forEach((item) => { item.disabled = true; });
      try {
        const response = await send(form.dataset.url, form.dataset.method, body);
        if (!response.ok) {
          message.textContent = ERROR_MESSAGES[response.status] || '저장하지 못했어요. 잠시 후 다시 시도해 주세요.';
        } else if (status === 'DELETED') {
          location.href = form.dataset.listUrl;
        } else if (form.dataset.method === 'POST') {
          location.reload();
        } else {
          message.textContent = '상태를 저장했어요.';
          document.querySelector('[data-usage-link]').hidden = status !== 'ACTIVE';
          document.querySelector('[data-usage-guide]').hidden = status === 'ACTIVE';
        }
      } catch {
        message.textContent = '인터넷 연결을 확인한 뒤 다시 시도해 주세요.';
      } finally {
        buttons.forEach((item) => { item.disabled = false; });
      }
    });
  });

  // 사용 기록 작성: 1개 이상 골라야 저장할 수 있다
  const usageForm = document.querySelector('form[data-usage]');
  if (usageForm) {
    const message = usageForm.querySelector('[data-message]');
    const saveButton = usageForm.querySelector('button[type="submit"]');
    const checkedItems = () => [...usageForm.querySelectorAll('[name="itemIds"]:checked')];
    const renderCount = () => {
      usageForm.querySelector('[data-count]').textContent = checkedItems().length;
      saveButton.disabled = checkedItems().length === 0;
    };

    usageForm.addEventListener('change', renderCount);

    // 추천 조합 불러오기: 조합의 문구 4개(기준 1 + 추천 3)를 고른 상태로 바꾸고 조합 ID를 붙인다
    const comboField = usageForm.elements.combinationId;
    const loadButton = usageForm.querySelector('[data-reco-load]');
    let comboIds = comboField?.value ? ((loadButton?.dataset.itemIds || '').split(',').filter(Boolean)) : [];
    loadButton?.addEventListener('click', () => {
      const ids = (loadButton.dataset.itemIds || '').split(',').filter(Boolean);
      const boxes = [...usageForm.querySelectorAll('[name="itemIds"]')];
      const available = boxes.filter((box) => ids.includes(box.value));
      message.textContent = '';
      if (available.length === 0) {
        message.textContent = '불러올 수 있는 문구가 없어요. 이미 보유 중이 아닐 수 있어요.';
        return;
      }
      boxes.forEach((box) => { box.checked = ids.includes(box.value); });
      comboField.value = loadButton.dataset.combinationId || '';
      comboIds = ids;
      if (available.length < ids.length) {
        message.textContent = '조합의 일부 문구는 더 이상 보유 중이 아니라 제외했어요.';
      }
      renderCount();
    });
    // 불러온 뒤에 문구를 직접 바꾸면 추천 조합 기록으로 남기지 않는다
    usageForm.addEventListener('change', (event) => {
      if (event.target.name !== 'itemIds' || !comboField?.value) return;
      const checked = checkedItems().map((box) => box.value);
      const same = checked.length === comboIds.length && checked.every((id) => comboIds.includes(id));
      if (!same) comboField.value = '';
    });
    // 뒤로 가기로 돌아오면 브라우저가 선택을 되살리므로 다시 센다
    window.addEventListener('pageshow', renderCount);

    usageForm.addEventListener('submit', async (event) => {
      event.preventDefault();
      message.textContent = '';
      saveButton.disabled = true;
      try {
        const response = await send(usageForm.dataset.url, 'POST', {
          usedDate: usageForm.elements.usedDate.value,
          itemIds: checkedItems().map((item) => Number(item.value)),
          combinationId: comboField?.value ? Number(comboField.value) : null,
        });
        if (response.ok) {
          location.href = usageForm.dataset.next;
          return;
        }
        message.textContent = {
          400: '사용일과 고른 문구를 확인해 주세요.',
          404: '보유 중이 아닌 문구가 있어요. 새로고침한 뒤 다시 골라 주세요.',
        }[response.status] || ERROR_MESSAGES[response.status] || '저장하지 못했어요. 잠시 후 다시 시도해 주세요.';
      } catch {
        message.textContent = '인터넷 연결을 확인한 뒤 다시 시도해 주세요.';
      }
      renderCount();
    });
  }

  // 잠자는 문구 추천 설정 저장
  const sleepForm = document.querySelector('form[data-sleep]');
  sleepForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const message = sleepForm.querySelector('[data-message]');
    const saveButton = sleepForm.querySelector('button[type="submit"]');
    message.textContent = '';
    saveButton.disabled = true;
    try {
      const response = await send(sleepForm.dataset.url, 'PUT', {
        inactiveDays: Number(sleepForm.elements.inactiveDays.value),
        weekday: sleepForm.elements.weekday.value,
        notificationEnabled: sleepForm.elements.notificationEnabled.value === 'true',
      });
      if (response.ok) message.textContent = '설정을 저장했어요.';
      else if (response.status === 400) message.textContent = '미사용 기간은 7~180일로 입력해 주세요.';
      else message.textContent = ERROR_MESSAGES[response.status] || '저장하지 못했어요. 잠시 후 다시 시도해 주세요.';
    } catch {
      message.textContent = '인터넷 연결을 확인한 뒤 다시 시도해 주세요.';
    } finally {
      saveButton.disabled = false;
    }
  });

  // 문구 검색: 검색어가 1자면 안내한다
  const keyword = document.querySelector('.product-filter__keyword[minlength]');
  keyword?.addEventListener('invalid', () => keyword.setCustomValidity('2자 이상 입력해 주세요'));
  keyword?.addEventListener('input', () => keyword.setCustomValidity(''));

  // 고른 색상·테마를 칩으로 보여주고, "변경"을 누르면 전체 목록을 펼친다
  document.querySelectorAll('[data-tag-picker]').forEach((picker) => {
    const button = picker.querySelector('.product-tag__head button');
    const list = picker.querySelector('.preference__list');
    const selected = picker.querySelector('.product-tag__selected');
    const options = [...list.querySelectorAll('input')];

    // 고른 순서대로 담는다. 등록에 실패해 다시 열린 화면이면 전에 고른 순서(data-selected)를 되살린다
    let picked = (picker.dataset.selected || '').split(',')
      .map((value) => options.find((option) => option.value === value))
      .filter(Boolean);
    picked.forEach((option) => { option.checked = true; });

    const render = () => {
      picked = [...picked.filter((option) => option.checked),
        ...options.filter((option) => option.checked && !picked.includes(option))];
      const chips = picked.map((option) => {
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = 'product-tag__item';
        const remove = document.createElement('span');
        remove.textContent = '×';
        // AI가 추천한 색상은 사진에서 계산한 비율을 함께 보여준다
        const ratio = option.dataset.ratio ? [` ${option.dataset.ratio}%`] : [];
        chip.append(...option.nextElementSibling.cloneNode(true).childNodes, ...ratio, remove);
        chip.setAttribute('aria-label', `${option.nextElementSibling.textContent.trim()} 빼기`);
        chip.addEventListener('click', () => {
          option.checked = false;
          render();
        });
        return chip;
      });
      // 체크박스는 화면에 놓인 순서로 전송되므로, 고른 순서를 지키려고 따로 담아 보낸다
      const values = picked.filter((option) => option.dataset.name).map((option) => {
        const value = document.createElement('input');
        value.type = 'hidden';
        value.name = option.dataset.name;
        value.value = option.value;
        return value;
      });
      selected.replaceChildren(...(chips.length ? chips : ['아직 고르지 않았어요.']), ...values);
      if (picked.length) picker.querySelector('[data-required]').textContent = '';
    };

    button.addEventListener('click', () => {
      list.hidden = !list.hidden;
      button.setAttribute('aria-expanded', String(!list.hidden));
    });
    list.addEventListener('change', render);
    // AI가 추천한 태그로 바꾼다. 받은 순서대로 골라서 첫 번째 색상이 대표색이 된다
    picker.addEventListener('pick', (event) => {
      options.forEach((option) => {
        const tag = event.detail.find(({ id }) => option.value === String(id));
        option.checked = Boolean(tag);
        option.dataset.ratio = tag?.colorRatio == null ? '' : Math.round(tag.colorRatio * 100);
      });
      picked = event.detail.map(({ id }) => options.find((option) => option.value === String(id))).filter(Boolean);
      render();
    });
    render();
  });

  // 문구 직접 등록: 두 번 전송되지 않게 버튼을 잠근다. 태그를 골랐는지는 태그 선택란(preference.html)에서 먼저 확인한다
  const writeForm = document.querySelector('form[data-write]');
  writeForm?.addEventListener('submit', (event) => {
    if (event.defaultPrevented) return;
    writeForm.querySelector('button[type="submit"]').disabled = true;
  });
  // 뒤로 가기로 돌아오면 잠긴 버튼을 다시 푼다
  window.addEventListener('pageshow', () => {
    if (writeForm) writeForm.querySelector('button[type="submit"]').disabled = false;
  });

  const input = document.getElementById('image');
  if (!input) return;

  const preview = document.getElementById('image-preview');
  const placeholder = preview.innerHTML;
  const error = document.getElementById('image-error');
  let url;

  // AI 자동 태깅: 고른 사진을 분석해 색상·테마를 자동으로 고른다. 결과는 회원이 바꿀 수 있다
  const aiButton = document.querySelector('[data-ai-tag]');
  const aiMessage = document.querySelector('[data-ai-message]');
  const aiLabel = aiButton.querySelector('span');
  const analysisField = writeForm.elements.analysisId;
  let analysisId;
  const pickTags = (type, tags) => document.getElementById(`${type.toLowerCase()}-list`).closest('[data-tag-picker]')
    .dispatchEvent(new CustomEvent('pick', { detail: tags.filter((tag) => tag.type === type) }));

  aiButton.addEventListener('click', async () => {
    const file = input.files[0];
    if (!file) {
      aiMessage.textContent = '문구 사진을 먼저 골라 주세요.';
      return;
    }

    const body = new FormData();
    body.append('image', file);
    body.append('targetType', aiButton.dataset.targetType);
    if (analysisId) body.append('analysisId', analysisId);

    let retryAllowed = true;
    aiButton.disabled = true;
    aiLabel.textContent = '분석 중…';
    aiMessage.textContent = '사진을 분석하고 있어요. 최대 1분 30초쯤 걸릴 수 있어요.';
    try {
      const response = await fetch(aiButton.dataset.url, {
        method: 'POST', headers: { Accept: 'application/json', [csrfHeader]: csrfToken }, body,
      });
      const result = await response.json().catch(() => ({}));
      analysisId = result.analysisId || analysisId;
      retryAllowed = result.retryAllowed ?? true;
      if (input.files[0] !== file) {
        aiMessage.textContent = '사진이 바뀌어서 분석 결과를 넣지 않았어요.';
      } else if (response.ok) {
        pickTags('COLOR', result.tags);
        pickTags('THEME', result.tags);
        analysisField.value = analysisId;
        aiMessage.textContent = '색상과 테마를 골랐어요. 확인하고 바꿀 수 있어요.';
      } else {
        aiMessage.textContent = result.analysisId ? result.message
          : { 400: '읽을 수 없는 사진이에요. 다른 사진을 골라 주세요.' }[response.status]
            || ERROR_MESSAGES[response.status] || '태그를 만들지 못했어요. 태그를 직접 골라 주세요.';
      }
    } catch {
      aiMessage.textContent = '인터넷 연결을 확인한 뒤 다시 시도해 주세요.';
    } finally {
      aiLabel.textContent = 'AI 자동 태깅';
      aiButton.disabled = !retryAllowed;
    }
  });

  input.addEventListener('change', () => {
    URL.revokeObjectURL(url);
    url = undefined;
    error.textContent = '';
    preview.innerHTML = placeholder;
    // 사진이 바뀌면 전 사진에서 추천한 태그를 지운다
    if (analysisField.value) {
      analysisField.value = '';
      pickTags('COLOR', []);
      pickTags('THEME', []);
      aiMessage.textContent = '';
    }

    const file = input.files[0];
    if (!file) return;

    if (!ALLOWED_TYPES.includes(file.type) || file.size > MAX_SIZE) {
      input.value = '';
      error.textContent = 'JPG, PNG, WEBP 사진을 10MB 이하로 올려 주세요.';
      return;
    }

    url = URL.createObjectURL(file);
    const image = document.createElement('img');
    image.src = url;
    image.alt = '고른 문구 사진';
    preview.replaceChildren(image);
  });
})();
