const state = {
    page: 'user',
    users: [],
    movies: [],
    screenings: [],
    seats: [],
    selectedUserId: null,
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

function shortName(username) {
    return String(username || '').replace(/^./, letter => letter.toUpperCase());
}

function formatScreening(screening) {
    if (!screening) return 'Выберите сеанс';
    const date = new Date(screening.startTime);
    return `${date.toLocaleDateString('ru-RU', { day: 'numeric', month: 'long' })}, ${date.toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' })} · Зал ${screening.hallId}`;
}

function setPage(page) {
    state.page = page;
    pages.forEach(name => { $(`${name}Page`).hidden = name !== page; });
    $('ticketsNav').classList.toggle('active', page !== 'stats');
    $('statsNav').classList.toggle('active', page === 'stats');

    const currentIndex = pages.indexOf(page);
    document.querySelectorAll('[data-step-label]').forEach(step => {
        const index = pages.indexOf(step.dataset.stepLabel);
        step.classList.toggle('active', index === currentIndex);
        step.classList.toggle('done', index < currentIndex);
    });
}

function renderUsers() {
    const container = $('userCards');
    container.replaceChildren();
    state.users.forEach(user => {
        const card = document.createElement('button');
        card.type = 'button';
        card.className = `user-card${state.selectedUserId === user.id ? ' selected' : ''}`;
        const avatar = document.createElement('span');
        avatar.className = 'user-avatar';
        avatar.textContent = shortName(user.username).charAt(0);
        const name = document.createElement('span');
        name.className = 'user-name';
        name.textContent = shortName(user.username);
        const caption = document.createElement('span');
        caption.className = 'user-caption';
        caption.textContent = 'Гость кинотеатра';
        card.append(avatar, name, caption);
        card.addEventListener('click', () => {
            state.selectedUserId = user.id;
            $('currentUser').textContent = shortName(user.username);
            $('userContinue').disabled = false;
            renderUsers();
        });
        container.append(card);
    });
}

function renderMovies() {
    const container = $('movieCards');
    container.replaceChildren();
    state.movies.forEach(movie => {
        const card = document.createElement('button');
        card.type = 'button';
        card.className = `movie-card${state.selectedMovieId === movie.id ? ' selected' : ''}`;
        const poster = document.createElement('span');
        poster.className = 'movie-poster';
        poster.textContent = shortName(movie.title).charAt(0);
        const details = document.createElement('span');
        const title = document.createElement('span');
        title.className = 'movie-title';
        title.textContent = movie.title;
        const meta = document.createElement('span');
        meta.className = 'movie-meta';
        meta.textContent = `${movie.duration} минут`;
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
        const room = document.createElement('span');
        room.className = 'screening-room';
        room.textContent = `${date.toLocaleDateString('ru-RU', { day: 'numeric', month: 'short' })} · Зал ${screening.hallId}`;
        card.append(time, room);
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
            rowLabel.textContent = `Ряд ${seat.rowNumber}`;
            map.append(rowLabel);
            lastRow = seat.rowNumber;
        }

        const selected = interactive && state.selectedSeatIds.has(seat.seatId);
        const button = document.createElement('button');
        button.type = 'button';
        button.className = `seat ${seat.status.toLowerCase()}${selected ? ' selected' : ''}`;
        button.textContent = seat.seatNumber;
        button.title = `Ряд ${seat.rowNumber}, место ${seat.seatNumber} · ${money(seat.price)}`;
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
    $('orderScreening').textContent = formatScreening(screening);
    $('selectionInfo').textContent = seatLabels.length ? seatLabels.join(' · ') : '—';
    $('selectionTotal').textContent = money(total);
    $('reserveButton').disabled = selected.length === 0 || !screening || !state.selectedUserId;
}

async function loadUsers() {
    state.users = await requestJson('/api/users');
    renderUsers();
}

async function loadCatalog() {
    if (state.movies.length) {
        renderMovies();
        return;
    }
    state.movies = await requestJson('/api/movies');
    renderMovies();
    if (state.movies.length) await selectMovie(state.selectedMovieId || state.movies[0].id);
}

async function selectMovie(movieId) {
    state.selectedMovieId = Number(movieId);
    state.selectedScreeningId = null;
    state.selectedSeatIds.clear();
    renderMovies();
    state.screenings = await requestJson(`/api/screenings?movieId=${state.selectedMovieId}`);
    renderScreenings();
    if (state.screenings.length) await selectScreening(state.selectedScreeningId || state.screenings[0].id);
}

async function selectScreening(screeningId) {
    state.selectedScreeningId = Number(screeningId);
    state.selectedSeatIds.clear();
    renderScreenings();
    await loadSeats();
}

async function loadSeats() {
    if (!state.selectedScreeningId) return;
    state.seats = await requestJson(`/api/screenings/${state.selectedScreeningId}/seats`);
    const availableIds = new Set(state.seats.filter(seat => seat.status === 'AVAILABLE').map(seat => seat.seatId));
    state.selectedSeatIds = new Set([...state.selectedSeatIds].filter(id => availableIds.has(id)));
    const screening = state.screenings.find(item => item.id === state.selectedScreeningId);
    $('screeningInfo').textContent = screening ? `Зал ${screening.hallId} · ${new Date(screening.startTime).toLocaleDateString('ru-RU')}` : '';
    renderSeatMap('seatMap', true);
    updateOrder();
    if (state.page === 'stats') renderStatsHall();
}

async function createReservation() {
    const reservation = await requestJson('/api/reservations', {
        method: 'POST',
        body: JSON.stringify({
            userId: Number(state.selectedUserId),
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
    $('paymentMovie').textContent = movie ? movie.title : 'Билеты в кино';
    $('paymentDetails').textContent = formatScreening(screening);
    $('paymentSeats').textContent = seatLabels.join(' · ');
    $('paymentTotal').textContent = money(reservation.totalAmount);
    const active = reservation.status === 'HELD';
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
        headers: { 'X-User-Id': String(state.selectedUserId) }
    });
    renderPayment();
    await loadSeats();
}

async function confirmPayment() {
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/confirm-payment`, {
        method: 'POST',
        headers: { 'X-User-Id': String(state.selectedUserId) }
    });
    renderPayment();
    await showStatistics();
    showMessage('Оплата подтверждена. Хорошего просмотра!');
}

async function cancelReservation() {
    state.reservation = await requestJson(`/api/reservations/${state.reservation.reservationId}/cancel`, {
        method: 'POST',
        headers: { 'X-User-Id': String(state.selectedUserId) }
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
    NON_ADJACENT_SEATS: 'выбранные места нельзя было забронировать вместе'
});

function translatedReason(reason) {
    return FAILURE_REASON_LABELS[reason] || 'не удалось оформить бронирование';
}

function statCard(label, value, wide = false) {
    const card = document.createElement('div');
    card.className = `stat${wide ? ' stat-wide' : ''}`;
    card.append(document.createTextNode(label));
    const valueElement = document.createElement('strong');
    valueElement.textContent = value;
    card.append(valueElement);
    return card;
}

async function loadStatistics() {
    const stats = await requestJson('/api/statistics');
    const reasons = Object.entries(stats.failureReasons || {})
        .map(([reason, count]) => `${translatedReason(reason)} — ${count}`)
        .join(', ') || 'нет';
    const container = $('statistics');
    container.replaceChildren(
        statCard('Всего оформлений', stats.totalAttempts),
        statCard('Успешно', stats.successfulAttempts),
        statCard('Не удалось', stats.failedAttempts),
        statCard('Доля успеха', `${Number(stats.successRate).toFixed(1)}%`),
        statCard('Сейчас забронировано', stats.heldSeats),
        statCard('Продано', stats.soldSeats),
        statCard('Время истекло', stats.expiredReservations),
        statCard('Почему не удалось', reasons, true)
    );
}

function renderStatsHall() {
    const screening = state.screenings.find(item => item.id === state.selectedScreeningId);
    $('statsHallTitle').textContent = screening ? `Зал ${screening.hallId} · ${formatScreening(screening)}` : 'Все места';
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

$('userContinue').addEventListener('click', () => safely(async () => {
    setPage('seats');
    await loadCatalog();
}));
$('backToUser').addEventListener('click', () => setPage('user'));
$('reserveButton').addEventListener('click', () => safely(createReservation));
$('payButton').addEventListener('click', () => safely(confirmPayment));
$('cancelButton').addEventListener('click', () => safely(cancelReservation));
$('statsNav').addEventListener('click', () => safely(showStatistics));
$('refreshStats').addEventListener('click', () => safely(showStatistics));
$('ticketsNav').addEventListener('click', () => setPage(state.selectedUserId ? 'seats' : 'user'));
$('brandButton').addEventListener('click', () => setPage('user'));
$('newBookingButton').addEventListener('click', () => setPage(state.selectedUserId ? 'seats' : 'user'));

safely(async () => {
    await loadUsers();
    setPage('user');
    startPolling();
});
