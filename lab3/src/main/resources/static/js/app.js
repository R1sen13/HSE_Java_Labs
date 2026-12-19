const state = {
    page: 'user',
    movies: [],
    screenings: [],
    seats: [],
    user: null,
    submitting: false,
    selectedMovieId: null,
    selectedScreeningId: null,
    selectedSeatIds: new Set(),
    reservation: null,
    timerHandle: null,
    pollingHandle: null
};

const $ = (id) => document.getElementById(id);
const pages = ['user', 'seats', 'payment', 'stats'];

async function requestJson(url, options = {}) {
    const response = await fetch(url, {
        headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
        ...options
    });
    const body = await response.json().catch(() => ({}));
    if (response.status === 409 && url === '/api/reservations') await loadSeats();
    if (!response.ok) throw new Error(body.message || `Не удалось выполнить запрос (${response.status})`);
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

function safely(action) {
    return Promise.resolve(action()).catch(error => showMessage(error.message, true));
}

function money(value) {
    return `${Number(value || 0).toLocaleString('ru-RU')} ₽`;
}

function formatScreening(screening) {
    if (!screening) return 'Выберите сеанс';
    const date = new Date(screening.startTime);
    return `${date.toLocaleDateString('ru-RU', { day: 'numeric', month: 'long' })}, ${date.toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' })}, ${screening.format}, зал ${screening.hallId}`;
}

function setPage(page) {
    state.page = page;
    $('ticketsNav').hidden = page === 'user';
    $('statsNav').hidden = page === 'user';
    pages.forEach(name => { $(`${name}Page`).hidden = name !== page; });
    $('ticketsNav').classList.toggle('active', page !== 'stats');
    $('statsNav').classList.toggle('active', page === 'stats');

}

function renderMovies() {
    const container = $('movieCards');
    container.replaceChildren();
    state.movies.forEach(movie => {
        const card = document.createElement('button');
        card.type = 'button';
        card.className = `movie-card${state.selectedMovieId === movie.id ? ' selected' : ''}`;
        card.setAttribute('aria-pressed', state.selectedMovieId === movie.id);
        const poster = document.createElement('img');
        poster.alt = '';
        poster.src = '/posters/' + movie.id + '.jpg';
        const details = document.createElement('span');
        const title = document.createElement('span');
        title.className = 'movie-title';
        title.textContent = movie.title;
        const meta = document.createElement('span');
        meta.className = 'movie-meta';
        meta.textContent = `${movie.duration} мин`;
        details.append(title, meta);
        card.append(poster, details);
        card.addEventListener('click', () => safely(() => selectMovie(movie.id)));
        container.append(card);
    });
}

function renderScreenings() {
    const container = $('screeningCards');
    container.replaceChildren();
    state.screenings.forEach(screening => {
        const card = document.createElement('button');
        card.type = 'button';
        card.className = `screening-card${state.selectedScreeningId === screening.id ? ' selected' : ''}`;
        const date = new Date(screening.startTime);
        const time = document.createElement('span');
        time.className = 'screening-time';
        time.textContent = date.toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' });
        const format = document.createElement('span');
        format.className = 'screening-format';
        format.textContent = screening.format;
        const room = document.createElement('span');
        room.className = 'screening-room';
        room.textContent = `${date.toLocaleDateString('ru-RU', { day: 'numeric', month: 'short' })}, зал ${screening.hallId}`;
        card.append(time, format, room);
        card.addEventListener('click', () => safely(() => selectScreening(screening.id)));
        container.append(card);
    });
}

function renderSeatMap(containerId, interactive) {
    const map = $(containerId);
    map.replaceChildren();
    let lastRow = null;
    state.seats.forEach(seat => {
        if (lastRow !== seat.rowNumber) {
            const rowLabel = document.createElement('div');
            rowLabel.className = 'seat-row-label';
            rowLabel.textContent = seat.rowNumber;
            map.append(rowLabel);
            lastRow = seat.rowNumber;
        }

        const selected = interactive && state.selectedSeatIds.has(seat.seatId);
        const button = document.createElement('button');
        button.type = 'button';
        button.className = `seat ${seat.status.toLowerCase()}${selected ? ' selected' : ''}`;
        button.textContent = seat.seatNumber;
        button.title = `Ряд ${seat.rowNumber}, место ${seat.seatNumber} за ${money(seat.price)}`;
        button.disabled = interactive ? seat.status !== 'AVAILABLE' : true;
        if (interactive) {
            button.addEventListener('click', () => {
                if (state.selectedSeatIds.has(seat.seatId)) state.selectedSeatIds.delete(seat.seatId);
                else state.selectedSeatIds.add(seat.seatId);
                renderSeatMap('seatMap', true);
                updateOrder();
            });
        }
        map.append(button);
    });
}

function updateOrder() {
    const selected = state.seats.filter(seat => state.selectedSeatIds.has(seat.seatId));
    const movie = state.movies.find(item => item.id === state.selectedMovieId);
    const screening = state.screenings.find(item => item.id === state.selectedScreeningId);
    const total = selected.reduce((sum, seat) => sum + Number(seat.price), 0);
    const seatLabels = selected.map(seat => `ряд ${seat.rowNumber}, место ${seat.seatNumber}`);

    $('orderMovie').textContent = movie ? movie.title : 'Фильм не выбран';
    $('selectionTotal').textContent = money(total);
    const info = selected.length ? seatLabels.join('; ') : 'Выберите места';
    $('selectionInfo').textContent = state.user ? state.user.username + ', ' + info : 'Выберите, кто бронирует';
    $('reserveButton').disabled = state.submitting || !selected.length || !screening || !state.user;
}

async function loadUsers() {
    const users = await requestJson('/api/users');
    for (const user of users.sort((a, b) => a.id - b.id)) {
        const button = document.createElement('button');
        button.textContent = user.username;
        button.setAttribute('aria-pressed', 'false');
        button.onclick = () => {
            if (state.submitting) return;
            if (state.user !== user) state.selectedSeatIds.clear();
            state.user = user;
            $('currentUser').textContent = user.username;
            for (const item of $('users').children) {
                item.setAttribute('aria-pressed', item === button);
            }
            setPage('seats');
            renderSeatMap('seatMap', true);
            updateOrder();
            safely(loadSeats);
        };
        $('users').append(button);
    }
}

async function loadCatalog() {
    if (state.movies.length) {
        renderMovies();
        return;
    }
    state.movies = await requestJson('/api/movies');
    state.movies.sort((a, b) => a.id - b.id);
    renderMovies();
    if (state.movies.length) await selectMovie(state.selectedMovieId || state.movies[0].id);
}

async function selectMovie(movieId) {
    if (state.submitting) return;
    state.selectedMovieId = Number(movieId);
    state.selectedScreeningId = null;
    state.selectedSeatIds.clear();
    renderMovies();
    const screenings = await requestJson(`/api/screenings?movieId=${movieId}`);
    if (movieId !== state.selectedMovieId) return;
    state.screenings = screenings;
    renderScreenings();
    if (state.screenings.length) await selectScreening(state.selectedScreeningId || state.screenings[0].id);
}

async function selectScreening(screeningId) {
    if (state.submitting) return;
    state.selectedScreeningId = Number(screeningId);
    state.seats = [];
    $('seatMap').replaceChildren();
    updateOrder();
    state.selectedSeatIds.clear();
    renderScreenings();
    await loadSeats();
}

async function loadSeats() {
    if (!state.selectedScreeningId) return;
    const id = state.selectedScreeningId;
    const seats = await requestJson(`/api/screenings/${id}/seats`);
    if (id !== state.selectedScreeningId) return;
    state.seats = seats;
    const availableIds = new Set(state.seats.filter(seat => seat.status === 'AVAILABLE').map(seat => seat.seatId));
    state.selectedSeatIds = new Set([...state.selectedSeatIds].filter(id => availableIds.has(id)));
    renderSeatMap('seatMap', true);
    updateOrder();
    if (state.page === 'stats') renderStatsHall();
}

async function createReservation() {
    state.submitting = true;
    $('reserveButton').disabled = true;
    try {
        await reserveSeats();
    } finally {
        state.submitting = false;
        updateOrder();
    }
}

async function reserveSeats() {
    const reservation = await requestJson('/api/reservations', {
        method: 'POST',
        body: JSON.stringify({
            userId: state.user.id,
            screeningId: Number(state.selectedScreeningId),
            seatIds: [...state.selectedSeatIds].sort((a, b) => a - b)
        })
    });
    state.reservation = reservation;
    state.selectedSeatIds.clear();
    renderPayment();
    setPage('payment');
    await loadSeats();
    showMessage('Места забронированы. Осталось подтвердить оплату.');
}

function renderPayment() {
    const reservation = state.reservation;
    if (!reservation) return;
    const movie = state.movies.find(item => item.id === state.selectedMovieId);
    const screening = state.screenings.find(item => item.id === state.selectedScreeningId);
    const seatLabels = reservation.seatIds.map(seatId => {
        const seat = state.seats.find(item => item.seatId === seatId);
        return seat ? `ряд ${seat.rowNumber}, место ${seat.seatNumber}` : `место ${seatId}`;
    });
    $('reservationNumber').textContent = reservation.reservationId;
    $('paymentMovie').textContent = movie ? movie.title : 'Билеты в кино';
    $('paymentDetails').textContent = formatScreening(screening);
    $('paymentSeats').textContent = seatLabels.join('; ');
    $('paymentTotal').textContent = money(reservation.totalAmount);
    const active = reservation.status === 'HELD';
    $('paymentUser').textContent = state.user.username;
    $('payButton').disabled = !active;
    $('cancelButton').disabled = !active;
    startTimer(reservation.expiresAt, active, reservation.status);
}

function startTimer(expiresAt, active, status) {
    window.clearInterval(state.timerHandle);
    if (!active) {
        $('timer').textContent = status === 'PAID' ? 'Оплачено' : status === 'CANCELLED' ? 'Бронь отменена' : 'Время вышло';
        return;
    }
    const update = () => {
        const seconds = Math.max(0, Math.ceil((new Date(expiresAt) - Date.now()) / 1000));
        $('timer').textContent = seconds > 0
            ? `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
            : 'Время вышло';
        if (seconds === 0) {
            $('payButton').disabled = true;
            $('cancelButton').disabled = true;
        }
    };
    update();
    state.timerHandle = window.setInterval(update, 1000);
}

async function refreshReservation() {
    if (!state.reservation || state.reservation.status !== 'HELD') return;
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}`, {
        headers: { 'X-User-Id': String(state.user.id) }
    });
    renderPayment();
    await loadSeats();
}

async function confirmPayment() {
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/confirm-payment`, {
        method: 'POST',
        headers: { 'X-User-Id': String(state.user.id) }
    });
    renderPayment();
    await showStatistics();
    showMessage('Оплата подтверждена. Хорошего просмотра!');
}

async function cancelReservation() {
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/cancel`, {
        method: 'POST',
        headers: { 'X-User-Id': String(state.user.id) }
    });
    renderPayment();
    await showStatistics();
    showMessage('Бронь отменена, места снова свободны.');
}

const FAILURE_REASON_LABELS = Object.freeze({
    INVALID_REQUEST: 'не заполнены данные бронирования',
    INVALID_SEATS: 'выбраны некорректные места',
    DUPLICATE_SEATS: 'одно место выбрано повторно',
    SEAT_UNAVAILABLE: 'место уже занято',
    NOT_FOUND: 'сеанс или пользователь не найдены',
    RESERVATION_FORBIDDEN: 'бронь принадлежит другому пользователю',
    RESERVATION_EXPIRED: 'время бронирования истекло',
    INVALID_RESERVATION_STATUS: 'бронь уже завершена или изменилась',
    NON_ADJACENT_SEATS: 'места не идут подряд в одном ряду'
});

function translatedReason(reason) {
    return FAILURE_REASON_LABELS[reason] || 'не удалось оформить бронирование';
}

function statRow(label, value) {
    const row = document.createElement('tr');
    row.insertCell().textContent = label;
    row.insertCell().textContent = value;
    return row;
}

async function loadStatistics() {
    const stats = await requestJson('/api/statistics');
    const reasons = Object.entries(stats.failureReasons || {})
        .map(([reason, count]) => `${translatedReason(reason)} (${count})`)
        .join(', ') || 'нет';
    const container = $('statistics');
    container.replaceChildren(
        statRow('Всего попыток', stats.totalAttempts),
        statRow('Успешно', stats.successfulAttempts),
        statRow('Не удалось', stats.failedAttempts),
        statRow('Доля успеха', `${Number(stats.successRate).toFixed(1)}%`),
        statRow('Сейчас забронировано', stats.heldSeats),
        statRow('Продано', stats.soldSeats),
        statRow('Время истекло', stats.expiredReservations),
        statRow('Почему не удалось', reasons)
    );
}

function renderStatsHall() {
    const screening = state.screenings.find(item => item.id === state.selectedScreeningId);
    $('statsHallTitle').textContent = screening ? `${$('orderMovie').textContent}, ${formatScreening(screening)}` : 'Все места';
    renderSeatMap('statsSeatMap', false);
}

async function showStatistics() {
    await loadCatalog();
    await loadStatistics();
    await loadSeats();
    renderStatsHall();
    setPage('stats');
}

function startPolling() {
    state.pollingHandle = window.setInterval(() => safely(async () => {
        if (state.page === 'payment') await refreshReservation();
        else if (state.page === 'seats' || state.page === 'stats') {
            await loadSeats();
            if (state.page === 'stats') await loadStatistics();
        }
    }), 4000);
}

$('changeUser').onclick = () => {
    if (!state.submitting) setPage('user');
};
$('reserveButton').addEventListener('click', () => safely(createReservation));
$('payButton').addEventListener('click', () => safely(confirmPayment));
$('cancelButton').addEventListener('click', () => safely(cancelReservation));
$('statsNav').addEventListener('click', () => safely(showStatistics));
$('ticketsNav').onclick = () => {
    setPage(state.reservation?.status === 'HELD' ? 'payment' : 'seats');
};

safely(async () => {
    await loadUsers();
    await loadCatalog();
    startPolling();
});
