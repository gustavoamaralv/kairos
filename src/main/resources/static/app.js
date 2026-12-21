const find = (id) => document.getElementById(id);

const loginForm = find('login-form');
const taskForm = find('task-form');
const habitForm = find('habit-form');
const historyFilterForm = find('history-filter-form');

const taskList = find('task-list');
const routineList = find('routine-list');
const todayTasksList = find('today-tasks-list');
const habitList = find('habit-list');
const historyList = find('history-list');

const navButtons = [...document.querySelectorAll('[data-view]')];
const taskFilterButtons = [...document.querySelectorAll('[data-filter]')];
const habitFilterButtons = [...document.querySelectorAll('[data-habit-filter]')];
const frequencyRadios = [...document.querySelectorAll('input[name="habit-frequency"]')];
const weekdayBoxes = [...document.querySelectorAll('input[name="habit-weekday"]')];

const WEEKDAY_LABELS = { 1: 'Seg', 2: 'Ter', 3: 'Qua', 4: 'Qui', 5: 'Sex', 6: 'Sáb', 7: 'Dom' };
const STATE_LABELS = { DONE: 'Realizado', PENDING: 'Pendente', MISSED: 'Não realizado' };
const STATE_CLASSES = { DONE: 'badge-done', PENDING: 'badge-pending', MISSED: 'badge-missed' };
const STATUS_LABELS = { ACTIVE: 'Ativo', PAUSED: 'Pausado', ARCHIVED: 'Arquivado' };
const STATUS_CLASSES = { ACTIVE: 'badge-active', PAUSED: 'badge-paused', ARCHIVED: 'badge-archived' };

const fullDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC',
});
const shortDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    weekday: 'short', day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC',
});
const compactDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC',
});

let csrf;
let activeView = 'today';
let tasks = [];
let habits = [];
let routine = null;
let serverToday = '';
let selectedDate = '';
let taskFilter = 'all';
let habitFilter = 'ACTIVE';
let editingTaskId = null;
let editingHabitId = null;
let historyHabitId = null;
let historyEntries = [];
let busy = false;

class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.status = status;
    }
}

async function request(path, { method = 'GET', body } = {}) {
    const headers = { Accept: 'application/json, application/problem+json' };
    if (method !== 'GET') {
        csrf ??= await request('/api/auth/csrf');
        headers[csrf.headerName] = csrf.token;
    }
    if (body && !(body instanceof URLSearchParams)) {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(body);
    }
    const response = await fetch(path, { method, headers, body, cache: 'no-store' });
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        const fields = Object.values(problem.fields ?? {}).join(' ');
        const fallback = {
            401: 'Entre para continuar.',
            403: 'A sessão mudou. Tente novamente.',
            404: 'Registro não encontrado.',
            409: 'A operação não pôde ser concluída no estado atual.',
            429: 'Muitas tentativas de acesso. Aguarde alguns minutos.',
        };
        throw new ApiError(response.status, fields || problem.detail || fallback[response.status] || 'A operação falhou.');
    }
    return response.status === 204 ? null : response.json();
}

function notice(message = '', error = false) {
    const element = find('notice');
    element.textContent = message;
    element.classList.toggle('error', error);
}

function parseIsoDate(iso) {
    const [year, month, day] = iso.split('-').map(Number);
    return new Date(Date.UTC(year, month - 1, day));
}

function formatIsoDate(date) {
    const y = date.getUTCFullYear();
    const m = String(date.getUTCMonth() + 1).padStart(2, '0');
    const d = String(date.getUTCDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

function shiftIsoDate(iso, deltaDays) {
    const date = parseIsoDate(iso);
    date.setUTCDate(date.getUTCDate() + deltaDays);
    return formatIsoDate(date);
}

function formatFullDate(iso) {
    const text = fullDateFormatter.format(parseIsoDate(iso));
    return text.charAt(0).toUpperCase() + text.slice(1);
}

function formatShortDate(iso) {
    const text = shortDateFormatter.format(parseIsoDate(iso));
    return text.charAt(0).toUpperCase() + text.slice(1);
}

function formatCompactDate(iso) {
    return compactDateFormatter.format(parseIsoDate(iso));
}

function plural(count, singular, pluralWord) {
    return `${count} ${count === 1 ? singular : pluralWord}`;
}

function showLogin() {
    csrf = undefined;
    tasks = [];
    habits = [];
    routine = null;
    serverToday = '';
    selectedDate = '';
    historyHabitId = null;
    historyEntries = [];
    resetTaskEditor();
    resetHabitEditor();
    closeHistoryPanel();
    taskList.replaceChildren();
    routineList.replaceChildren();
    todayTasksList.replaceChildren();
    habitList.replaceChildren();
    find('username').textContent = '';
    find('summary').textContent = '';
    find('routine-summary').textContent = '';
    find('habits-summary').textContent = '';
    find('app-nav').hidden = true;
    find('account').hidden = true;
    find('today-view').hidden = true;
    find('tasks-view').hidden = true;
    find('habits-view').hidden = true;
    find('login-view').hidden = false;
}

function setActiveView(view, { focusHeading = false } = {}) {
    activeView = view;
    find('today-view').hidden = view !== 'today';
    find('tasks-view').hidden = view !== 'tasks';
    find('habits-view').hidden = view !== 'habits';
    navButtons.forEach((button) => {
        if (button.dataset.view === view) {
            button.setAttribute('aria-current', 'page');
        } else {
            button.removeAttribute('aria-current');
        }
    });
    if (focusHeading) {
        const headingId = view === 'today' ? 'today-title' : view === 'tasks' ? 'tasks-title' : 'habits-title';
        find(headingId).focus();
    }
}

async function loadRoutine(date = selectedDate) {
    const query = date ? `?date=${encodeURIComponent(date)}` : '';
    routine = await request(`/api/routine${query}`);
    serverToday = routine.today;
    selectedDate = routine.date;
    find('routine-date').value = selectedDate;
    if (!editingHabitId && !find('habit-start').value) {
        find('habit-start').value = serverToday;
    }
    renderRoutine();
}

async function showApp(session) {
    const [loadedTasks, loadedHabits, loadedRoutine] = await Promise.all([
        request('/api/tasks'),
        request('/api/habits'),
        request('/api/routine'),
    ]);
    tasks = loadedTasks;
    habits = loadedHabits;
    routine = loadedRoutine;
    serverToday = routine.today;
    selectedDate = routine.date;

    find('username').textContent = session.username;
    find('login-view').hidden = true;
    find('app-nav').hidden = false;
    find('account').hidden = false;
    find('routine-date').value = selectedDate;
    resetHabitEditor();
    setTaskFilter('all');
    setHabitFilter('ACTIVE');
    renderAll();
    setActiveView('today');
}

function renderAll() {
    renderRoutine();
    renderTasks();
    renderHabits();
    refreshCategorySuggestions();
}

async function run(control, action, { login = false } = {}) {
    if (busy) return;
    busy = true;
    if (control) control.disabled = true;
    notice();
    try {
        await action();
    } catch (error) {
        if (error.status === 401) {
            showLogin();
            notice(login ? 'Usuário ou senha inválidos.' : 'Sua sessão terminou. Entre novamente.', true);
        } else {
            if (error.status === 403) csrf = undefined;
            notice(error instanceof ApiError ? error.message : 'Não foi possível conectar ao KAIROS.', true);
        }
    } finally {
        if (control) control.disabled = false;
        busy = false;
    }
}

/* ---------- Hoje (Rotina diária + tarefas pendentes) ---------- */

function renderRoutine() {
    if (!routine) return;
    const isToday = routine.date === routine.today;
    const isFuture = routine.date > routine.today;
    const suffix = isToday ? ' · Hoje' : isFuture ? ' · Data futura' : ' · Data anterior';
    find('today-date-label').textContent = `${formatFullDate(routine.date)}${suffix}`;
    find('go-today').hidden = isToday;

    const doneCount = routine.items.filter((item) => item.state === 'DONE').length;
    const pendingCount = routine.items.filter((item) => item.state === 'PENDING').length;
    const missedCount = routine.items.filter((item) => item.state === 'MISSED').length;
    const summaryParts = [];
    if (routine.items.length === 0) {
        summaryParts.push('Nenhum hábito programado para esta data');
    } else {
        summaryParts.push(plural(doneCount, 'realizado', 'realizados'));
        if (pendingCount > 0 || !isFuture && isToday) {
            summaryParts.push(plural(pendingCount, 'pendente', 'pendentes'));
        }
        if (missedCount > 0) {
            summaryParts.push(plural(missedCount, 'não realizado', 'não realizados'));
        }
    }
    find('routine-summary').textContent = summaryParts.join(' · ');

    routineList.replaceChildren(...routine.items.map((item) => renderRoutineItem(item, isFuture)));
    const emptyBox = find('routine-empty');
    emptyBox.hidden = routine.items.length > 0;
    find('routine-empty-text').textContent = habits.length
        ? 'Nenhum hábito programado para esta data.'
        : 'Você ainda não cadastrou hábitos recorrentes.';

    renderTodayTasks();
}

function renderRoutineItem(item, isFuture) {
    const row = find('routine-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = item.name;
    const badge = row.querySelector('.state-badge');
    badge.textContent = STATE_LABELS[item.state] ?? item.state;
    badge.classList.add(STATE_CLASSES[item.state] ?? 'badge-pending');

    const meta = [];
    if (item.category) meta.push(item.category);
    if (item.scheduledTime) meta.push(item.scheduledTime.slice(0, 5));
    if (item.durationMinutes) meta.push(`${item.durationMinutes} min`);
    if (!item.scheduled) meta.push('Registro preservado');
    row.querySelector('.task-meta').textContent = meta.join(' · ');

    const notes = row.querySelector('.task-notes');
    notes.textContent = item.description ?? '';
    notes.hidden = !item.description;

    const toggle = row.querySelector('.routine-toggle');
    if (isFuture) {
        toggle.textContent = 'Data futura';
        toggle.disabled = true;
    } else {
        const isDone = item.state === 'DONE';
        toggle.textContent = isDone ? 'Reabrir' : 'Realizar';
        toggle.setAttribute('aria-label', `${toggle.textContent} ${item.name}`);
        toggle.addEventListener('click', () => run(toggle, async () => {
            const updated = await request(`/api/habits/${item.habitId}/occurrences/${routine.date}`, {
                method: 'PATCH', body: { completed: !isDone },
            });
            await loadRoutine(routine.date);
            if (historyHabitId === item.habitId) {
                await loadHistory(item.habitId);
            }
            notice(updated.state === 'DONE' ? 'Hábito marcado como realizado.' : 'Ocorrência reaberta.');
        }));
    }

    const historyBtn = row.querySelector('.routine-history');
    historyBtn.setAttribute('aria-label', `Ver histórico de ${item.name}`);
    historyBtn.addEventListener('click', () => run(historyBtn, async () => {
        setActiveView('habits');
        await openHistory(item.habitId);
    }));

    return row;
}

function renderTodayTasks() {
    const openTasks = tasks.filter((task) => !task.completed);
    find('today-tasks-summary').textContent = `${plural(openTasks.length, 'pendente', 'pendentes')} · ${tasks.length} no total`;
    const visible = openTasks.slice(0, 6);
    todayTasksList.replaceChildren(...visible.map((task) => {
        const row = find('today-task-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.compact-title').textContent = task.title;
        const meta = [];
        if (task.scheduledTime) meta.push(task.scheduledTime.slice(0, 5));
        if (task.durationMinutes) meta.push(`${task.durationMinutes} min`);
        row.querySelector('.compact-meta').textContent = meta.join(' · ');
        const completeBtn = row.querySelector('.compact-complete');
        completeBtn.setAttribute('aria-label', `Concluir ${task.title}`);
        completeBtn.addEventListener('click', () => run(completeBtn, async () => {
            const updated = await request(`/api/tasks/${task.id}/completion`, {
                method: 'PATCH', body: { completed: true },
            });
            replaceTask(updated);
            renderTasks();
            renderTodayTasks();
            notice('Tarefa concluída.');
        }));
        return row;
    }));
    find('today-tasks-empty').hidden = visible.length > 0;
}

/* ---------- Tarefas (KR-009 preservada) ---------- */

function setTaskFilter(value) {
    taskFilter = value;
    taskFilterButtons.forEach((button) => button.setAttribute('aria-pressed', String(button.dataset.filter === taskFilter)));
}

function resetTaskEditor() {
    editingTaskId = null;
    taskForm.reset();
    find('form-title').textContent = 'Nova tarefa';
    find('save-task').textContent = 'Adicionar tarefa';
    find('cancel-edit').hidden = true;
}

function editTask(task) {
    editingTaskId = task.id;
    find('task-title').value = task.title;
    find('task-notes').value = task.notes ?? '';
    find('task-time').value = task.scheduledTime?.slice(0, 5) ?? '';
    find('task-duration').value = task.durationMinutes ?? '';
    find('form-title').textContent = 'Editar tarefa';
    find('save-task').textContent = 'Salvar alterações';
    find('cancel-edit').hidden = false;
    find('task-title').focus();
}

function replaceTask(updated) {
    tasks = tasks.map((task) => task.id === updated.id ? updated : task);
}

function renderTask(task) {
    const row = find('task-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = task.title;
    const details = [task.completed ? 'Concluída' : 'Pendente'];
    if (task.scheduledTime) details.push(task.scheduledTime.slice(0, 5));
    if (task.durationMinutes) details.push(`${task.durationMinutes} min`);
    row.querySelector('.task-meta').textContent = details.join(' · ');
    const notes = row.querySelector('.task-notes');
    notes.textContent = task.notes ?? '';
    notes.hidden = !task.notes;
    const toggle = row.querySelector('.toggle');
    toggle.textContent = task.completed ? 'Reabrir' : 'Concluir';
    toggle.setAttribute('aria-label', `${toggle.textContent} ${task.title}`);
    toggle.addEventListener('click', () => run(toggle, async () => {
        const updated = await request(`/api/tasks/${task.id}/completion`, {
            method: 'PATCH', body: { completed: !task.completed },
        });
        replaceTask(updated);
        renderTasks();
        renderTodayTasks();
        find('tasks-title').focus();
        notice(updated.completed ? 'Tarefa concluída.' : 'Tarefa reaberta.');
    }));
    const edit = row.querySelector('.edit');
    edit.setAttribute('aria-label', `Editar ${task.title}`);
    edit.addEventListener('click', () => { if (!busy) editTask(task); });
    const remove = row.querySelector('.delete');
    remove.setAttribute('aria-label', `Excluir ${task.title}`);
    remove.addEventListener('click', () => {
        if (busy || !window.confirm(`Excluir “${task.title}”?`)) return;
        run(remove, async () => {
            await request(`/api/tasks/${task.id}`, { method: 'DELETE' });
            tasks = tasks.filter((item) => item.id !== task.id);
            if (editingTaskId === task.id) resetTaskEditor();
            renderTasks();
            renderTodayTasks();
            find('tasks-title').focus();
            notice('Tarefa excluída.');
        });
    });
    return row;
}

function renderTasks() {
    const pending = tasks.filter((task) => !task.completed).length;
    find('summary').textContent = `${plural(pending, 'pendente', 'pendentes')} · ${tasks.length} no total`;
    const visible = tasks.filter((task) => taskFilter === 'all' || task.completed === (taskFilter === 'done'));
    taskList.replaceChildren(...visible.map(renderTask));
    const empty = find('empty');
    empty.hidden = visible.length > 0;
    empty.textContent = tasks.length ? 'Nenhuma tarefa neste filtro.' : 'Adicione sua primeira tarefa.';
}

/* ---------- Hábitos e Histórico ---------- */

function setHabitFilter(value) {
    habitFilter = value;
    habitFilterButtons.forEach((button) =>
        button.setAttribute('aria-pressed', String(button.dataset.habitFilter === habitFilter)));
}

function selectedFrequency() {
    return frequencyRadios.find((radio) => radio.checked)?.value ?? 'DAILY';
}

function syncFrequencyFields() {
    find('habit-weekdays-group').hidden = selectedFrequency() !== 'WEEKLY';
}

function resetHabitEditor() {
    editingHabitId = null;
    habitForm.reset();
    find('habit-start').value = serverToday || '';
    frequencyRadios.forEach((radio) => { radio.checked = radio.value === 'DAILY'; });
    weekdayBoxes.forEach((box) => { box.checked = false; });
    syncFrequencyFields();
    find('habit-form-title').textContent = 'Novo hábito';
    find('save-habit').textContent = 'Adicionar hábito';
    find('cancel-habit-edit').hidden = true;
}

function editHabit(habit) {
    editingHabitId = habit.id;
    find('habit-name').value = habit.name;
    find('habit-category').value = habit.category ?? '';
    find('habit-description').value = habit.description ?? '';
    find('habit-time').value = habit.scheduledTime?.slice(0, 5) ?? '';
    find('habit-duration').value = habit.durationMinutes ?? '';
    find('habit-start').value = habit.startDate;
    frequencyRadios.forEach((radio) => { radio.checked = radio.value === habit.frequency; });
    const days = new Set(habit.weekdays ?? []);
    weekdayBoxes.forEach((box) => { box.checked = days.has(Number(box.value)); });
    syncFrequencyFields();
    find('habit-form-title').textContent = 'Editar hábito';
    find('save-habit').textContent = 'Salvar alterações';
    find('cancel-habit-edit').hidden = false;
    find('habit-name').focus();
}

function replaceHabit(updated) {
    habits = habits.map((habit) => habit.id === updated.id ? updated : habit);
}

function formatFrequency(habit) {
    if (habit.frequency === 'DAILY') return 'Diário';
    return (habit.weekdays ?? []).map((day) => WEEKDAY_LABELS[day] ?? String(day)).join(', ');
}

function refreshCategorySuggestions() {
    const defaults = ['Saúde', 'Estudos', 'Foco', 'Exercício', 'Casa'];
    const unique = new Set(defaults);
    habits.forEach((habit) => { if (habit.category) unique.add(habit.category); });
    const list = find('habit-categories');
    list.replaceChildren(...[...unique].map((category) => {
        const option = document.createElement('option');
        option.value = category;
        return option;
    }));
}

function renderHabit(habit) {
    const row = find('habit-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = habit.name;
    const badge = row.querySelector('.status-badge');
    badge.textContent = STATUS_LABELS[habit.status] ?? habit.status;
    badge.classList.add(STATUS_CLASSES[habit.status] ?? 'badge-active');

    const meta = [formatFrequency(habit)];
    if (habit.category) meta.push(habit.category);
    if (habit.scheduledTime) meta.push(habit.scheduledTime.slice(0, 5));
    if (habit.durationMinutes) meta.push(`${habit.durationMinutes} min`);
    meta.push(`Início: ${formatCompactDate(habit.startDate)}`);
    row.querySelector('.task-meta').textContent = meta.join(' · ');

    const notes = row.querySelector('.task-notes');
    notes.textContent = habit.description ?? '';
    notes.hidden = !habit.description;

    const editBtn = row.querySelector('.habit-edit');
    const pauseBtn = row.querySelector('.habit-pause');
    const resumeBtn = row.querySelector('.habit-resume');
    const archiveBtn = row.querySelector('.habit-archive');
    const historyBtn = row.querySelector('.habit-history');

    editBtn.hidden = habit.status === 'ARCHIVED';
    pauseBtn.hidden = habit.status !== 'ACTIVE';
    resumeBtn.hidden = habit.status !== 'PAUSED';
    archiveBtn.hidden = habit.status === 'ARCHIVED';

    editBtn.setAttribute('aria-label', `Editar ${habit.name}`);
    editBtn.addEventListener('click', () => { if (!busy) editHabit(habit); });

    pauseBtn.setAttribute('aria-label', `Pausar ${habit.name}`);
    pauseBtn.addEventListener('click', () => run(pauseBtn, async () => {
        const updated = await request(`/api/habits/${habit.id}/pause`, { method: 'POST' });
        replaceHabit(updated);
        renderHabits();
        await loadRoutine(selectedDate);
        if (historyHabitId === habit.id) await loadHistory(habit.id);
        notice('Hábito pausado.');
    }));

    resumeBtn.setAttribute('aria-label', `Retomar ${habit.name}`);
    resumeBtn.addEventListener('click', () => run(resumeBtn, async () => {
        const updated = await request(`/api/habits/${habit.id}/resume`, { method: 'POST' });
        replaceHabit(updated);
        renderHabits();
        await loadRoutine(selectedDate);
        if (historyHabitId === habit.id) await loadHistory(habit.id);
        notice('Hábito retomado.');
    }));

    archiveBtn.setAttribute('aria-label', `Arquivar ${habit.name}`);
    archiveBtn.addEventListener('click', () => {
        if (busy || !window.confirm(`Arquivar “${habit.name}”? O histórico existente será preservado.`)) return;
        run(archiveBtn, async () => {
            const updated = await request(`/api/habits/${habit.id}/archive`, { method: 'POST' });
            replaceHabit(updated);
            if (editingHabitId === habit.id) resetHabitEditor();
            renderHabits();
            await loadRoutine(selectedDate);
            if (historyHabitId === habit.id) await loadHistory(habit.id);
            notice('Hábito arquivado. O histórico permanece disponível para consulta.');
        });
    });

    historyBtn.setAttribute('aria-label', `Histórico de ${habit.name}`);
    historyBtn.addEventListener('click', () => run(historyBtn, () => openHistory(habit.id)));

    return row;
}

function renderHabits() {
    const active = habits.filter((h) => h.status === 'ACTIVE').length;
    const paused = habits.filter((h) => h.status === 'PAUSED').length;
    const archived = habits.filter((h) => h.status === 'ARCHIVED').length;
    find('habits-summary').textContent =
        `${plural(active, 'ativo', 'ativos')} · ${plural(paused, 'pausado', 'pausados')} · ${plural(archived, 'arquivado', 'arquivados')}`;
    const visible = habits.filter((habit) => habitFilter === 'ALL' || habit.status === habitFilter);
    habitList.replaceChildren(...visible.map(renderHabit));
    const empty = find('habits-empty');
    empty.hidden = visible.length > 0;
    empty.textContent = habits.length ? 'Nenhum hábito neste filtro.' : 'Cadastre seu primeiro hábito recorrente.';
}

function closeHistoryPanel() {
    historyHabitId = null;
    historyEntries = [];
    find('history-panel').hidden = true;
    historyList.replaceChildren();
}

async function openHistory(habitId) {
    historyHabitId = habitId;
    const defaultTo = serverToday;
    const defaultFrom = shiftIsoDate(defaultTo, -29);
    find('history-from').value = defaultFrom;
    find('history-to').value = defaultTo;
    find('history-to').max = defaultTo;
    find('history-from').max = defaultTo;
    await loadHistory(habitId, defaultFrom, defaultTo);
    find('history-panel').hidden = false;
    find('history-title').focus();
}

async function loadHistory(habitId, from = find('history-from').value, to = find('history-to').value) {
    const params = new URLSearchParams();
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    const query = params.toString() ? `?${params.toString()}` : '';
    historyEntries = await request(`/api/habits/${habitId}/history${query}`);
    renderHistory();
}

function renderHistory() {
    const habit = habits.find((h) => h.id === historyHabitId);
    if (!habit) {
        closeHistoryPanel();
        return;
    }
    find('history-title').textContent = `Histórico · ${habit.name} (${STATUS_LABELS[habit.status] ?? habit.status})`;
    const done = historyEntries.filter((e) => e.state === 'DONE').length;
    const missed = historyEntries.filter((e) => e.state === 'MISSED').length;
    const pending = historyEntries.filter((e) => e.state === 'PENDING').length;
    find('history-summary').textContent =
        `${plural(done, 'realizado', 'realizados')} · ${plural(missed, 'não realizado', 'não realizados')} · ${plural(pending, 'pendente', 'pendentes')}`;

    historyList.replaceChildren(...historyEntries.map((entry) => {
        const row = find('history-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.history-date').textContent = formatShortDate(entry.date);
        const badge = row.querySelector('.history-state');
        badge.textContent = STATE_LABELS[entry.state] ?? entry.state;
        badge.classList.add(STATE_CLASSES[entry.state] ?? 'badge-pending');

        const toggle = row.querySelector('.history-toggle');
        const isDone = entry.state === 'DONE';
        toggle.textContent = isDone ? 'Reabrir' : 'Marcar realizado';
        toggle.setAttribute('aria-label', `${toggle.textContent} em ${formatCompactDate(entry.date)}`);
        toggle.addEventListener('click', () => run(toggle, async () => {
            await request(`/api/habits/${habit.id}/occurrences/${entry.date}`, {
                method: 'PATCH', body: { completed: !isDone },
            });
            await loadHistory(habit.id);
            if (selectedDate === entry.date) {
                await loadRoutine(selectedDate);
            }
            notice(isDone ? 'Ocorrência reaberta.' : 'Ocorrência marcada como realizada.');
        }));
        return row;
    }));
    find('history-empty').hidden = historyEntries.length > 0;
}

/* ---------- Eventos ---------- */

loginForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        await request('/api/auth/login', {
            method: 'POST', body: new URLSearchParams(new FormData(loginForm)),
        });
        csrf = undefined;
        await showApp(await request('/api/auth/session'));
        find('today-title').focus();
    }, { login: true }).finally(() => { find('login-password').value = ''; });
});

const logout = find('logout');
logout.addEventListener('click', () => run(logout, async () => {
    await request('/api/auth/logout', { method: 'POST' });
    loginForm.reset();
    showLogin();
    find('login-username').focus();
    notice('Sessão encerrada.');
}));

navButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    const view = button.dataset.view;
    setActiveView(view, { focusHeading: true });
}));

find('prev-day').addEventListener('click', () => run(find('prev-day'), () => loadRoutine(shiftIsoDate(selectedDate, -1))));
find('next-day').addEventListener('click', () => run(find('next-day'), () => loadRoutine(shiftIsoDate(selectedDate, 1))));
find('go-today').addEventListener('click', () => run(find('go-today'), () => loadRoutine(serverToday)));
find('routine-date').addEventListener('change', (event) => {
    const value = event.target.value;
    if (value) run(event.target, () => loadRoutine(value));
});
find('go-create-habit').addEventListener('click', () => {
    if (busy) return;
    setActiveView('habits', { focusHeading: true });
});
find('open-tasks').addEventListener('click', () => {
    if (busy) return;
    setActiveView('tasks', { focusHeading: true });
});

taskForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const duration = find('task-duration');
        const body = {
            title: find('task-title').value.trim(),
            notes: find('task-notes').value,
            scheduledTime: find('task-time').value || null,
            durationMinutes: duration.value ? duration.valueAsNumber : null,
        };
        const isNew = editingTaskId === null;
        const task = await request(isNew ? '/api/tasks' : `/api/tasks/${editingTaskId}`, {
            method: isNew ? 'POST' : 'PUT', body,
        });
        if (isNew) {
            tasks.unshift(task);
            setTaskFilter('all');
        } else {
            replaceTask(task);
        }
        resetTaskEditor();
        renderTasks();
        renderTodayTasks();
        find('task-title').focus();
        notice(isNew ? 'Tarefa adicionada.' : 'Tarefa atualizada.');
    });
});

find('cancel-edit').addEventListener('click', () => {
    if (busy) return;
    resetTaskEditor();
    find('task-title').focus();
});

taskFilterButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    setTaskFilter(button.dataset.filter);
    renderTasks();
}));

frequencyRadios.forEach((radio) => radio.addEventListener('change', syncFrequencyFields));

habitForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const frequency = selectedFrequency();
        const weekdays = frequency === 'WEEKLY'
            ? weekdayBoxes.filter((box) => box.checked).map((box) => Number(box.value))
            : [];
        if (frequency === 'WEEKLY' && weekdays.length === 0) {
            notice('Escolha ao menos um dia da semana para a frequência semanal.', true);
            return;
        }
        const duration = find('habit-duration');
        const body = {
            name: find('habit-name').value.trim(),
            description: find('habit-description').value,
            category: find('habit-category').value.trim() || null,
            scheduledTime: find('habit-time').value || null,
            durationMinutes: duration.value ? duration.valueAsNumber : null,
            startDate: find('habit-start').value,
            frequency,
            weekdays,
        };
        const isNew = editingHabitId === null;
        const saved = await request(isNew ? '/api/habits' : `/api/habits/${editingHabitId}`, {
            method: isNew ? 'POST' : 'PUT', body,
        });
        if (isNew) {
            habits.push(saved);
            setHabitFilter('ACTIVE');
        } else {
            replaceHabit(saved);
        }
        resetHabitEditor();
        renderHabits();
        refreshCategorySuggestions();
        await loadRoutine(selectedDate);
        if (historyHabitId === saved.id) await loadHistory(saved.id);
        find('habit-name').focus();
        notice(isNew ? 'Hábito cadastrado.' : 'Hábito atualizado.');
    });
});

find('cancel-habit-edit').addEventListener('click', () => {
    if (busy) return;
    resetHabitEditor();
    find('habit-name').focus();
});

habitFilterButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    setHabitFilter(button.dataset.habitFilter);
    renderHabits();
}));

find('close-history').addEventListener('click', () => {
    if (busy) return;
    closeHistoryPanel();
});

historyFilterForm.addEventListener('submit', (event) => {
    event.preventDefault();
    if (!historyHabitId) return;
    run(find('history-submit'), () => loadHistory(historyHabitId));
});

try {
    await showApp(await request('/api/auth/session'));
    notice();
} catch (error) {
    showLogin();
    if (error.status === 401) notice();
    else notice('Não foi possível carregar a sessão.', true);
}
