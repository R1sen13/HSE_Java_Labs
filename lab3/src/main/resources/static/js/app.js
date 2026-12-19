const state = {
    users: [],
    movies: [],
    screenings: [],
    seats: [],
    selectedSeatIds: new Set(),
    reservation: null,
    timerHandle: null,
    pollingHandle: null
};

const $ = (id) => document.getElementById(id);

async function requestJson(url, options = {}) {
    const response = await fetch(url, {
        headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
        ...options
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(body.message || `Ошибка HTTP ${response.status}`);
    }
    return body;
}

function showMessage(message, error = false) {
    const element = $('message');
    element.textContent = message;
    element.hidden = false;
    element.classList.toggle('error', error);
    window.clearTimeout(showMessage.timeout);
    showMessage.timeout = window.setTimeout(() => { element.hidden = true; }, 5000);
}

function fillSelect(select, items, value, label) {
    const element = $(select);
    element.replaceChildren();
    items.forEach(item => {
        const option = document.createElement('option');
        option.value = item[value];
        option.textContent = label(item);
        element.append(option);
    });
}

async function loadUsers() {
    state.users = await requestJson('/api/users');
    fillSelect('userSelect', state.users, 'id', user => `${user.username} (${user.email})`);
}

async function loadMovies() {
    state.movies = await requestJson('/api/movies');
    fillSelect('movieSelect', state.movies, 'id', movie => `${movie.title} · ${movie.duration} мин.`);
    await loadScreenings();
}

async function loadScreenings() {
    const movieId = $('movieSelect').value;
    state.screenings = await requestJson(`/api/screenings?movieId=${movieId}`);
    fillSelect('screeningSelect', state.screenings, 'id', screening =>
        new Date(screening.startTime).toLocaleString('ru-RU', { dateStyle: 'short', timeStyle: 'short' }));
    await loadSeats();
}

async function loadSeats(silent = false) {
    const screeningId = $('screeningSelect').value;
    if (!screeningId) return;
    const seats = await requestJson(`/api/screenings/${screeningId}/seats`);
    const availableIds = new Set(seats.filter(seat => seat.status === 'AVAILABLE').map(seat => seat.seatId));
    state.selectedSeatIds = new Set([...state.selectedSeatIds].filter(id => availableIds.has(id)));
    state.seats = seats;
    renderSeats();
    const screening = state.screenings.find(item => String(item.id) === String(screeningId));
    $('screeningInfo').textContent = screening
        ? `Зал ${screening.hallId} · ${new Date(screening.startTime).toLocaleString('ru-RU')}`
        : '';
    updateSelection();
}

function renderSeats() {
    const map = $('seatMap');
    map.replaceChildren();
    let lastRow = null;
    state.seats.forEach(seat => {
        if (lastRow !== seat.rowNumber) {
            const rowLabel = document.createElement('div');
            rowLabel.className = 'seat-row-label';
            rowLabel.textContent = `Ряд ${seat.rowNumber}`;
            map.append(rowLabel);
            lastRow = seat.rowNumber;
        }
        const button = document.createElement('button');
        const selected = state.selectedSeatIds.has(seat.seatId);
        button.className = `seat ${seat.status.toLowerCase()}${selected ? ' selected' : ''}`;
        button.textContent = seat.seatNumber;
        button.title = `${seat.rowNumber} ряд, ${seat.seatNumber} место · ${seat.price} ₽`;
        button.disabled = seat.status !== 'AVAILABLE';
        button.addEventListener('click', () => {
            if (state.selectedSeatIds.has(seat.seatId)) state.selectedSeatIds.delete(seat.seatId);
            else state.selectedSeatIds.add(seat.seatId);
            renderSeats();
            updateSelection();
        });
        map.append(button);
    });
}

function updateSelection() {
    const selected = state.seats.filter(seat => state.selectedSeatIds.has(seat.seatId));
    const total = selected.reduce((sum, seat) => sum + Number(seat.price), 0);
    $('selectionInfo').textContent = selected.length
        ? `Выбрано мест: ${selected.length}, сумма: ${total.toFixed(2)} ₽`
        : 'Места не выбраны';
    $('reserveButton').disabled = selected.length === 0;
}

async function createReservation() {
    const request = {
        userId: Number($('userSelect').value),
        screeningId: Number($('screeningSelect').value),
        seatIds: [...state.selectedSeatIds].sort((a, b) => a - b)
    };
    state.reservation = await requestJson('/api/reservations', {
        method: 'POST',
        body: JSON.stringify(request)
    });
    state.selectedSeatIds.clear();
    renderReservation();
    await loadSeats(true);
    await loadStatistics();
    showMessage('Места временно забронированы. Подтвердите оплату.');
}

function renderReservation() {
    const reservation = state.reservation;
    $('reservationCard').hidden = !reservation;
    if (!reservation) return;
    $('reservationInfo').textContent = `№${reservation.reservationId} · места ${reservation.seatIds.join(', ')} · ${reservation.totalAmount} ₽ · статус ${reservation.status}`;
    const active = reservation.status === 'HELD';
    $('payButton').disabled = !active;
    $('cancelButton').disabled = !active;
    startTimer(reservation.expiresAt, active, reservation.status);
}

function startTimer(expiresAt, active, status) {
    window.clearInterval(state.timerHandle);
    if (!active) {
        $('timer').textContent = status === 'PAID' ? 'Оплачено' : status === 'CANCELLED' ? 'Отменено' : 'Срок истёк';
        return;
    }
    const update = () => {
        const seconds = Math.max(0, Math.ceil((new Date(expiresAt) - Date.now()) / 1000));
        $('timer').textContent = active && seconds > 0 ? `Осталось ${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}` : 'Срок истёк';
        if (seconds === 0) {
            $('payButton').disabled = true;
            $('cancelButton').disabled = true;
        }
    };
    update();
    state.timerHandle = window.setInterval(update, 1000);
}

async function confirmPayment() {
    const userId = $('userSelect').value;
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/confirm-payment`, {
        method: 'POST', headers: { 'X-User-Id': userId }
    });
    renderReservation();
    await loadSeats(true);
    await loadStatistics();
    showMessage('Оплата подтверждена. Бронь стала проданной.');
}

async function cancelReservation() {
    const userId = $('userSelect').value;
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/cancel`, {
        method: 'POST', headers: { 'X-User-Id': userId }
    });
    renderReservation();
    await loadSeats(true);
    await loadStatistics();
    showMessage('Бронь отменена, места освобождены.');
}

async function loadStatistics() {
    const stats = await requestJson('/api/statistics');
    const reasons = Object.entries(stats.failureReasons || {}).map(([reason, count]) => `${reason}: ${count}`).join(', ') || 'нет';
    $('statistics').innerHTML = `
        <div class="stat">Всего попыток<strong>${stats.totalAttempts}</strong></div>
        <div class="stat">Успешных<strong>${stats.successfulAttempts}</strong></div>
        <div class="stat">Неуспешных<strong>${stats.failedAttempts}</strong></div>
        <div class="stat">Процент успеха<strong>${Number(stats.successRate).toFixed(1)}%</strong></div>
        <div class="stat">Удерживается мест<strong>${stats.heldSeats}</strong></div>
        <div class="stat">Продано мест<strong>${stats.soldSeats}</strong></div>
        <div class="stat">Истёкших броней<strong>${stats.expiredReservations}</strong></div>
        <div class="stat stat-wide">Причины отказов<strong>${reasons}</strong></div>`;
}

async function safely(action) {
    try { await action(); }
    catch (error) { showMessage(error.message, true); }
}

$('movieSelect').addEventListener('change', () => safely(loadScreenings));
$('screeningSelect').addEventListener('change', () => safely(loadSeats));
$('reserveButton').addEventListener('click', () => safely(createReservation));
$('payButton').addEventListener('click', () => safely(confirmPayment));
$('cancelButton').addEventListener('click', () => safely(cancelReservation));
$('refreshStats').addEventListener('click', () => safely(loadStatistics));

safely(async () => {
    await loadUsers();
    await loadMovies();
    await loadStatistics();
    state.pollingHandle = window.setInterval(() => safely(() => loadSeats(true)), 4000);
});
