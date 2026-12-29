// 조합 추천 화면 (기준 문구 선택 / 오늘의 문구 조합)
// 모두 JSON API를 부른다: 조합 추천, 대체 문구 추천, 참고 작품 추천
(() => {
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
  const loginUrl = document.querySelector('a[href$="/auth/login"]')?.getAttribute('href') || '/auth/login';
  const message = document.getElementById('recoMessage');

  const show = (text) => {
    if (!message) return;
    message.textContent = text;
    message.hidden = false;
  };
  const hide = () => { if (message) message.hidden = true; };

  const post = (url, body) => {
    const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    return fetch(url, { method: 'POST', headers, body: body === undefined ? undefined : JSON.stringify(body) });
  };
  // 응답을 읽는다. 로그인이 풀렸으면 로그인 화면으로 보낸다
  const read = async (res) => {
    if (res.redirected || res.status === 401) { window.location.href = loginUrl; return null; }
    return res.json().catch(() => ({}));
  };
  const newRequestKey = () => (window.crypto?.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`);

  // 요소를 만든다. 사용자 데이터는 textContent로만 넣는다
  const el = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  };
  const photo = (imageUrl, labelText) => {
    const box = el('span', 'product-photo');
    if (imageUrl) {
      const img = el('img');
      img.src = imageUrl;
      img.alt = '';
      img.loading = 'lazy';
      box.append(img);
    } else {
      box.append(el('span', null, '사진 없음'));
    }
    if (labelText) box.append(el('span', 'reco-combo__label', labelText));
    return box;
  };

  // ───────── 기준 문구 선택: 고르면 "조합 추천받기"가 켜지고, 누르면 추천을 받는다 ─────────
  const startButton = document.getElementById('recoStart');
  if (startButton) {
    const MESSAGES = {
      400: '조합을 만들 수 없어요. 보유 중인 문구 수를 확인해 주세요.',
      404: '고를 수 없는 문구예요. 목록을 새로고침해 주세요.',
      409: '같은 요청이 겹쳤어요. 잠시 뒤에 다시 눌러 주세요.',
      429: '오늘 무료 추천 횟수를 모두 사용했어요.',
    };
    const radios = () => [...document.querySelectorAll('input[name="baseItem"]')];
    const selected = () => radios().find((radio) => radio.checked);
    const sync = () => { startButton.disabled = busy || !selected(); };

    let busy = false;
    document.addEventListener('change', (event) => {
      if (event.target.name === 'baseItem') { hide(); sync(); }
    });
    window.addEventListener('pageshow', sync);   // 뒤로 가기로 돌아오면 브라우저가 선택을 되살린다

    startButton.addEventListener('click', async () => {
      const radio = selected();
      if (busy || !radio) return;
      busy = true;
      sync();
      hide();
      try {
        const res = await post('/api/me/recommendations/combinations',
          { baseItemId: Number(radio.value), requestKey: newRequestKey() });
        const data = await read(res);
        if (data === null) return;
        if (!res.ok) {
          show(data.message || MESSAGES[res.status] || '추천을 만들지 못했어요. 잠시 뒤에 다시 시도해 주세요.');
          busy = false;
          sync();
          return;
        }
        // 저장된 결과 화면으로 이동 (새로고침해도 다시 추천되지 않는다)
        window.location.href = `/recommend?session=${data.sessionId}`;
      } catch (e) {
        show('네트워크 오류가 났어요. 잠시 뒤에 다시 시도해 주세요.');
        busy = false;
        sync();
      }
    });
    sync();
  }

  // ───────── 오늘의 문구 조합 ─────────
  const result = document.getElementById('recoResult');
  if (!result) return;
  const combinationId = result.dataset.combinationId;
  const isPlus = result.dataset.plus === 'true';

  // 문구를 바꾼 뒤에는 저장된 조합과 달라서, 기록 화면에는 문구 ID로 넘긴다
  const recordLink = document.getElementById('recoRecord');
  const updateRecordLink = () => {
    const ids = [...result.querySelectorAll('.reco-combo__item')].map((item) => item.dataset.itemId);
    recordLink.href = `/me/product-uses/new?${ids.map((id) => `itemIds=${id}`).join('&')}`;
  };

  // 교체: 같은 종류의 대체 후보를 받아서 고르면 그 카드를 바꾼다
  // 서버는 저장된 조합의 문구로 자리를 알아보므로, 처음 문구 ID를 따로 들고 있다가 보낸다 (문구를 바꿔도 그대로)
  result.querySelectorAll('.reco-combo__item').forEach((card) => { card.dataset.originalId = card.dataset.itemId; });
  const currentItemIds = () => [...result.querySelectorAll('.reco-combo__item')].map((item) => Number(item.dataset.itemId));
  const swapPanel = document.getElementById('recoSwap');
  const swapList = document.getElementById('recoSwapList');
  const swapReason = document.getElementById('recoSwapReason');
  const swapTitle = document.getElementById('recoSwapTitle');
  const closeSwap = () => { swapPanel.hidden = true; swapList.replaceChildren(); };
  document.getElementById('recoSwapClose')?.addEventListener('click', closeSwap);

  const replaceCard = (card, item) => {
    card.dataset.itemId = item.userProductId;
    const href = `/products/${item.productId}`;
    const label = card.querySelector('.reco-combo__label').textContent;
    card.querySelector('.product-card').replaceChildren(photo(item.imageUrl, label));
    card.querySelector('.product-card').href = href;
    const name = card.querySelector('.reco-combo__name');
    name.textContent = item.name;
    name.href = href;
    card.querySelector('.reco-combo__cat').textContent = item.categoryName;
    updateRecordLink();
  };

  const SWAP_MESSAGES = {
    400: '바꿀 수 없는 문구예요.',
    403: '문구 교체는 모꾸 플러스 전용 기능입니다.',
    404: '조합의 문구를 찾을 수 없어요. 새로고침해 주세요.',
  };
  result.querySelectorAll('[data-reco-swap]').forEach((button) => button.addEventListener('click', async () => {
    if (!isPlus) return;
    const card = button.closest('.reco-combo__item');
    hide();
    button.disabled = true;
    try {
      const res = await post(`/api/me/recommendations/combinations/${combinationId}/alternatives`,
        { replaceItemId: Number(card.dataset.originalId), currentItemIds: currentItemIds() });
      const data = await read(res);
      if (data === null) return;
      if (!res.ok) {
        show(data.message || SWAP_MESSAGES[res.status] || '대체 문구를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요.');
        return;
      }
      swapTitle.textContent = `“${card.querySelector('.reco-combo__name').textContent}” 대신 쓸 문구`;
      swapReason.textContent = data.reasonSummary || '';
      swapList.replaceChildren(...(data.alternatives || []).map((item) => {
        const li = el('li', 'reco-swap__item');
        li.append(photo(item.imageUrl));
        li.append(el('span', 'product-card__name', item.name));
        li.append(el('span', 'reco-combo__cat', [item.artistName, item.categoryName].filter(Boolean).join(' · ')));
        const choose = el('button', 'btn btn--dark btn--sm', '이 문구로 교체');
        choose.type = 'button';
        choose.addEventListener('click', () => { replaceCard(card, item); closeSwap(); });
        li.append(choose);
        return li;
      }));
      swapPanel.hidden = false;
      swapPanel.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    } catch (e) {
      show('네트워크 오류가 났어요. 잠시 뒤에 다시 시도해 주세요.');
    } finally {
      button.disabled = false;
    }
  }));

  // 참고 작품: 플러스 회원이 버튼을 눌렀을 때만 불러온다 (누르면 플러스 기능 사용으로 기록돼 환불 불가)
  const refsList = document.getElementById('recoRefsList');
  const refsMessage = document.getElementById('recoRefsMessage');
  const refsStart = document.getElementById('recoRefsStart');
  const refsButton = document.getElementById('recoRefsButton');
  if (isPlus && refsList && refsButton) {
    refsButton.addEventListener('click', async () => {
      refsButton.disabled = true;
      refsMessage.hidden = true;
      try {
        const res = await post(`/api/me/recommendations/combinations/${combinationId}/reference-posts`);
        const data = await read(res);
        if (data === null) return;
        const posts = data.referencePosts || [];
        if (!res.ok) throw new Error(String(res.status));
        if (posts.length === 0) {
          refsStart.hidden = true;
          refsMessage.textContent = '비슷한 작품이 아직 없어요.';
          refsMessage.hidden = false;
          return;
        }
        refsList.replaceChildren(...posts.slice(0, 6).map((p) => {
          const li = el('li');
          const link = el('a', 'product-card');
          link.href = `/posts/${p.postId}`;
          link.append(photo(p.imageUrl));
          const caption = el('span', 'reco-refs__caption');
          caption.append(el('span', null, p.caption || p.reasonSummary || (p.tags || []).join(' · ')));
          if (p.likeCount !== undefined && p.likeCount !== null) caption.append(el('span', 'reco-refs__likes', `♡ ${p.likeCount}`));
          link.append(caption);
          li.append(link);
          return li;
        }));
        refsStart.hidden = true;   // 불러왔으면 버튼과 안내를 숨긴다
      } catch (e) {
        refsMessage.textContent = '비슷한 작품을 아직 불러오지 못했어요.';
        refsMessage.hidden = false;
        refsButton.disabled = false;   // 실패하면 다시 누를 수 있게
      }
    });
  }
})();
