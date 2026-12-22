/* 작품 상세: 썸네일로 큰 사진 바꾸기, 좋아요 토글, 삭제 확인 */
(() => {
  'use strict';

  const card = document.querySelector('.detail-card');
  if (!card) return;

  /* ---------- 사진 전환 ---------- */
  const main = document.getElementById('galleryMain');
  const badge = document.getElementById('galleryBadge');
  const thumbs = Array.from(document.querySelectorAll('.gallery__thumb'));

  thumbs.forEach((btn) => btn.addEventListener('click', () => {
    if (!main) return;
    main.src = btn.dataset.src;
    thumbs.forEach((b) => b.classList.toggle('is-selected', b === btn));
    if (badge) badge.textContent = `${Number(btn.dataset.index) + 1} / ${thumbs.length}`;
  }));

  /* ---------- 좋아요 ---------- */
  const likeBtn = document.getElementById('btnLike');
  const likeCount = document.getElementById('likeCount');
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  likeBtn.addEventListener('click', async () => {
    likeBtn.disabled = true;
    try {
      const headers = { Accept: 'application/json' };
      if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

      const res = await fetch(card.dataset.likeUrl, { method: 'POST', headers });

      // 로그인하지 않았으면 서버가 로그인 화면으로 보냅니다 → 그대로 이동
      if (res.redirected || res.status === 401 || res.status === 403) {
        window.location.href = card.dataset.loginUrl;
        return;
      }
      if (!res.ok) throw new Error(res.status);

      const data = await res.json();
      likeBtn.classList.toggle('is-liked', data.liked);
      likeBtn.setAttribute('aria-pressed', String(data.liked));
      likeCount.textContent = data.likeCount;
    } catch (e) {
      alert('좋아요를 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      likeBtn.disabled = false;
    }
  });

  /* ---------- 삭제 확인 ---------- */
  const deleteForm = document.getElementById('deleteForm');
  if (deleteForm) {
    deleteForm.addEventListener('submit', (ev) => {
      if (!confirm('이 작품을 삭제할까요? 삭제하면 되돌릴 수 없어요.')) ev.preventDefault();
    });
  }
})();
