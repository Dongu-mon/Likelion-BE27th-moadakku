/* 모꾸 플러스: 토스 카드 등록창 → 결제 정보 확인 → 결제 → 완료 화면, 유예 중 수동결제, 환불 */
(() => {
  'use strict';

  const box = document.getElementById('plusBox');
  const subscribeButton = document.getElementById('subscribeButton');
  if (!box) return;

  const { apiUrl, plusUrl, manageUrl, checkoutUrl, completeUrl, clientKey, customerKey } = box.dataset;
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const messageBox = document.getElementById('plusMessage');
  const errorBox = document.getElementById('plusError');

  const showMessage = (text) => {
    messageBox.textContent = text;
    messageBox.hidden = !text;
    errorBox.hidden = true;
  };

  const showError = (text) => {
    errorBox.textContent = text;
    errorBox.hidden = false;
    messageBox.hidden = true;
  };

  // 관리 화면으로 옮긴 뒤에도 완료 메시지 표시
  const MESSAGE_KEY = 'plusMessage';
  const moveToManage = (text) => {
    sessionStorage.setItem(MESSAGE_KEY, text);
    window.location.replace(manageUrl);
  };

  const savedMessage = sessionStorage.getItem(MESSAGE_KEY);
  if (savedMessage) {
    sessionStorage.removeItem(MESSAGE_KEY);
    showMessage(savedMessage);
  }

  const post = async (url, body) => {
    const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    const res = await fetch(url, { method: 'POST', headers, body: body ? JSON.stringify(body) : undefined })
      .catch(() => { throw new Error('서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'); });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      const error = new Error(data.message || '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
      error.status = res.status;
      throw error;
    }
    return data;
  };

  // 결제 내역
  const PAGE_SIZE = 10;
  const historyBox = document.getElementById('paymentHistory');
  const emptyText = document.getElementById('paymentEmpty');
  const paymentList = document.getElementById('paymentList');
  const moreButton = document.getElementById('paymentMoreButton');
  let nextPage = 0;

  const span = (className, text) => {
    const element = document.createElement('span');
    element.className = className;
    element.textContent = text;
    return element;
  };

  // 2026.12.28 형식
  const toDate = (value) => new Date(value)
    .toLocaleDateString('ko-KR', { year: 'numeric', month: '2-digit', day: '2-digit' })
    .replace(/\.$/, '').replaceAll('. ', '.');

  const createPaymentItem = (payment) => {
    const refunded = payment.status === 'REFUNDED';
    const item = document.createElement('li');
    item.className = refunded ? 'plus__payment plus__payment--refunded' : 'plus__payment';
    item.append(
      span('plus__payment-date', refunded
        ? `${toDate(payment.approvedAt)} (환불 ${toDate(payment.refundedAt)})`
        : toDate(payment.approvedAt)),
      span('plus__payment-status', refunded ? '환불됨' : '결제 완료'),
      span('plus__payment-amount', `${payment.amount.toLocaleString('ko-KR')}원`),
    );
    return item;
  };

  const loadPayments = async (page) => {
    moreButton.disabled = true;
    try {
      const res = await fetch(`${apiUrl}?page=${page}&size=${PAGE_SIZE}`, { headers: { Accept: 'application/json' } });
      if (!res.ok) throw new Error();
      const data = await res.json();
      if (page === 0) paymentList.replaceChildren();
      paymentList.append(...data.items.map(createPaymentItem));
      nextPage = page + 1;
      historyBox.hidden = data.totalElements === 0;
      emptyText.hidden = data.totalElements > 0;
      moreButton.hidden = nextPage >= data.totalPages;
    } catch (error) {
      showError('결제 내역을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      moreButton.disabled = false;
    }
  };

  if (historyBox) {
    moreButton.addEventListener('click', () => loadPayments(nextPage));
    loadPayments(0);
  }

  // 유예 중 수동결제: 등록한 카드로 바로 결제한다
  const manualPayButton = document.getElementById('manualPayButton');
  manualPayButton?.addEventListener('click', async () => {
    manualPayButton.disabled = true;
    showMessage('결제하고 있어요. 창을 닫지 말고 잠시만 기다려 주세요.');
    try {
      const result = await post(`${apiUrl}/manual`);
      const end = new Date(result.periodEnd).toLocaleDateString('ko-KR');
      moveToManage(`결제가 완료되었어요! ${end}까지 이용할 수 있어요.`);
    } catch (error) {
      showError(error.message);
      manualPayButton.disabled = false;
    }
  });

  // 환불
  const refundButton = document.getElementById('refundButton');
  refundButton?.addEventListener('click', async () => {
    if (!window.confirm('환불할까요? 모꾸 플러스 이용이 바로 종료되고, 오늘은 다시 구독할 수 없어요.')) return;
    refundButton.disabled = true;
    showMessage('환불하고 있어요. 창을 닫지 말고 잠시만 기다려 주세요.');
    try {
      await post(`${apiUrl}/${refundButton.dataset.paymentId}/refund`);
      moveToManage('환불이 완료되었어요. 모꾸 플러스 이용이 종료되었어요.');
    } catch (error) {
      showError(error.message);
      refundButton.disabled = false;
    }
  });

  // 최종 결제 확인: 동의해야 결제 버튼을 누를 수 있음
  const payButton = document.getElementById('payButton');
  const agreeCheck = document.getElementById('agreeCheck');
  const retryButton = document.getElementById('confirmRetryButton');
  const checkoutCancel = document.getElementById('checkoutCancel');
  let paymentId = null;

  const updatePayButton = () => { payButton.disabled = !agreeCheck.checked; };

  const confirmPayment = async () => {
    retryButton.disabled = true;
    showMessage('결제하고 있어요. 창을 닫지 말고 잠시만 기다려 주세요.');
    try {
      await post(`${apiUrl}/${paymentId}/confirm`);
      window.location.replace(`${completeUrl}?paymentId=${paymentId}`);
    } catch (error) {
      showError(error.message);
      // 400·409는 실패 확정이라 새로 결제, 나머지는 결과를 모르니 같은 결제를 다시 확인
      const failed = error.status === 400 || error.status === 409;
      payButton.hidden = !failed;
      retryButton.hidden = failed;
      retryButton.disabled = false;
      checkoutCancel.hidden = !failed;
      agreeCheck.disabled = !failed;
      updatePayButton();
    }
  };

  const pay = async () => {
    payButton.disabled = true;
    agreeCheck.disabled = true;
    checkoutCancel.hidden = true;
    showMessage('결제를 준비하고 있어요.');
    try {
      const payment = await post(apiUrl);
      paymentId = payment.paymentId;
    } catch (error) {
      showError(error.message);
      agreeCheck.disabled = false;
      checkoutCancel.hidden = false;
      updatePayButton();
      return;
    }
    await confirmPayment();
  };

  if (payButton) {
    updatePayButton();
    agreeCheck.addEventListener('change', updatePayButton);
    payButton.addEventListener('click', pay);
    retryButton.addEventListener('click', confirmPayment);
  }

  if (!subscribeButton) return;   // 구독 버튼은 안내 화면에만 있음

  // 구독 버튼: 토스 카드 등록창을 연다. 끝나면 토스가 successUrl이나 failUrl로 보내 준다
  const openCardWindow = async () => {
    if (!clientKey || typeof window.TossPayments !== 'function') {
      showError('결제창을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
      return;
    }
    subscribeButton.disabled = true;
    try {
      const payment = window.TossPayments(clientKey).payment({ customerKey });
      await payment.requestBillingAuth({
        method: 'CARD',
        successUrl: `${window.location.origin}${plusUrl}/success`,
        failUrl: `${window.location.origin}${plusUrl}/fail`,
      });
    } catch (error) {
      showError(error.code === 'USER_CANCEL' ? '카드 등록이 취소되었습니다' : (error.message || '카드를 등록하지 못했어요.'));
    } finally {
      subscribeButton.disabled = false;
    }
  };

  // 카드 등록 성공: 서버에 카드만 저장하고 결제 정보 확인 화면으로 이동
  const registerCard = async (authKey, returnedCustomerKey) => {
    subscribeButton.hidden = true;
    showMessage('카드를 등록하고 있어요.');
    try {
      await post(`${apiUrl}/card`, { authKey, customerKey: returnedCustomerKey });
      window.location.replace(checkoutUrl);
    } catch (error) {
      showError(error.message);
      subscribeButton.hidden = false;
    }
  };

  subscribeButton.addEventListener('click', openCardWindow);

  const params = new URLSearchParams(window.location.search);
  const path = window.location.pathname;
  if (path !== plusUrl) {
    // 새로고침해도 같은 인증 값으로 다시 요청하지 않도록 주소를 먼저 되돌린다
    window.history.replaceState(null, '', plusUrl);
  }

  if (path === `${plusUrl}/success` && params.get('authKey') && params.get('customerKey')) {
    registerCard(params.get('authKey'), params.get('customerKey'));
  } else if (path === `${plusUrl}/fail`) {
    const canceled = ['PAY_PROCESS_CANCELED', 'USER_CANCEL'].includes(params.get('code'));
    showError(canceled ? '카드 등록이 취소되었습니다' : '카드를 등록하지 못했어요. 다시 시도해 주세요.');
  }
})();
