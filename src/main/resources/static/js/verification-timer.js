function createVerificationTimer(element, onExpire, suffix = () => '') {
  let timerId = null;

  function stopTimer() {
    if (timerId !== null) clearInterval(timerId);
    timerId = null;
    element.textContent = '';
  }

  function startTimer(seconds) {
    stopTimer();
    let left = seconds;
    const tick = () => {
      if (left <= 0) {
        stopTimer();
        onExpire();
        return;
      }
      const remaining = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
      element.textContent = `남은 시간 ${remaining}${suffix()}`;
      left -= 1;
    };
    timerId = setInterval(tick, 1000);
    tick();
  }

  return { startTimer, stopTimer };
}
