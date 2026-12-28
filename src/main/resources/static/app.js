const find = (id) => document.getElementById(id);

const loginForm = find('login-form');
const registerForm = find('register-form');
const verifyForm = find('verify-form');
const forgotForm = find('forgot-form');
const authModeButtons = [...document.querySelectorAll('[data-auth-mode]')];
const taskForm = find('task-form');
const habitForm = find('habit-form');
const historyFilterForm = find('history-filter-form');
const goalForm = find('goal-form');
const goalEntryForm = find('goal-entry-form');
const hydrationGoalForm = find('hydration-goal-form');
const hydrationEntryForm = find('hydration-entry-form');
const hydrationHistoryForm = find('hydration-history-form');
const exerciseForm = find('exercise-form');
const exerciseFilterForm = find('exercise-filter-form');

const taskList = find('task-list');
const routineList = find('routine-list');
const todayTasksList = find('today-tasks-list');
const todayGoalsList = find('today-goals-list');
const todayExercisesList = find('today-exercises-list');
const habitList = find('habit-list');
const historyList = find('history-list');
const goalList = find('goal-list');
const goalPeriodsList = find('goal-periods-list');
const goalEntriesList = find('goal-entries-list');
const hydrationEntriesList = find('hydration-entries-list');
const hydrationHistoryList = find('hydration-history-list');
const exerciseList = find('exercise-list');

const navButtons = [...document.querySelectorAll('[data-view]')];
const insightsFilters = [...document.querySelectorAll('[data-insights-days]')];
const taskFilterButtons = [...document.querySelectorAll('[data-filter]')];
const habitFilterButtons = [...document.querySelectorAll('[data-habit-filter]')];
const goalFilterButtons = [...document.querySelectorAll('[data-goal-filter]')];
const frequencyRadios = [...document.querySelectorAll('input[name="habit-frequency"]')];
const weekdayBoxes = [...document.querySelectorAll('input[name="habit-weekday"]')];
const todayWaterButtons = [...document.querySelectorAll('[data-today-water]')];
const hydrationWaterButtons = [...document.querySelectorAll('[data-water-ml]')];

const WEEKDAY_LABELS = { 1: 'Seg', 2: 'Ter', 3: 'Qua', 4: 'Qui', 5: 'Sex', 6: 'Sáb', 7: 'Dom' };
const STATE_LABELS = { DONE: 'Realizado', PENDING: 'Pendente', MISSED: 'Não realizado', CANCELLED: 'Cancelado', LATE: 'Atrasado' };
const TASK_PUNCTUALITY_LABELS = { EARLY: 'Antecipada', ON_TIME: 'No prazo', LATE: 'Atrasada' };
const STATE_CLASSES = { DONE: 'badge-done', PENDING: 'badge-pending', MISSED: 'badge-missed', CANCELLED: 'badge-cancelled', LATE: 'badge-missed' };
const MISSED_REASONS = {
    SEM_TEMPO: 'Falta de tempo', CANSACO: 'Cansaço ou indisposição', ESQUECIMENTO: 'Esquecimento',
    IMPREVISTO: 'Imprevisto', MUDANCA_PRIORIDADE: 'Mudança de prioridade', PROCRASTINACAO: 'Procrastinação',
    SEM_MOTIVACAO: 'Falta de motivação', OUTRO: 'Outro',
};
const STATUS_LABELS = { ACTIVE: 'Ativo', PAUSED: 'Pausado', ARCHIVED: 'Arquivado' };
const STATUS_CLASSES = { ACTIVE: 'badge-active', PAUSED: 'badge-paused', ARCHIVED: 'badge-archived' };
const GOAL_STATUS_LABELS = { ACTIVE: 'Ativa', ARCHIVED: 'Arquivada' };
const GOAL_STATUS_CLASSES = { ACTIVE: 'badge-active', ARCHIVED: 'badge-archived' };
const GOAL_FREQ_LABELS = { DAILY: 'Diária', WEEKLY: 'Semanal', MONTHLY: 'Mensal' };
const ENTRY_SOURCE_LABELS = { MANUAL: 'Manual', EXERCISE: 'Exercício' };

const fullDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC',
});
const shortDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    weekday: 'short', day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC',
});
const compactDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC',
});
const timeFormatter = new Intl.DateTimeFormat('pt-BR', {
    hour: '2-digit', minute: '2-digit', timeZone: 'America/Sao_Paulo',
});
const decimalFormatter = new Intl.NumberFormat('pt-BR', {
    minimumFractionDigits: 0, maximumFractionDigits: 2,
});
const percentFormatter = new Intl.NumberFormat('pt-BR', {
    minimumFractionDigits: 0, maximumFractionDigits: 1,
});
const integerFormatter = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 0 });

let csrf;
let insightsRequest = 0;
const header = document.querySelector('.topbar');
const compact = matchMedia('(max-width: 960px)');
const menu = find('menu');

function expandMenu(expanded) {
    menu.setAttribute('aria-expanded', String(expanded));
    find('app-nav').hidden = compact.matches && !expanded;
}

menu.addEventListener('click', () => expandMenu(menu.getAttribute('aria-expanded') !== 'true'));
compact.addEventListener('change', () => expandMenu(!compact.matches));
header.addEventListener('keydown', event => {
    if (event.key === 'Escape' && compact.matches) {
        expandMenu(false);
        menu.focus();
    }
});
let tasks = [];
let habits = [];
let routine = null;
let goals = [];
let todayGoals = [];
let todayHydration = null;
let hydrationDay = null;
let hydrationHistory = [];
let exercises = [];
let todayExercises = [];
let weeklyExercises = [];
let todayRoutine = [];
let serverToday = '';
let selectedDate = '';
let calendarMode = 'day';
let calendarDate = '';
let calendarDays = [];
let hydrationDate = '';
let taskFilter = 'all';
let habitFilter = 'ACTIVE';
let goalFilter = 'ACTIVE';
let editingTaskId = null;
let editingHabitId = null;
let editingGoalId = null;
let editingGoalEntryId = null;
let editingHydrationEntryId = null;
let editingExerciseId = null;
let editingExerciseLinkedIds = [];
let historyHabitId = null;
let historyEntries = [];
let detailGoalId = null;
let goalHistory = null;
let habitInsights = null;
let goalInsights = null;
let hydrationInsights = null;
let reflectionContext = null;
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
    const targetId = typeof unifiedDialog !== 'undefined' && unifiedDialog?.open ? 'unified-error'
        : typeof routineActionModal !== 'undefined' && routineActionModal?.open ? 'routine-action-error'
            : activityDialog.open ? 'activity-notice' : taskDialog.open ? 'dialog-error' : 'notice';
    const element = find(targetId);
    element.textContent = message;
    element.classList.toggle('error', error);
    if (['activity-notice', 'unified-error', 'routine-action-error'].includes(targetId)) {
        element.hidden = !message;
    }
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

function formatTime(isoInstant) {
    try {
        return timeFormatter.format(new Date(isoInstant));
    } catch {
        return '';
    }
}

function formatDecimal(value) {
    return decimalFormatter.format(Number(value ?? 0));
}

function formatPercent(value) {
    return `${percentFormatter.format(Number(value ?? 0))}%`;
}

function formatMl(value) {
    return `${integerFormatter.format(Number(value ?? 0))} ml`;
}

function formatPeriodRange(start, end) {
    return start === end ? formatCompactDate(start) : `${formatCompactDate(start)} a ${formatCompactDate(end)}`;
}

function plural(count, singular, pluralWord) {
    return `${count} ${count === 1 ? singular : pluralWord}`;
}

function applyProgress(track, fill, percentage) {
    const numeric = Number(percentage ?? 0);
    const clamped = Math.max(0, Math.min(100, numeric));
    fill.style.width = `${clamped}%`;
    fill.classList.toggle('is-complete', numeric >= 100 && numeric <= 100);
    fill.classList.toggle('is-exceeded', numeric > 100);
    if (track) {
        track.setAttribute('aria-valuenow', String(Math.round(numeric)));
        track.setAttribute('aria-valuetext', formatPercent(numeric));
    }
}

function showLogin() {
    closeActivity();
    closeQuickTask();
    if (typeof closeUnifiedDialog === 'function') closeUnifiedDialog();
    if (typeof closeRoutineActionModal === 'function') closeRoutineActionModal();
    for (const id of ['hours', 'planner-details-list', 'planner-details-title',
        'planner-details-kind', 'activity-notice']) find(id).replaceChildren();
    find('my-routine-list')?.replaceChildren();
    delete find('hours').dataset.date;
    csrf = undefined;
    closeReflection();
    hydrationInsights = null;
    find('hydration-insights').replaceChildren();
    tasks = [];
    habits = [];
    routine = null;
    goals = [];
    todayGoals = [];
    todayHydration = null;
    hydrationDay = null;
    hydrationHistory = [];
    exercises = [];
    todayExercises = [];
    weeklyExercises = [];
    todayRoutine = [];
    find('progress-results').replaceChildren();
    insightsRequest++;
    find('insights-results').replaceChildren();
    find('insights-period').textContent = '';
    setInsightsFilter('7');
    serverToday = '';
    selectedDate = '';
    calendarMode = 'day';
    calendarDate = '';
    calendarDays = [];
    find('calendar-period').replaceChildren();
    delete find('calendar-period').dataset.start;
    find('calendar-summary').textContent = '';
    find('planner-short').open = false;
    find('planner-short-list').replaceChildren();
    find('calendar-tasks').checked = true;
    find('calendar-habits').checked = true;
    hydrationDate = '';
    historyHabitId = null;
    historyEntries = [];
    detailGoalId = null;
    goalHistory = null;
    resetTaskEditor();
    resetHabitEditor();
    resetGoalEditor();
    resetGoalEntryEditor();
    resetHydrationEntryEditor();
    resetExerciseEditor();
    closeHistoryPanel();
    closeGoalDetailPanel();
    taskList.replaceChildren();
    routineList.replaceChildren();
    todayTasksList.replaceChildren();
    todayGoalsList.replaceChildren();
    todayExercisesList.replaceChildren();
    habitList.replaceChildren();
    goalList.replaceChildren();
    hydrationEntriesList.replaceChildren();
    hydrationHistoryList.replaceChildren();
    exerciseList.replaceChildren();
    find('username').textContent = '';
    find('summary').textContent = '';
    find('routine-summary').textContent = '';
    find('habits-summary').textContent = '';
    find('goals-summary').textContent = '';
    find('hydration-summary').textContent = '';
    find('exercises-summary').textContent = '';
    header.hidden = true;
    find('account').hidden = true;
    ['routine-view', 'today-view', 'progress-view', 'insights-view', 'reminders-view', 'journal-view', 'tasks-view', 'habits-view', 'goals-view', 'hydration-view', 'exercises-view']
        .forEach((id) => { if (find(id)) find(id).hidden = true; });
    if (typeof stopReminderMonitor === 'function') stopReminderMonitor();
    registerForm?.reset();
    verifyForm?.reset();
    forgotForm?.reset();
    setAuthMode('login', { focus: false });
    find('login-view').hidden = false;
}

function setAuthMode(mode, { email = '', focus = true } = {}) {
    authModeButtons.forEach((button) => {
        button.setAttribute('aria-pressed', String(button.dataset.authMode === mode));
    });
    loginForm.hidden = mode !== 'login';
    if (registerForm) registerForm.hidden = mode !== 'register';
    if (verifyForm) verifyForm.hidden = mode !== 'verify';
    if (forgotForm) forgotForm.hidden = mode !== 'forgot';
    if (email) {
        if (mode === 'login') find('login-username').value = email;
        else if (mode === 'register') find('register-email').value = email;
        else if (mode === 'verify') find('verify-email').value = email;
        else if (mode === 'forgot') find('forgot-email').value = email;
    }
    if (focus && !find('login-view').hidden) {
        const target = mode === 'register'
            ? (email ? 'register-password' : 'register-email')
            : mode === 'verify'
                ? (email ? 'verify-code' : 'verify-email')
                : mode === 'forgot'
                    ? (email ? 'forgot-code' : 'forgot-email')
                    : (email ? 'login-password' : 'login-username');
        find(target)?.focus();
    }
}

function setActiveView(view, { focusHeading = false } = {}) {
    if (compact.matches) expandMenu(false);
    document.querySelector('.routine-section').hidden = true;
    find('agenda').hidden = false;
    find('routine-summary').hidden = true;
    syncCalendarControls();
    const views = {
        routine: ['routine-view', 'my-routine-title'],
        today: ['today-view', 'today-title'],
        progress: ['progress-view', 'progress-title'],
        insights: ['insights-view', 'insights-title'],
        reminders: ['reminders-view', 'reminders-title'],
        journal: ['journal-view', 'journal-title'],
        tasks: ['tasks-view', 'tasks-title'],
        habits: ['habits-view', 'habits-title'],
        goals: ['goals-view', 'goals-title'],
        hydration: ['hydration-view', 'hydration-title'],
        exercises: ['exercises-view', 'exercises-title'],
    };
    Object.entries(views).forEach(([key, [sectionId]]) => {
        if (find(sectionId)) find(sectionId).hidden = key !== view;
    });
    navButtons.forEach((button) => {
        if (button.dataset.view === view) {
            button.setAttribute('aria-current', 'page');
        } else {
            button.removeAttribute('aria-current');
        }
    });
    if (view === 'routine' && routine && typeof renderMyRoutine === 'function') renderMyRoutine();
    if (view === 'today' && focusHeading && routine) renderTodayTasks();
    if (focusHeading && views[view]) {
        find(views[view][1])?.focus();
    }
}

function weekStart(date) {
    return shiftIsoDate(date, -((parseIsoDate(date).getUTCDay() + 6) % 7));
}

function exerciseWeek(date) {
    const start = weekStart(date);
    const end = shiftIsoDate(start, 6);
    return [start, end < serverToday ? end : serverToday];
}

async function loadExerciseWeek(date) {
    const [from, to] = exerciseWeek(date);
    return from > to ? [] : request(`/api/exercises?from=${from}&to=${to}`);
}

async function loadTodayContext(date = selectedDate, { showDay = false } = {}) {
    const query = date ? `?date=${encodeURIComponent(date)}` : '';
    routine = await request(`/api/routine${query}`);
    if (routine.today !== serverToday) todayRoutine = [];
    serverToday = routine.today;
    selectedDate = routine.date;
    if (showDay) calendarMode = 'day';
    if (selectedDate === serverToday) todayRoutine = routine.items;
    find('routine-date').value = selectedDate;
    renderRoutine();
    if (!find('routine-view')?.hidden || !find('planner-summary').hidden) {
        await loadPlannerHydration();
        if (!find('today-view').hidden && find('day-extras').open) await loadDayExtras();
    }
}

async function loadPlannerHydration() {
    const summary = find('today-hydration-summary');
    todayHydration = null;
    summary.textContent = 'Carregando…';
    find('today-hydration-quick').hidden = true;
    find('today-hydration-bar').hidden = true;
    const inRoutine = find('routine-view') && !find('routine-view').hidden;
    const date = inRoutine ? selectedDate : selectedCalendarDate();
    find('planner-hydration-date').textContent = date === serverToday ? '' : formatCompactDate(date);
    try {
        todayHydration = await request(`/api/hydration?date=${encodeURIComponent(date)}`);
        renderTodayHydration();
    } catch (error) {
        if (error.status === 401) throw error;
        summary.textContent = 'Hidratação indisponível.';
    }
}

async function loadDayExtras() {
    const query = `?date=${encodeURIComponent(selectedDate)}`;
    [todayGoals, weeklyExercises] = await Promise.all([
        request(`/api/goals${query}`),
        loadExerciseWeek(selectedDate),
    ]);
    todayExercises = weeklyExercises.filter((item) => item.exerciseDate === selectedDate);
    renderDayExtras();
}

function renderDayExtras() {
    renderTodayGoals();
    renderTodayExercises();
    renderTodayTasks({ agenda: false });
}

async function openView(view) {
    setActiveView(view, { focusHeading: true });
    if (view === 'habits') {
        habits = await request('/api/habits');
        renderHabits();
        refreshSuggestionLists();
    } else if (view === 'goals') {
        await loadGoalsData();
    } else if (view === 'hydration') {
        await loadHydrationData(hydrationDate, { reloadHistory: true });
    } else if (view === 'exercises') {
        await Promise.all([loadExercisesData(), loadGoalsData()]);
    } else if (view === 'progress') {
        await loadProgress();
    } else if (view === 'insights') {
        await Promise.all([loadInsights(), loadHeatmap()]);
    } else if (view === 'reminders') {
        await loadRemindersView();
    } else if (view === 'journal') {
        await loadJournalView();
    } else if (view === 'routine') {
        const targetDate = calendarMode !== 'day' && calendarDate ? calendarDate : selectedDate;
        if (!routine || routine.date !== targetDate) {
            await loadTodayContext(targetDate);
        } else {
            renderMyRoutine();
            if (!todayHydration || todayHydration.date !== selectedDate) await loadPlannerHydration();
        }
    } else if (view === 'today') {
        if (selectedCalendarDate() !== serverToday) {
            const current = await request('/api/routine');
            serverToday = current.today;
            todayRoutine = current.items;
            renderPlannerProgress();
        }
        if (calendarMode !== 'day') await loadCalendarPeriod(calendarMode, calendarDate);
        else await loadTodayContext();
    }
}
async function loadGoalsData() {
    goals = await request('/api/goals');
    renderGoals();
    renderExerciseGoalOptions();
    refreshSuggestionLists();
    if (detailGoalId !== null) {
        await loadGoalHistory(detailGoalId);
    }
}

async function loadHydrationData(date = hydrationDate || serverToday, { reloadHistory = false } = {}) {
    const query = date ? `?date=${encodeURIComponent(date)}` : '';
    hydrationDay = await request(`/api/hydration${query}`);
    hydrationDate = hydrationDay.date;
    find('hydration-date').value = hydrationDate;
    if (!editingHydrationEntryId) {
        find('hydration-entry-date').value = hydrationDate <= serverToday ? hydrationDate : serverToday;
    }
    if (selectedDate === hydrationDate) {
        todayHydration = hydrationDay;
        renderTodayHydration();
    }
    if (reloadHistory) {
        await loadHydrationHistory();
    }
    renderHydration();
}

async function loadHydrationHistory(from = find('hydration-history-from').value, to = find('hydration-history-to').value) {
    const params = new URLSearchParams();
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    const query = params.toString() ? `?${params.toString()}` : '';
    [hydrationHistory, hydrationInsights] = await Promise.all([
        request(`/api/hydration/history${query}`),
        request(insightsPath('HYDRATION', 0)),
    ]);
    renderHydrationHistory();
}

let workoutDashboard = null;

async function loadExercisesData() {
    const from = find('exercise-filter-from').value;
    const to = find('exercise-filter-to').value;
    const params = new URLSearchParams();
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    const query = params.toString() ? `?${params.toString()}` : '';
    [exercises, workoutDashboard] = await Promise.all([
        request(`/api/exercises${query}`),
        request('/api/workouts'),
    ]);
    renderWorkoutDashboard();
    renderExercises();
    refreshSuggestionLists();
}

async function showApp(session) {
    [tasks, routine] = await Promise.all([request('/api/tasks'), request('/api/routine')]);
    serverToday = routine.today;
    selectedDate = routine.date;
    todayRoutine = routine.items;
    hydrationDate = serverToday;
    find('day-extras').open = false;
    find('progress-filter').reset();
    find('progress-from').value = shiftIsoDate(serverToday, -6);
    find('progress-to').value = serverToday;
    find('progress-from').max = serverToday;
    find('progress-to').max = serverToday;
    syncProgressFilter();

    find('username').textContent = session.username;
    find('login-view').hidden = true;
    header.hidden = false;
    expandMenu(!compact.matches);
    find('account').hidden = false;
    find('routine-date').value = selectedDate;
    find('hydration-date').value = hydrationDate;

    const historyFrom = shiftIsoDate(serverToday, -13);
    find('hydration-history-from').value = historyFrom;
    find('hydration-history-to').value = serverToday;
    find('hydration-history-from').max = serverToday;
    find('hydration-history-to').max = serverToday;
    find('hydration-entry-date').max = serverToday;
    find('goal-entry-date').max = serverToday;
    find('exercise-filter-from').max = serverToday;
    find('exercise-filter-to').max = serverToday;
    find('exercise-filter-from').value = '';
    find('exercise-filter-to').value = '';

    resetHabitEditor();
    resetGoalEditor();
    resetGoalEntryEditor();
    resetHydrationEntryEditor();
    resetExerciseEditor();
    setTaskFilter('all');
    setHabitFilter('ACTIVE');
    setGoalFilter('ACTIVE');
    setActiveView('routine');
    renderRoutine();
    renderTasks();
    await loadPlannerHydration();
    if (typeof startReminderMonitor === 'function') startReminderMonitor();
}

async function run(control, action, { login = false } = {}) {
    if (busy) return;
    busy = true;
    const shell = typeof document !== 'undefined' ? document.querySelector('main.shell') : null;
    shell?.setAttribute('aria-busy', 'true');
    if (control) control.disabled = true;
    notice(login ? 'Entrando…' : '');
    try {
        await action();
    } catch (error) {
        if (error.status === 401) {
            showLogin();
            notice(login ? 'Credenciais inválidas ou e-mail ainda não confirmado.' : 'Sua sessão terminou. Entre novamente.', true);
        } else {
            if (error.status === 403) csrf = undefined;
            notice(error instanceof ApiError ? error.message : 'Não foi possível conectar ao KAIROS.', true);
        }
    } finally {
        if (control) control.disabled = false;
        shell?.removeAttribute('aria-busy');
        busy = false;
    }
}

/* ---------- Hoje (Rotina + Hidratação + Metas + Exercícios + Tarefas) ---------- */

function renderRoutine() {
    if (!routine) return;
    const isToday = routine.date === routine.today;
    const isFuture = routine.date > routine.today;
    syncCalendarControls();

    const doneCount = routine.items.filter((item) => item.state === 'DONE').length;
    const pendingCount = routine.items.filter((item) => item.state === 'PENDING').length;
    const missedCount = routine.items.filter((item) => item.state === 'MISSED').length;
    const summaryParts = [];
    if (routine.items.length === 0) {
        summaryParts.push('Nenhum hábito programado para esta data');
    } else {
        summaryParts.push(plural(doneCount, 'realizado', 'realizados'));
        if (pendingCount > 0 || (!isFuture && isToday)) {
            summaryParts.push(plural(pendingCount, 'pendente', 'pendentes'));
        }
        if (missedCount > 0) {
            summaryParts.push(plural(missedCount, 'não realizado', 'não realizados'));
        }
    }
    const scheduled = routine.items.filter((item) => item.scheduled && item.state !== 'CANCELLED');
    if (scheduled.length) {
        summaryParts.unshift(plural(scheduled.length, 'programado', 'programados'));
        if (!isFuture) {
            const realized = scheduled.filter((item) => item.state === 'DONE').length;
            summaryParts.push(`${formatPercent(realized * 100 / scheduled.length)} dos programados`);
        }
    }
    find('routine-summary').textContent = summaryParts.join(' · ');

    routineList.replaceChildren(...routine.items.map((item) => renderRoutineItem(item, isFuture)));
    const emptyBox = find('routine-empty');
    emptyBox.hidden = routine.items.length > 0;
    find('routine-empty-text').textContent = 'Nenhum hábito programado para esta data.';
    renderTodayTasks();
    if (typeof renderMyRoutine === 'function' && typeof document !== 'undefined') renderMyRoutine();
}

function renderRoutineItem(item, isFuture, date = selectedDate) {
    const row = find('routine-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = item.name;
    const badge = row.querySelector('.state-badge');
    const displayState = plannerState(item, undefined, date);
    badge.textContent = STATE_LABELS[displayState];
    badge.classList.add(STATE_CLASSES[displayState]);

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
    if (isFuture && item.state === 'PENDING') {
        toggle.textContent = 'Data futura';
        toggle.disabled = true;
    } else {
        toggle.textContent = item.state === 'PENDING' ? 'Realizar' : 'Reabrir';
        toggle.setAttribute('aria-label', `${toggle.textContent} ${item.name}`);
        toggle.hidden = !item.scheduled && item.state === 'PENDING';
        toggle.addEventListener('click', () => run(toggle, async () => {
            notice(await changeActivity(item, date, item.state === 'PENDING' ? 'DONE' : 'PENDING'));
        }));
    }

    const historyBtn = row.querySelector('.routine-history');
    historyBtn.setAttribute('aria-label', `Ver histórico de ${item.name}`);
    historyBtn.addEventListener('click', () => run(historyBtn, async () => {
        await openView('habits');
        await openHistory(item.habitId);
    }));

    return row;
}

function renderTodayHydration() {
    if (!todayHydration) return;
    const isFuture = todayHydration.date > todayHydration.today;
    const summary = find('today-hydration-summary');
    const bar = find('today-hydration-bar');
    const fill = find('today-hydration-fill');
    bar.hidden = false;
    if (todayHydration.targetMl != null) {
        summary.textContent = `${formatMl(todayHydration.consumedMl)} de ${formatMl(todayHydration.targetMl)} (${formatPercent(todayHydration.percentage)})`;
        applyProgress(bar, fill, todayHydration.percentage);
    } else {
        summary.textContent = `${formatMl(todayHydration.consumedMl)} · Meta diária não configurada`;
        applyProgress(bar, fill, 0);
    }
    find('today-hydration-quick').hidden = isFuture;
    if (typeof renderMyRoutineHydration === 'function') renderMyRoutineHydration();
}

function renderTodayGoals() {
    const active = todayGoals.filter((goal) => goal.status === 'ACTIVE' && goal.startedInPeriod);
    const completed = active.filter((goal) => goal.currentPeriod.completed).length;
    find('today-goals-summary').textContent = active.length
        ? `${completed} de ${plural(active.length, 'meta atingida', 'metas atingidas')} no período`
        : 'Acompanhe suas metas diárias, semanais e mensais.';

    const visible = active;
    todayGoalsList.replaceChildren(...visible.map((goal) => {
        const row = find('today-goal-template').content.firstElementChild.cloneNode(true);
        const period = goal.currentPeriod;
        row.querySelector('.compact-title').textContent = `${goal.name} (${GOAL_FREQ_LABELS[goal.frequency]})`;
        row.querySelector('.goal-percent').textContent = formatPercent(period.percentage);
        row.querySelector('.goal-ratio').textContent =
            `${formatDecimal(period.achievedAmount)} / ${formatDecimal(period.targetAmount)} ${goal.unit}`;
        applyProgress(row.querySelector('.progress-track'), row.querySelector('.progress-fill'), period.percentage);
        return row;
    }));
    find('today-goals-empty').hidden = visible.length > 0;
}

function renderTodayExercises() {
    const weekMinutes = weeklyExercises.reduce((total, item) => total + item.durationMinutes, 0);
    find('today-exercises-week').textContent =
        `Semana de ${formatShortDate(exerciseWeek(selectedDate)[0])} · ${plural(weeklyExercises.length, 'sessão', 'sessões')} · ${weekMinutes} min`;
    const totalMinutes = todayExercises.reduce((acc, item) => acc + item.durationMinutes, 0);
    find('today-exercises-summary').textContent = todayExercises.length
        ? `Na data selecionada · ${plural(todayExercises.length, 'atividade', 'atividades')} · ${totalMinutes} min`
        : 'Sem atividades registradas nesta data.';
    const visible = todayExercises;
    todayExercisesList.replaceChildren(...visible.map((item) => {
        const row = find('today-exercise-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.compact-title').textContent = item.exerciseType;
        const meta = [`${item.durationMinutes} min`];
        if (item.category) meta.push(item.category);
        if (item.linkedGoals?.length) {
            meta.push(plural(item.linkedGoals.length, 'meta vinculada', 'metas vinculadas'));
        }
        row.querySelector('.compact-meta').textContent = meta.join(' · ');
        return row;
    }));
    find('today-exercises-empty').hidden = visible.length > 0;
}

const taskDialog = find('task-dialog');
const taskHome = taskForm.parentElement;
let draft;

function openQuickTask(time = '', task = null, date = selectedCalendarDate(), focusId = 'task-title') {
    if (busy) return;
    draft = { id: editingTaskId, fields: [...taskForm.querySelectorAll('input, textarea')].map(field => field.value) };
    resetTaskEditor();
    taskDialog.append(taskForm);
    if (task) editTask(task);
    else {
        find('task-date').value = date;
        find('task-time').value = time;
    }
    find('dialog-error').textContent = '';
    taskDialog.showModal();
    find(focusId).focus();
}

function closeQuickTask() {
    if (!taskDialog.open) return;
    taskDialog.close();
    taskHome.append(taskForm);
    resetTaskEditor();
    const previous = tasks.find(task => task.id === draft.id);
    if (previous) editTask(previous);
    taskForm.querySelectorAll('input, textarea').forEach((field, i) => { field.value = draft.fields[i]; });
    draft = null;
}

find('quick-task').addEventListener('click', () => openQuickTask());
find('close-task').addEventListener('click', () => { if (!busy) closeQuickTask(); });
taskDialog.addEventListener('cancel', event => {
    event.preventDefault();
    if (!busy) closeQuickTask();
});

const dayClock = new Intl.DateTimeFormat('pt-BR', {
    timeZone: 'America/Sao_Paulo', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
});

function updateClock() {
    const marker = find('hours').querySelector('.planner-now');
    const now = dayClock.format(new Date());
    const current = routine && selectedDate === serverToday;
    find('now').textContent = current ? 'Agora · ' + now : '';
    if (!marker) return;
    marker.hidden = !current;
    if (current) marker.style.top = dayOffset(timeMinutes(now));
    if (current) {
        find('hours').querySelectorAll('.planner-event:is([data-state="PENDING"], [data-state="LATE"])').forEach(button => {
            const state = button.dataset.time < now ? 'LATE' : 'PENDING';
            if (button.dataset.state !== state) labelPlannerEvent(button, state);
        });
    }
}
setInterval(() => {
    updateClock();
}, 30000);

function timeMinutes(time) {
    return Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));
}

function dayOffset(minutes) {
    return `${minutes / 1440 * 100}%`;
}

function plannerState(item, now = dayClock.format(new Date()), date = item.scheduledDate) {
    const state = item.state ?? (item.completed ? 'DONE' : 'PENDING');
    if (state !== 'PENDING') return state;
    if (date && (date < serverToday ||
        (date === serverToday && item.scheduledTime?.slice(0, 5) < now))) return 'LATE';
    return 'PENDING';
}

function plannerStateLabel(habit, state) {
    if (habit) return STATE_LABELS[state];
    return { DONE: 'Concluída', PENDING: 'Pendente', MISSED: 'Não realizada', CANCELLED: 'Cancelada', LATE: 'Atrasada' }[state];
}

function labelPlannerEvent(button, state) {
    button.dataset.state = state;
    const habit = button.dataset.kind === 'habit';
    const meta = `${button.dataset.time} · ${plannerStateLabel(habit, state)}`;
    const name = button.querySelector('strong').textContent;
    button.querySelector('.planner-event-meta').textContent = meta;
    const duration = button.dataset.duration ? `${button.dataset.duration} min` : 'Sem duração';
    button.setAttribute('aria-label', `${name}, ${meta}, ${duration}, ${habit ? 'hábito' : 'tarefa'}`);
    button.title = `${name} · ${meta} · ${duration}`;
}

function layoutDay(items) {
    const blocks = items.filter(item => item.scheduledTime)
        .map(item => {
            const start = timeMinutes(item.scheduledTime);
            const duration = Math.min(item.durationMinutes ?? 0, 1440 - start);
            return { item, start, duration, end: start + duration };
        })
        .sort((a, b) => a.start - b.start || b.end - a.end);
    let group = [];
    let lanes = [];
    const finishGroup = () => group.forEach(block => { block.columns = lanes.length; });
    for (const block of blocks) {
        // Uma atividade sem duração ocupa apenas seu instante, inclusive diante de outro início igual.
        const available = previous => previous.end <= block.start && previous.start !== block.start;
        if (lanes.every(available)) {
            finishGroup();
            group = [];
            lanes = [];
        }
        const free = lanes.findIndex(available);
        block.lane = free < 0 ? lanes.length : free;
        lanes[block.lane] = block;
        group.push(block);
    }
    finishGroup();
    return blocks;
}

const activityDialog = find('planner-details');
let activityTrigger;

function positionActivity() {
    if (!activityDialog.open || !activityTrigger?.isConnected) return;
    const rect = activityTrigger.getBoundingClientRect();
    const { offsetWidth: width, offsetHeight: height } = activityDialog;
    const { clientWidth, clientHeight } = document.documentElement;
    const left = Math.max(12, Math.min(rect.left, clientWidth - width - 12));
    const preferredTop = rect.bottom + height + 20 <= clientHeight ? rect.bottom + 8 : rect.top - height - 8;
    const top = Math.max(12, Math.min(preferredTop, clientHeight - height - 12));
    activityDialog.style.setProperty('--activity-left', `${left}px`);
    activityDialog.style.setProperty('--activity-top', `${top}px`);
}

function showActivity(trigger, kind, title, content) {
    find('planner-details-kind').textContent = kind;
    find('planner-details-title').textContent = title;
    find('planner-details-list').replaceChildren(content);
    find('activity-notice').hidden = true;
    if (!activityDialog.open) {
        activityTrigger = trigger;
        activityDialog.showModal();
    }
    activityDialog.scrollTop = 0;
    find('close-activity').focus({ preventScroll: true });
    positionActivity();
}

function closeActivity() {
    if (!activityDialog.open) return;
    activityDialog.close();
    const target = activityTrigger?.isConnected ? activityTrigger : find('agenda-title');
    target.focus({ preventScroll: true });
    activityTrigger = null;
}

find('close-activity').addEventListener('click', closeActivity);
activityDialog.addEventListener('cancel', event => {
    event.preventDefault();
    closeActivity();
});
function isActivityBackdrop(event) {
    if (event.target !== activityDialog) return false;
    const { left, right, top, bottom } = activityDialog.getBoundingClientRect();
    return event.clientX < left || event.clientX > right || event.clientY < top || event.clientY > bottom;
}
let activityPointerOutside = false;
activityDialog.addEventListener('pointerdown', event => { activityPointerOutside = isActivityBackdrop(event); });
activityDialog.addEventListener('click', event => {
    if (activityPointerOutside && isActivityBackdrop(event)) closeActivity();
});
window.addEventListener('resize', positionActivity);

function activityEnd(item) {
    if (!item.scheduledTime || item.durationMinutes == null) return '—';
    const end = timeMinutes(item.scheduledTime) + item.durationMinutes;
    const hours = String(Math.floor(end / 60) % 24).padStart(2, '0');
    const minutes = String(end % 60).padStart(2, '0');
    return `${hours}:${minutes}${end >= 1440 ? ' (+1 dia)' : ''}`;
}

function activityAction(list, label, icon, tone, handler) {
    const button = progressElement('button', null, `quiet activity-action ${tone}`);
    button.type = 'button';
    const mark = progressElement('span', icon, 'activity-icon');
    mark.setAttribute('aria-hidden', 'true');
    button.append(mark, progressElement('span', label));
    button.addEventListener('click', () => handler(button));
    list.append(button);
}

function activityPath(item, date) {
    return item.habitId == null ? `/api/tasks/${item.id}` : `/api/habits/${item.habitId}/occurrences/${item.occurrenceDate ?? date}`;
}

async function changeActivity(item, date, state, extra = {}) {
    const habit = item.habitId != null;
    let path = activityPath(item, date) + '/state';
    const targetDate = habit ? date : item.scheduledDate;
    if (state === 'DONE' && targetDate && targetDate > serverToday) {
        const scheduledDate = formatFullDate(targetDate);
        const label = item.title ?? item.name;
        const kindWord = habit ? 'O hábito continua aparecendo' : 'A tarefa continua programada';
        if (!window.confirm(`Concluir “${label}” antecipadamente? ${kindWord} em ${scheduledDate} marcado como concluído antecipadamente.`)) {
            return null;
        }
        path += '?' + new URLSearchParams({ confirmedScheduledDate: targetDate });
    }
    const updated = await request(path, {
        method: 'PATCH', body: { state, expectedState: item.state, ...extra },
    });
    if (habit) {
        if (calendarMode !== 'day') await loadCalendarPeriod(calendarMode, calendarDate);
        else await loadTodayContext(selectedDate);
        if (historyHabitId === item.habitId) await loadHistory(item.habitId);
    } else {
        if (updated.recurrenceFrequency && updated.recurrenceFrequency !== 'ONCE') {
            tasks = await request('/api/tasks');
        } else {
            replaceTask(updated);
        }
        renderTasks();
        renderTodayTasks();
        if (typeof renderMyRoutine === 'function') renderMyRoutine();
    }
    return 'Estado atualizado: ' + plannerStateLabel(habit, updated.state) + '.';
}

function showMissedForm(item, date, trigger, entry, save) {
    const form = progressElement('form', null, 'activity-form');
    const reasonLabel = progressElement('label', 'Motivo (opcional)');
    const reason = progressElement('select');
    reason.add(new Option('Sem motivo', ''));
    for (const [value, label] of Object.entries(MISSED_REASONS)) reason.add(new Option(label, value));
    reason.value = entry?.reason ?? '';
    reasonLabel.append(reason);
    const detailsLabel = progressElement('label', 'Observação (opcional)');
    const details = progressElement('textarea');
    details.rows = 3;
    details.maxLength = 500;
    details.value = entry?.details ?? '';
    detailsLabel.append(details);
    const buttons = progressElement('div', null, 'form-actions');
    const submit = progressElement('button', 'Registrar');
    submit.type = 'submit';
    const back = progressElement('button', 'Voltar', 'quiet');
    back.type = 'button';
    back.addEventListener('click', () => openActivity(item, date, trigger));
    buttons.append(submit, back);
    form.append(reasonLabel, detailsLabel, buttons);
    form.addEventListener('submit', event => {
        event.preventDefault();
        save(submit, () => changeActivity(item, date, 'MISSED', {
            reason: reason.value || null, details: details.value,
        }));
    });
    showActivity(trigger, 'Não realizada', item.title ?? item.name, form);
    reason.focus();
}

async function showActivityHistory(item, date, trigger) {
    const path = activityPath(item, date);
    const [states, scheduling] = await Promise.all([request(path + '/history'), request(path + '/scheduling/history')]);
    const entries = [...states, ...scheduling].sort((a, b) => Date.parse(b.changedAt) - Date.parse(a.changedAt));
    const habit = item.habitId != null;
    const content = progressElement('div');
    const list = progressElement('ol', null, 'activity-history');
    if (!entries.length) content.append(progressElement('p', 'Nenhuma alteração registrada.', 'panel-meta'));
    const timestamp = new Intl.DateTimeFormat('pt-BR', {
        timeZone: 'America/Sao_Paulo', dateStyle: 'short', timeStyle: 'medium',
    });
    for (const entry of entries) {
        const row = progressElement('li');
        if (entry.scope) {
            list.append(scheduleHistoryRow(entry, timestamp));
            continue;
        }
        const current = plannerStateLabel(habit, entry.newState);
        const previous = entry.previousState && plannerStateLabel(habit, entry.previousState);
        const description = previous === current ? `${current} · Detalhes atualizados`
            : previous ? `${previous} → ${current}` : current;
        const time = progressElement('time', timestamp.format(new Date(entry.changedAt)), 'panel-meta');
        time.dateTime = entry.changedAt;
        row.append(time, progressElement('strong', description));
        if (entry.reason) row.append(progressElement('span', MISSED_REASONS[entry.reason]));
        if (entry.details) row.append(progressElement('span', entry.details, 'activity-history-details'));
        list.append(row);
    }
    if (entries.length) content.append(list);
    activityAction(content, 'Voltar', '↶', '', () => openActivity(item, date, trigger));
    showActivity(trigger, 'Histórico da atividade', item.title ?? item.name, content);
}

function scheduleSnapshot(item, date = item.scheduledDate, recurring = false) {
    const weekdays = recurring ? (item.frequency === 'DAILY' ? 127
        : item.weekdays.reduce((mask, day) => mask | (1 << (day - 1)), 0)) : null;
    return { date, time: item.scheduledTime?.slice(0, 5) || null, duration: item.durationMinutes ?? null, weekdays };
}

function scheduleSummary({ date, time, duration, weekdays }) {
    const days = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'];
    const recurrence = weekdays === 127 ? 'Diária' : weekdays == null ? null
        : days.filter((_, index) => weekdays & (1 << index)).join(', ');
    return [date ? formatFullDate(date) : 'Sem data', time?.slice(0, 5) || 'Sem horário',
        duration == null ? 'Sem duração' : `${duration} min`, recurrence].filter(Boolean).join(' · ');
}

function scheduleComparison(previous, next) {
    const comparison = progressElement('dl', null, 'activity-schedule-comparison');
    comparison.append(progressElement('dt', 'Programação anterior'), progressElement('dd', scheduleSummary(previous)),
        progressElement('dt', 'Nova programação'), progressElement('dd', scheduleSummary(next)));
    return comparison;
}

function scheduleHistoryRow(entry, timestamp) {
    const row = progressElement('li');
    const time = progressElement('time', timestamp.format(new Date(entry.changedAt)), 'panel-meta');
    time.dateTime = entry.changedAt;
    const labels = { INDIVIDUAL: 'Reagendamento', THIS_AND_FOLLOWING: 'Esta e as próximas ocorrências',
        ALL: 'Todas as ocorrências', SERIES_SETTINGS: 'Configuração da recorrência' };
    row.append(time, progressElement('strong', labels[entry.scope]), scheduleComparison(entry.previous, entry.next));
    if (entry.observation) row.append(progressElement('p', entry.observation, 'activity-history-details'));
    return row;
}

async function showSeriesHistory(habit, trigger, back) {
    const entries = await request(`/api/habits/${habit.habitId ?? habit.id}/scheduling/history`);
    const content = progressElement('div');
    const timestamp = new Intl.DateTimeFormat('pt-BR', {
        timeZone: 'America/Sao_Paulo', dateStyle: 'short', timeStyle: 'medium',
    });
    const list = progressElement('ol', null, 'activity-history');
    list.append(...entries.map(entry => scheduleHistoryRow(entry, timestamp)));
    content.append(entries.length ? list : progressElement('p', 'Nenhuma alteração registrada.'));
    if (back) activityAction(content, 'Voltar', '↶', '', back);
    showActivity(trigger, 'Histórico da recorrência', habit.name, content);
}

function confirmScheduleChange({ name, previous, next, trigger, scope, submit }) {
    const form = progressElement('form', null, 'activity-form');
    if (scope) form.append(progressElement('p', scope, 'panel-meta'));
    form.append(scheduleComparison(previous, next));
    const label = progressElement('label', 'Observação (opcional)');
    const observation = progressElement('textarea');
    observation.maxLength = 500;
    observation.rows = 3;
    label.append(observation);
    const buttons = progressElement('div', null, 'form-actions');
    const confirm = progressElement('button', 'Confirmar reagendamento');
    confirm.type = 'submit';
    const cancel = progressElement('button', 'Cancelar', 'quiet');
    cancel.type = 'button';
    cancel.addEventListener('click', closeActivity);
    buttons.append(confirm, cancel);
    form.append(label, buttons);
    form.addEventListener('submit', event => {
        event.preventDefault();
        submit(confirm, observation.value.trim() || null);
    });
    showActivity(trigger, 'Confirmar reagendamento', name, form);
    cancel.focus();
}

const HABIT_EDIT_SCOPES = {
    ONLY_THIS: 'Somente esta ocorrência',
    THIS_AND_FOLLOWING: 'Esta e as próximas ocorrências',
    ALL: 'Todas as ocorrências',
};

async function showHabitScheduleForm(item, date, trigger, scope, label, save) {
    const single = scope === 'ONLY_THIS';
    const effectiveFrom = scope === 'ALL' || date < serverToday ? serverToday : date;
    const values = single ? item
        : await request(`/api/habits/${item.habitId}/scheduling?date=${effectiveFrom}`);
    if (!activityDialog.open) return;

    const form = progressElement('form', null, 'activity-form');
    const input = (labelText, type, value) => {
        const field = progressElement('input');
        field.type = type;
        field.value = value ?? '';
        const label = progressElement('label', labelText);
        label.append(field);
        form.append(label);
        return field;
    };

    let destination;
    let frequency;
    let weekdays = [];
    if (single) {
        destination = input('Data', 'date', date);
        destination.required = true;
        destination.min = shiftIsoDate(serverToday, -730);
        destination.max = shiftIsoDate(serverToday, 366);
    } else {
        form.append(progressElement('p', `Programação a partir de ${formatFullDate(effectiveFrom)}.`, 'panel-meta'));
        const frequencyLabel = progressElement('label', 'Frequência');
        frequency = progressElement('select');
        frequency.add(new Option('Diária', 'DAILY'));
        frequency.add(new Option('Semanal', 'WEEKLY'));
        frequency.value = values.frequency;
        frequencyLabel.append(frequency);
        const days = progressElement('fieldset', null, 'activity-weekdays');
        days.append(progressElement('legend', 'Dias da semana'));
        weekdays = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'].map((name, index) => {
            const day = progressElement('input');
            day.type = 'checkbox';
            day.value = index + 1;
            day.checked = values.weekdays.includes(index + 1);
            const dayLabel = progressElement('label', name, 'activity-checkbox');
            dayLabel.prepend(day);
            days.append(dayLabel);
            return day;
        });
        const syncDays = () => { days.hidden = frequency.value !== 'WEEKLY'; };
        frequency.addEventListener('change', syncDays);
        syncDays();
        form.append(frequencyLabel, days);
    }
    const time = input('Horário (opcional)', 'time', values.scheduledTime?.slice(0, 5));
    const duration = input('Duração em minutos (opcional)', 'number', values.durationMinutes);
    duration.min = 1;
    duration.max = 1440;
    let confirmation;
    if (scope === 'ALL') {
        const checkLabel = progressElement('label', 'Confirmo a alteração de toda a programação a partir de hoje.', 'activity-checkbox');
        confirmation = progressElement('input');
        confirmation.type = 'checkbox';
        confirmation.required = true;
        checkLabel.prepend(confirmation);
        form.append(checkLabel);
    }
    const buttons = progressElement('div', null, 'form-actions');
    const submit = progressElement('button', 'Salvar programação');
    submit.type = 'submit';
    const back = progressElement('button', 'Voltar', 'quiet');
    back.type = 'button';
    back.addEventListener('click', () => openActivity(item, date, trigger));
    buttons.append(submit, back);
    form.append(buttons);
    form.addEventListener('submit', event => {
        event.preventDefault();
        const selectedDays = weekdays.filter(day => day.checked).map(day => Number(day.value));
        if (frequency?.value === 'WEEKLY' && selectedDays.length === 0) {
            notice('Escolha ao menos um dia da semana.', true);
            weekdays[0].focus();
            return;
        }
        const effective = single ? date : (effectiveFrom < values.startDate ? values.startDate : effectiveFrom);
        const previous = scheduleSnapshot(values, effective, !single);
        const nextValues = { frequency: frequency?.value, weekdays: selectedDays, scheduledTime: time.value,
            durationMinutes: duration.value ? Number(duration.value) : null };
        const next = scheduleSnapshot(nextValues, single ? destination.value : effective, !single);
        confirmScheduleChange({ name: item.name, previous, next, trigger, scope: label,
            submit: (confirm, observation) => save(confirm, async () => {
            await request(activityPath(item, date) + '/scheduling', {
                method: 'PATCH',
                body: {
                    scope, selectedDate: date, effectiveDate: destination?.value ?? null,
                    scheduledTime: time.value || null, durationMinutes: duration.value ? Number(duration.value) : null,
                    frequency: frequency?.value ?? null, weekdays: frequency?.value === 'WEEKLY' ? selectedDays : [],
                    confirmed: confirmation?.checked ?? false, observation, expectedSchedule: previous,
                },
            });
            if (calendarMode === 'day') await loadTodayContext(selectedDate);
            else await loadCalendarPeriod(calendarMode, calendarDate);
            if (historyHabitId === item.habitId) await loadHistory(item.habitId);
            return single ? 'Ocorrência atualizada.' : 'Programação atualizada.';
        }) });
    });
    showActivity(trigger, label, item.name, form);
    (destination ?? frequency).focus();
}

function openActivity(item, date, trigger) {
    if (busy) return;
    const habit = item.habitId != null;
    const state = plannerState(item, undefined, habit ? date : item.scheduledDate);
    const pending = state === 'PENDING' || state === 'LATE';
    const content = document.createDocumentFragment();
    const facts = progressElement('dl', null, 'activity-facts');
    const values = [
        ['Início', item.scheduledTime?.slice(0, 5) ?? 'Sem horário'],
        ['Fim', activityEnd(item)],
        ['Duração', item.durationMinutes == null ? 'Sem duração' : `${item.durationMinutes} min`],
        ['Estado', plannerStateLabel(habit, state)],
    ];
    if (!habit && state === 'DONE') {
        const completedAt = item.completedAt ? new Intl.DateTimeFormat('pt-BR', {
            timeZone: 'America/Sao_Paulo', dateStyle: 'short', timeStyle: 'short',
        }).format(new Date(item.completedAt)) : 'Data e hora indisponíveis';
        values.push(['Conclusão real', completedAt]);
        const punctuality = TASK_PUNCTUALITY_LABELS[item.punctuality];
        if (punctuality) values.push(['Pontualidade', punctuality]);
    }
    for (const [label, value] of values) {
        const fact = progressElement('div');
        const detail = progressElement('dd', value);
        if (label === 'Estado') detail.dataset.state = state;
        fact.append(progressElement('dt', label), detail);
        facts.append(fact);
    }
    const actions = progressElement('div', null, 'activity-actions');
    content.append(facts, actions);
    const mutate = (button, operation) => run(button, async () => {
        const message = await operation();
        if (message == null) return;
        closeActivity();
        notice(message);
    });
    if (pending) {
        if (!habit || date <= serverToday && item.scheduled) {
            activityAction(actions, habit ? 'Concluir ocorrência' : 'Concluir', '✓', 'activity-success',
                button => mutate(button, () => changeActivity(item, date, 'DONE')));
            activityAction(actions, 'Marcar como não realizada', '!', 'activity-attention',
                () => showMissedForm(item, date, trigger, null, mutate));
        }
        if (!habit || item.scheduled) {
            activityAction(actions, habit ? 'Cancelar ocorrência' : 'Cancelar tarefa', '×', 'activity-attention',
                button => mutate(button, () => changeActivity(item, date, 'CANCELLED')));
        }
    } else {
        activityAction(actions, habit ? 'Reabrir ocorrência' : 'Reabrir', '↶', 'activity-attention',
            button => mutate(button, () => changeActivity(item, date, 'PENDING')));
        if (state === 'MISSED') {
            activityAction(actions, 'Editar motivo e observação', '✎', '', async button => {
                let entry;
                await run(button, async () => {
                    [entry] = await request(activityPath(item, date) + '/history');
                });
                if (entry?.newState === 'MISSED' && activityDialog.open) showMissedForm(item, date, trigger, entry, mutate);
            });
        }
    }
    activityAction(actions, 'Ver histórico', '≡', '', button => run(button, () => showActivityHistory(item, date, trigger)));
    if (habit) {
        activityAction(actions, 'Histórico da recorrência', '↻', '', button =>
            run(button, () => showSeriesHistory(item, trigger, () => openActivity(item, date, trigger))));
        if (item.habitStatus !== 'ARCHIVED') {
            const series = progressElement('div', null, 'activity-series');
            for (const [scope, label] of Object.entries(HABIT_EDIT_SCOPES)) {
                activityAction(series, label, '✎', '', button => run(button,
                    () => showHabitScheduleForm(item, date, trigger, scope, label, mutate)));
            }
            content.append(series);
        }
    } else {
        const edit = focusId => {
            if (busy) return;
            closeActivity();
            openQuickTask('', item, date, focusId);
        };
        activityAction(actions, 'Editar', '✎', '', () => edit('task-title'));
        activityAction(actions, 'Reagendar', '↻', '', () => edit('task-date'));
        activityAction(actions, 'Excluir', '×', 'activity-danger', button => {
            if (!busy && confirmTaskDeletion(item)) mutate(button, () => deleteTask(item));
        });
    }
    showActivity(trigger, `${habit ? 'Ocorrência de hábito' : 'Tarefa'} · ${date ? formatFullDate(date) : 'Sem data'}`,
        item.title ?? item.name, content);
}

function snapPlannerMinute(minutes) {
    return Math.max(0, Math.min(1435, Math.round(minutes / 5) * 5));
}

function plannerTime(minutes) {
    return String(Math.floor(minutes / 60)).padStart(2, '0') + ':' + String(minutes % 60).padStart(2, '0');
}

function confirmPlannerMove(item, date, destination, trigger) {
    const { date: nextDate, time } = destination;
    const previous = scheduleSnapshot(item, date);
    const next = { ...previous, date: nextDate, time };
    confirmScheduleChange({ name: item.title ?? item.name, previous, next, trigger,
        scope: item.habitId != null ? 'Somente esta ocorrência' : null,
        submit: (confirm, observation) => run(confirm, async () => {
        const path = activityPath(item, date);
        let success = 'Atividade reagendada.';
        if (item.habitId != null) {
            await request(path + '/scheduling', {
                method: 'PATCH',
                body: { scope: 'ONLY_THIS', selectedDate: date, effectiveDate: nextDate,
                    scheduledTime: time, durationMinutes: item.durationMinutes, observation, expectedSchedule: previous },
            });
        } else {
            const current = await request(path);
            if (current.scheduledDate !== date || current.scheduledTime !== item.scheduledTime
                    || current.durationMinutes !== item.durationMinutes) {
                throw new ApiError(409, 'A programação da tarefa mudou. Atualize a agenda e tente novamente.');
            }
            const updated = await request(path, {
                method: 'PUT',
                body: { title: current.title, notes: current.notes, category: current.category, scheduledDate: nextDate,
                    scheduledTime: time, durationMinutes: current.durationMinutes, observation, expectedSchedule: previous },
            });
            replaceTask(updated);
            renderTasks();
            renderTodayTasks();
        }
        try {
            if (calendarMode === 'day') await loadCalendarPeriod('day', nextDate);
            else await loadCalendarPeriod(calendarMode, calendarDate);
        } catch (error) {
            if (error.status === 401) throw error;
            success = 'Atividade reagendada. Reabra a agenda para atualizar a exibição.';
        }
        closeActivity();
        notice(success);
    }) });
}

function bindPlannerMove(button, item, date, start) {
    let preventClick = false;
    button.addEventListener('click', event => {
        if (preventClick && event.detail !== 0) {
            event.preventDefault();
            event.stopImmediatePropagation();
        }
        preventClick = false;
    }, true);
    button.addEventListener('pointerdown', event => {
        preventClick = false;
        if (!event.isPrimary || event.button !== 0 || busy || activityDialog.open
                || (event.pointerType === 'touch' && !event.target.closest('.planner-drag-handle'))) return;
        const { clientX: startX, clientY: startY, pointerId } = event;
        const source = button.closest('[data-drop-date]');
        if (!source) return;
        const scrollport = source.closest('#hours, #calendar-period');
        const bounds = source.getBoundingClientRect();
        const offset = startY - (bounds.top + start * bounds.height / 1440);
        const controller = new AbortController();
        const options = { signal: controller.signal };
        const preview = progressElement('div', null, 'planner-drag-preview');
        preview.setAttribute('aria-hidden', 'true');
        let active = false;
        let frame;
        let destination;
        let minute = snapPlannerMinute(start);
        let x = startX;
        let y = startY;

        const renderDestination = () => {
            const element = document.elementFromPoint(x, y);
            const column = element?.closest('[data-drop-date]');
            const adjacent = calendarMode === 'day' && element?.closest('#prev-day, #next-day');
            destination = null;
            preview.remove();
            preview.classList.toggle('planner-drag-adjacent', Boolean(adjacent));
            if (column && scrollport.contains(column)) {
                const rect = column.getBoundingClientRect();
                minute = snapPlannerMinute((y - offset - rect.top) * 1440 / rect.height);
                const visibleDuration = Math.min(item.durationMinutes ?? 0, 1440 - minute);
                preview.style.top = dayOffset(minute);
                preview.style.height = dayOffset(visibleDuration);
                preview.classList.toggle('planner-drag-end', minute >= 1430);
                destination = { date: column.dataset.dropDate, time: plannerTime(minute) };
                column.append(preview);
            } else if (adjacent && !adjacent.disabled) {
                const nextDate = shiftIsoDate(date, adjacent.id === 'prev-day' ? -1 : 1);
                destination = { date: nextDate, time: plannerTime(minute) };
                adjacent.parentElement.append(preview);
            }
            if (destination) {
                preview.textContent = adjacent ? `${formatCompactDate(destination.date)} · ${destination.time}`
                    : destination.time;
            }
        };

        const edgeSpeed = (position, from, to) => {
            const edge = Math.min(36, (to - from) / 3);
            if (position < from || position > to) return 0;
            if (position < from + edge) return -Math.ceil((from + edge - position) / 3);
            if (position > to - edge) return Math.ceil((position - to + edge) / 3);
            return 0;
        };

        const tick = () => {
            if (!button.isConnected || activityDialog.open || busy) return finish();
            const rect = scrollport.getBoundingClientRect();
            if (x >= rect.left && x <= rect.right && y >= rect.top && y <= rect.bottom) {
                scrollport.scrollBy(edgeSpeed(x, rect.left, rect.right), edgeSpeed(y, rect.top, rect.bottom));
            } else if (y < 36 || y > innerHeight - 36) {
                window.scrollBy(0, edgeSpeed(y, 0, innerHeight));
            }
            renderDestination();
            frame = requestAnimationFrame(tick);
        };

        function finish(pointer) {
            if (pointer?.pointerId != null && pointer.pointerId !== pointerId) return;
            if (active && pointer?.type === 'pointerup') {
                x = pointer.clientX;
                y = pointer.clientY;
                renderDestination();
            }
            controller.abort();
            cancelAnimationFrame(frame);
            preview.remove();
            button.classList.remove('planner-drag-source');
            if (button.hasPointerCapture(pointerId)) button.releasePointerCapture(pointerId);
            if (active && pointer?.type === 'pointerup' && destination
                    && (destination.date !== date || destination.time !== plannerTime(start))) {
                confirmPlannerMove(item, date, destination, button);
            }
        }

        window.addEventListener('pointermove', move => {
            if (move.pointerId !== pointerId) return;
            x = move.clientX;
            y = move.clientY;
            if (!active && Math.hypot(x - startX, y - startY) >= (event.pointerType === 'touch' ? 10 : 6)) {
                active = true;
                preventClick = true;
                button.setPointerCapture(pointerId);
                button.classList.add('planner-drag-source');
                tick();
            }
        }, options);
        window.addEventListener('pointerup', finish, options);
        window.addEventListener('pointercancel', finish, options);
        button.addEventListener('lostpointercapture', lost => {
            if (lost.target === button) finish(lost);
        }, options);
        window.addEventListener('blur', finish, options);
        window.addEventListener('keydown', key => {
            if (key.key === 'Escape') {
                if (active) key.preventDefault();
                finish();
            }
        }, options);
    });
}

function plannerEvent(block, date) {
    const { item, start, duration, lane, columns } = block;
    const time = item.scheduledTime.slice(0, 5);
    const name = item.title ?? item.name;
    const button = progressElement('button', null, 'planner-event');
    button.type = 'button';
    button.dataset.kind = item.habitId != null ? 'habit' : 'task';
    button.dataset.time = time;
    button.dataset.duration = item.durationMinutes ?? '';
    button.style.top = dayOffset(start);
    button.style.height = dayOffset(duration);
    button.style.left = `${lane / columns * 100}%`;
    button.style.width = `${100 / columns}%`;
    button.classList.toggle('planner-event-compact', duration < 30);
    button.classList.toggle('planner-event-marker', duration < 10);
    button.classList.toggle('planner-event-instant', duration === 0);
    const surface = progressElement('span', null, 'planner-event-content');
    const label = progressElement('span', null, 'planner-event-meta');
    if (duration >= 10 && duration < 30) {
        const startLabel = progressElement('span', time, 'planner-event-time');
        startLabel.setAttribute('aria-hidden', 'true');
        surface.append(startLabel);
    }
    surface.append(progressElement('strong', name), label);
    button.append(surface);
    if (item.habitStatus !== 'ARCHIVED') {
        const handle = progressElement('span', '⋮⋮', 'planner-drag-handle');
        handle.setAttribute('aria-hidden', 'true');
        handle.title = 'Arrastar para reagendar';
        button.append(handle);
        bindPlannerMove(button, item, date, start);
    }
    labelPlannerEvent(button, plannerState(item, undefined, date));
    button.setAttribute('aria-haspopup', 'dialog');
    button.addEventListener('click', () => openActivity(item, date, button));
    return button;
}

function renderShortActivities(days, untimed = []) {
    const panel = find('planner-short');
    const rows = days.flatMap(({ date, blocks }) => blocks
        .filter(block => block.duration < 15)
        .map(({ item }) => {
            const button = calendarEntry(item, date);
            if (days.length > 1) button.prepend(progressElement('span', formatCompactDate(date), 'calendar-entry-time'));
            return button;
        }));
    rows.push(...untimed.map(item => calendarEntry(item, days[0].date)));
    panel.hidden = rows.length === 0;
    find('planner-short-list').replaceChildren(...rows);
}

const calendarMonth = new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric', timeZone: 'UTC' });
const calendarWeekdays = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'];

function calendarDates(mode, date) {
    if (mode === 'week') {
        const monday = weekStart(date);
        return Array.from({ length: 7 }, (_, index) => shiftIsoDate(monday, index));
    }
    const first = parseIsoDate(date);
    first.setUTCMonth(first.getUTCMonth() + 1, 0);
    return Array.from({ length: first.getUTCDate() }, (_, index) => date.slice(0, 8) + String(index + 1).padStart(2, '0'));
}

function shiftCalendarDate(mode, date, direction) {
    if (mode !== 'month') return shiftIsoDate(date, direction * (mode === 'week' ? 7 : 1));
    const target = parseIsoDate(date);
    const desiredDay = target.getUTCDate();
    target.setUTCMonth(target.getUTCMonth() + direction + 1, 0);
    target.setUTCDate(Math.min(desiredDay, target.getUTCDate()));
    return formatIsoDate(target);
}

function calendarBounds() {
    return [shiftIsoDate(serverToday, -730), shiftIsoDate(serverToday, 366)];
}

function selectedCalendarDate() {
    return calendarMode === 'day' || find('agenda').hidden ? selectedDate : calendarDate;
}

function syncCalendarControls() {
    const routineOnly = find('agenda').hidden;
    const multipleDays = !routineOnly && calendarMode !== 'day';
    find('calendar-controls').hidden = routineOnly;
    find('calendar-period').hidden = !multipleDays;
    find('calendar-summary').hidden = !multipleDays;
    find('hours').hidden = multipleDays;
    find('now').hidden = multipleDays;
    find('day-extras').hidden = routineOnly || multipleDays;
    find('planner-summary').hidden = routineOnly;
    find('today-title').textContent = routineOnly ? 'Minha rotina' : multipleDays ? 'Calendário' : 'Hoje';
    find('agenda-title').textContent = multipleDays ? (calendarMode === 'week' ? 'Semana' : 'Mês') : 'Agenda diária';
    document.querySelectorAll('[data-calendar-mode]').forEach(button => {
        button.setAttribute('aria-pressed', String(button.dataset.calendarMode === calendarMode));
    });
    if (!serverToday) return;
    const date = selectedCalendarDate();
    const dates = multipleDays ? calendarDates(calendarMode, date) : [date];
    const [earliest, latest] = calendarBounds();
    const [previous, next, input] = ['prev-day', 'next-day', 'routine-date'].map(find);
    const period = multipleDays ? (calendarMode === 'week' ? 'semana' : 'mês') : 'dia';
    previous.setAttribute('aria-label', `${period} anterior`);
    next.setAttribute('aria-label', `Avançar ${period}`);
    previous.disabled = dates[0] <= earliest;
    next.disabled = dates.at(-1) >= latest;
    input.min = earliest;
    input.max = latest;
    input.value = date;
    find('go-today').hidden = !multipleDays && date === serverToday;
    let label = formatFullDate(date);
    if (!multipleDays && date !== serverToday) label += date > serverToday ? ' · Data futura' : ' · Data anterior';
    if (multipleDays) label = calendarMode === 'week'
        ? `${formatShortDate(dates[0])} – ${formatShortDate(dates.at(-1))}`
        : calendarMonth.format(parseIsoDate(date));
    find('today-date-label').textContent = label;
}

async function loadCalendarPeriod(mode, date) {
    if (mode === 'day') return loadTodayContext(date, { showDay: true });
    const dates = calendarDates(mode, date);
    const days = await request(`/api/routine/range?from=${dates[0]}&to=${dates.at(-1)}`);
    calendarMode = mode;
    calendarDate = date;
    calendarDays = days;
    if (days.length && days[0].today !== serverToday) {
        serverToday = days[0].today;
        todayRoutine = [];
    }
    todayRoutine = days.find(day => day.date === serverToday)?.items ?? todayRoutine;
    syncCalendarControls();
    renderPlannerProgress();
    renderCalendarPeriod();
    await loadPlannerHydration();
}

function filterCalendarItems(items) {
    return items.filter(item => find(item.habitId == null ? 'calendar-tasks' : 'calendar-habits').checked);
}

function calendarDateButton(date, label, enabled, count) {
    const button = progressElement('button', label, 'calendar-date');
    button.type = 'button';
    button.disabled = !enabled;
    const summary = count == null ? '' : `, ${plural(count, 'atividade', 'atividades')}`;
    button.setAttribute('aria-label', `Abrir ${formatFullDate(date)}${summary}`);
    if (date === serverToday) button.setAttribute('aria-current', 'date');
    button.addEventListener('click', () => run(null, async () => {
        await loadCalendarPeriod('day', date);
        find('agenda-title').focus({ preventScroll: true });
    }));
    return button;
}

function calendarEntry(item, date) {
    const name = item.title ?? item.name;
    const time = item.scheduledTime?.slice(0, 5) ?? 'Sem horário';
    const habit = item.habitId != null;
    const button = progressElement('button', name, 'calendar-entry');
    button.type = 'button';
    button.dataset.kind = habit ? 'habit' : 'task';
    button.dataset.state = plannerState(item, undefined, item.habitId != null ? date : item.scheduledDate);
    button.title = `${time} · ${name} · ${plannerStateLabel(habit, button.dataset.state)}`;
    button.setAttribute('aria-label', `${button.title}, ${habit ? 'hábito' : 'tarefa'}, ${formatCompactDate(date)}`);
    button.setAttribute('aria-haspopup', 'dialog');
    button.addEventListener('click', () => openActivity(item, date, button));
    if (item.scheduledTime) button.prepend(progressElement('span', time, 'calendar-entry-time'));
    return button;
}

function calendarEntries(date, items, enabled, limit) {
    const entries = progressElement('div', null, 'calendar-entries');
    entries.append(...items.slice(0, limit).map(item => calendarEntry(item, date)));
    if (items.length > limit) {
        const more = calendarDateButton(date, `+${items.length - limit}`, enabled);
        more.classList.add('calendar-more');
        entries.append(more);
    }
    return entries;
}

function renderCalendarMonth(days) {
    const grid = progressElement('div', null, 'calendar-month');
    grid.append(...calendarWeekdays.map(name => progressElement('span', name, 'calendar-weekday')));
    const offset = (parseIsoDate(days[0].date).getUTCDay() + 6) % 7;
    for (let i = 0; i < offset; i++) grid.append(progressElement('div', null, 'calendar-padding'));
    for (const { date, items, enabled } of days) {
        const cell = progressElement('div', null, 'calendar-cell');
        const heading = progressElement('div', null, 'calendar-cell-heading');
        const number = String(parseIsoDate(date).getUTCDate());
        heading.append(calendarDateButton(date, number, enabled, items.length));
        if (items.length) {
            const count = progressElement('button', String(items.length), 'calendar-cell-count');
            count.type = 'button';
            count.setAttribute('aria-haspopup', 'dialog');
            count.setAttribute('aria-label', `Ver ${plural(items.length, 'atividade', 'atividades')} de ${formatFullDate(date)}`);
            count.addEventListener('click', () => {
                if (busy) return;
                const list = progressElement('div', null, 'calendar-entries activity-picker');
                list.append(...items.map(item => calendarEntry(item, date)));
                showActivity(count, formatFullDate(date), 'Atividades do dia', list);
            });
            heading.append(count);
        }
        cell.append(heading, calendarEntries(date, items, enabled, enabled ? 2 : items.length));
        grid.append(cell);
    }
    const trailing = (7 - (offset + days.length) % 7) % 7;
    for (let i = 0; i < trailing; i++) grid.append(progressElement('div', null, 'calendar-padding'));
    return grid;
}

function renderCalendarWeek(days) {
    const week = progressElement('div', null, 'calendar-week');
    const top = progressElement('div', null, 'calendar-week-top');
    const headers = progressElement('div', null, 'calendar-week-headers');
    const untimed = progressElement('div', null, 'calendar-week-untimed');
    const body = progressElement('div', null, 'calendar-week-body');
    headers.append(progressElement('div'));
    untimed.append(progressElement('span', 'Sem horário', 'calendar-week-label'));
    const hours = Array.from({ length: 24 }, (_, hour) => String(hour).padStart(2, '0') + ':00');
    const ruler = progressElement('div', null, 'calendar-week-ruler');
    ruler.setAttribute('aria-hidden', 'true');
    ruler.append(...hours.map(time => progressElement('div', time)));
    body.append(ruler);
    const widths = ['58px'];
    let minWidth = 58;
    for (const [index, { date, items, enabled, blocks }] of days.entries()) {
        headers.append(calendarDateButton(date, `${calendarWeekdays[index]} ${formatCompactDate(date)}`, enabled));
        const loose = items.filter(item => !item.scheduledTime);
        untimed.append(calendarEntries(date, loose, enabled, enabled ? 2 : loose.length));
        const track = progressElement('div', null, 'calendar-week-track');
        if (enabled) track.dataset.dropDate = date;
        track.setAttribute('aria-label', formatFullDate(date));
        track.setAttribute('role', 'group');
        track.append(...hours.map(time => {
            const slot = progressElement('button', null, 'slot');
            slot.type = 'button';
            slot.disabled = !enabled;
            slot.setAttribute('aria-label', `Nova tarefa às ${time}, ${formatCompactDate(date)}`);
            slot.addEventListener('click', event => {
                const rect = slot.getBoundingClientRect();
                const quarter = event.detail ? Math.max(0, Math.min(3, Math.floor((event.clientY - rect.top) / rect.height * 4))) : 0;
                openQuickTask(time.slice(0, 3) + String(quarter * 15).padStart(2, '0'), null, date);
            });
            return slot;
        }));
        const columnWidth = Math.max(105, 62 * Math.max(1, ...blocks.map(block => block.columns)));
        widths.push(`minmax(${columnWidth}px, 1fr)`);
        minWidth += columnWidth;
        track.append(...blocks.map(block => plannerEvent(block, date)));
        body.append(track);
    }
    week.style.setProperty('--week-columns', widths.join(' '));
    week.style.minWidth = `${minWidth}px`;
    top.append(headers, untimed);
    week.append(top, body);
    return week;
}

function renderCalendarPeriod() {
    const region = find('calendar-period');
    const dates = calendarDates(calendarMode, calendarDate);
    const occurrences = new Map(calendarDays.map(day => [day.date, day.items]));
    const tasksByDate = Map.groupBy(tasks, task => task.scheduledDate);
    const days = dates.map(date => ({
        date,
        enabled: occurrences.has(date),
        items: filterCalendarItems([...(occurrences.get(date) ?? []), ...(tasksByDate.get(date) ?? [])])
            .sort((a, b) => (a.scheduledTime ?? '24:00').localeCompare(b.scheduledTime ?? '24:00')),
    }));
    const count = days.reduce((sum, day) => sum + day.items.length, 0);
    find('calendar-summary').textContent = count ? plural(count, 'atividade no período', 'atividades no período')
        : 'Nenhuma atividade com os filtros selecionados neste período.';
    const key = `${calendarMode}-${dates[0]}`;
    const changed = region.dataset.start !== key;
    const { scrollTop, scrollLeft } = region;
    const week = calendarMode === 'week' ? days.map(day => ({ ...day, blocks: layoutDay(day.items) })) : [];
    region.replaceChildren(week.length ? renderCalendarWeek(week) : renderCalendarMonth(days));
    region.dataset.start = key;
    const firstHour = Math.min(8, ...days.flatMap(day => day.items.filter(item => item.scheduledTime)
        .map(item => Math.floor(timeMinutes(item.scheduledTime) / 60))));
    const hourHeight = region.querySelector('.slot')?.offsetHeight ?? 0;
    region.scrollTop = changed ? Math.max(0, firstHour - 1) * hourHeight : scrollTop;
    region.scrollLeft = changed ? 0 : scrollLeft;
    renderShortActivities(week);
}

function renderAgenda() {
    if (!routine) return;
    const hours = find('hours');
    const changed = hours.dataset.date !== selectedDate;
    const offset = hours.scrollTop;
    const dayTasks = tasks.filter(task => task.scheduledDate === selectedDate);
    const activities = filterCalendarItems([...routine.items, ...dayTasks]);
    const grid = progressElement('div', null, 'planner-grid');
    grid.dataset.dropDate = selectedDate;
    grid.append(...Array.from({ length: 24 }, (_, index) => {
        const time = String(index).padStart(2, '0') + ':00';
        const add = progressElement('button', time, 'slot');
        add.type = 'button';
        add.setAttribute('aria-label', 'Nova tarefa às ' + time);
        add.addEventListener('click', event => {
            const rect = add.getBoundingClientRect();
            const quarter = event.detail && event.clientX > rect.left + 56
                ? Math.min(3, Math.max(0, Math.floor((event.clientY - rect.top) / rect.height * 4))) : 0;
            openQuickTask(time.slice(0, 3) + String(quarter * 15).padStart(2, '0'));
        });
        return add;
    }));
    const track = progressElement('div', null, 'planner-track');
    const marker = progressElement('div', null, 'planner-now');
    marker.setAttribute('aria-hidden', 'true');
    track.append(marker);
    const blocks = layoutDay(activities);
    track.append(...blocks.map(block => plannerEvent(block, selectedDate)));
    grid.style.setProperty('--planner-lanes', Math.max(1, ...blocks.map(block => block.columns)));
    grid.append(track);
    hours.replaceChildren(grid);
    if (hours.offsetWidth) hours.dataset.date = selectedDate;
    else delete hours.dataset.date;
    updateClock();
    const first = blocks[0]?.start ?? 480;
    const now = timeMinutes(dayClock.format(new Date()));
    const anchor = selectedDate === serverToday ? now : first;
    hours.scrollTop = changed ? Math.max(0, (anchor - 60) / 1440 * grid.offsetHeight) : offset;
    renderShortActivities([{ date: selectedDate, blocks }], activities.filter(item => !item.scheduledTime));
}

function renderPlannerProgress() {
    const activities = filterCalendarItems([...todayRoutine, ...tasks.filter(task => task.scheduledDate === serverToday)])
        .filter(item => item.state !== 'CANCELLED');
    const done = activities.filter(item => item.completed || item.state === 'DONE').length;
    find('agenda-count').textContent = activities.length ? done + ' de ' + activities.length + ' atividades concluídas' : 'Nenhuma atividade para hoje';
    const progress = find('planner-progress');
    applyProgress(progress, progress.firstElementChild, activities.length ? 100 * done / activities.length : 0);
}

function renderTodayTasks({ agenda = true } = {}) {
    if (agenda) {
        if (!find('today-view').hidden && !find('agenda').hidden) {
            renderPlannerProgress();
            if (calendarMode === 'day') renderAgenda();
            else renderCalendarPeriod();
        }
        else delete find('hours').dataset.date;
    }
    if (!find('day-extras').open || find('day-extras').hidden) return;
    const openTasks = tasks.filter((task) => task.state === 'PENDING');
    const completed = tasks.filter((task) => task.completed);
    find('today-tasks-summary').textContent =
        `${plural(openTasks.length, 'pendente', 'pendentes')} · ${plural(completed.length, 'concluída', 'concluídas')}`;
    const visible = [...openTasks, ...completed, ...tasks.filter(task => ['MISSED', 'CANCELLED'].includes(task.state))];
    todayTasksList.replaceChildren(...visible.map((task) => {
        const row = find('today-task-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.compact-title').textContent = task.title;
        const meta = [];
        meta.push(task.scheduledDate ? formatCompactDate(task.scheduledDate) : 'Sem data');
        if (task.scheduledTime) meta.push(task.scheduledTime.slice(0, 5));
        if (task.durationMinutes) meta.push(`${task.durationMinutes} min`);
        const completeBtn = row.querySelector('.compact-complete');
        completeBtn.hidden = task.state !== 'PENDING';
        meta.push(plannerStateLabel(false, plannerState(task)));
        if (task.punctuality) meta.push(TASK_PUNCTUALITY_LABELS[task.punctuality]);
        row.querySelector('.compact-meta').textContent = meta.join(' · ');
        completeBtn.setAttribute('aria-label', `Concluir ${task.title}`);
        completeBtn.addEventListener('click', () => run(completeBtn, async () => {
            const message = await changeActivity(task, task.scheduledDate, 'DONE');
            if (message != null) notice(message);
        }));
        return row;
    }));
    find('today-tasks-empty').hidden = visible.length > 0;
}

function progressElement(tag, text, className) {
    const element = document.createElement(tag);
    if (text != null) element.textContent = text;
    if (className) element.className = className;
    return element;
}

function syncProgressFilter() {
    const custom = find('progress-period').value === 'custom';
    find('progress-custom').hidden = !custom;
    for (const id of ['progress-from', 'progress-to']) {
        find(id).required = custom;
        find(id).disabled = !custom;
    }
}

async function loadProgress() {
    const mode = find('progress-period').value;
    const params = new URLSearchParams(mode === 'custom'
        ? { from: find('progress-from').value, to: find('progress-to').value }
        : { days: mode });
    const results = find('progress-results');
    results.replaceChildren(progressElement('p', 'Carregando…'));
    try {
        renderProgress(await request(`/api/progress?${params}`));
    } catch (error) {
        results.replaceChildren(progressElement('p', 'Indicadores indisponíveis para o período solicitado.'));
        throw error;
    }
}

function progressPanel(title, summary) {
    const panel = progressElement('section', null, 'panel');
    panel.append(progressElement('h2', title), progressElement('p', summary, 'panel-meta'));
    return panel;
}

function setInsightsFilter(days) {
    insightsFilters.forEach(button => {
        button.setAttribute('aria-pressed', String(button.dataset.insightsDays === days));
    });
}

async function loadInsights() {
    const active = insightsFilters.find(button => button.getAttribute('aria-pressed') === 'true');
    const version = ++insightsRequest;
    const results = find('insights-results');
    const period = find('insights-period');
    results.replaceChildren();
    period.textContent = 'Carregando…';
    try {
        const data = await request(`/api/insights?days=${active.dataset.insightsDays}`);
        if (version !== insightsRequest) return;
        renderInsights(data, results);
        period.textContent = `${formatShortDate(data.from)} a ${formatShortDate(data.to)}`;
    } catch {
        if (version === insightsRequest) period.textContent = 'Não foi possível carregar os indicadores.';
    }
}

function insightsSuggestionsCard({ enoughDataForSuggestions, suggestions }) {
    const panel = progressElement('section', null, 'panel insights-card insights-wide insights-suggestions');
    panel.append(progressElement('h2', 'Sugestões para este período'));
    if (!suggestions.length) {
        panel.append(progressElement('p', enoughDataForSuggestions
            ? 'Nenhuma sugestão necessária neste período.'
            : 'Ainda não há dados suficientes para sugestões. Continue registrando suas atividades.', 'insights-empty'));
        return panel;
    }
    const list = progressElement('ul', null, 'insights-suggestion-list');
    for (const item of suggestions) {
        const entry = progressElement('li');
        const action = progressElement('p');
        action.append(progressElement('strong', 'Sugestão: '), document.createTextNode(item.action));
        entry.append(progressElement('strong', item.title, 'insights-suggestion-title'),
            progressElement('p', item.reason, 'panel-meta'), action);
        list.append(entry);
    }
    panel.append(list);
    return panel;
}

function insightsCard(title, value, caption, tone, activities) {
    const panel = progressElement('section', null, `panel insights-card ${tone}`);
    panel.append(progressElement('h2', title), progressElement('strong', value, 'insights-value'),
        progressElement('p', caption, 'panel-meta'));
    if (activities.length) {
        const details = progressElement('details');
        details.append(progressElement('summary', 'Ver atividades'), insightsActivityList(activities));
        panel.append(details);
    }
    return panel;
}

function insightsActivityList(activities) {
    const list = progressElement('ul', null, 'insights-activities');
    for (const activity of activities) {
        const kind = activity.kind === 'TASK' ? 'Tarefa' : 'Hábito';
        const outcome = activity.state === 'DONE' ? 'Realizada' : 'Não realizada';
        const reason = activity.state === 'MISSED'
            ? ` · ${MISSED_REASONS[activity.reason] ?? 'Sem motivo informado'}` : '';
        const item = progressElement('li');
        const date = formatCompactDate(activity.date);
        const schedule = activity.scheduledDate && activity.scheduledDate !== activity.date
            ? ` · Programada para ${formatCompactDate(activity.scheduledDate)}` : '';
        item.append(progressElement('strong', activity.name),
            progressElement('span', `${kind} · ${date} · ${outcome}${reason}${schedule}`, 'panel-meta'));
        list.append(item);
    }
    return list;
}

function formatInsightsRate(rate) {
    if (rate == null) return '—';
    if (rate > 0 && rate < 0.1) return '< 0,1%';
    if (rate < 100 && rate > 99.9) return '> 99,9%';
    return `${rate.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`;
}

/** Linha de gráfico horizontal compacta. Com atividades, abre a lista que compõe o indicador. */
function insightsBarRow({ label, hint, value, percent, tone, activities, note }) {
    const row = progressElement('li', null, 'insights-bar-row');
    const head = progressElement('div', null, 'insights-bar-head');
    const text = progressElement('span', null, 'insights-bar-label');
    text.append(progressElement('strong', label));
    if (hint) text.append(progressElement('span', hint, 'panel-meta'));
    head.append(text, progressElement('span', value, 'insights-bar-value'));
    const track = progressElement('div', null, `insights-bar-track ${tone}`);
    track.setAttribute('aria-hidden', 'true');
    const fill = progressElement('span');
    fill.style.width = `${Math.min(100, Math.max(0, percent ?? 0))}%`;
    track.append(fill);
    if (activities.length) {
        const details = progressElement('details');
        details.append(progressElement('summary', 'Ver atividades'), insightsActivityList(activities));
        row.append(head, track);
        if (note) row.append(progressElement('p', note, 'panel-meta insights-note'));
        row.append(details);
    } else {
        row.append(head, track);
        if (note) row.append(progressElement('p', note, 'panel-meta insights-note'));
    }
    return row;
}

function insightsChartCard(title, caption, rows, emptyText) {
    const panel = progressElement('section', null, 'panel insights-card insights-wide');
    panel.append(progressElement('h2', title), progressElement('p', caption, 'panel-meta'));
    if (!rows.length) {
        panel.append(progressElement('p', emptyText, 'insights-empty'));
        return panel;
    }
    const list = progressElement('ul', null, 'insights-bars');
    rows.forEach(row => list.append(insightsBarRow(row)));
    panel.append(list);
    return panel;
}

const INSIGHTS_WEEKDAYS = {
    MONDAY: 'Segunda-feira', TUESDAY: 'Terça-feira', WEDNESDAY: 'Quarta-feira', THURSDAY: 'Quinta-feira',
    FRIDAY: 'Sexta-feira', SATURDAY: 'Sábado', SUNDAY: 'Domingo',
};

function insightsAnalysisCards({ outcomes, reasons, withoutReason, difficulties, weekdays, categories = [], records, correlations }) {
    const totalMissed = outcomes.filter(activity => activity.state === 'MISSED').length;
    const topReason = Math.max(1, ...reasons.map(item => item.count));
    const reasonRows = reasons.map(item => ({
        label: MISSED_REASONS[item.reason] ?? item.reason, value: String(item.count), tone: 'insights-attention',
        percent: 100 * item.count / topReason, activities: item.activities,
    }));
    const cards = [
        insightsChartCard('Motivos de não realização',
            totalMissed ? `${plural(totalMissed, 'atividade não realizada', 'atividades não realizadas')} no período` : 'Nenhuma não realização no período',
            reasonRows,
            totalMissed
                ? 'Nenhum motivo informado para as não realizações deste período.'
                : 'Sem atividades não realizadas neste período.'),
        insightsCard('Sem motivo informado', withoutReason.count,
            totalMissed ? `de ${totalMissed} não realizadas` : 'Sem atividades não realizadas',
            'insights-attention', withoutReason.activities),
        insightsChartCard('Desempenho por categoria',
            'Conclusão agrupada por categoria de tarefas e hábitos avaliados no período.',
            categories.map(item => ({
                label: item.category,
                hint: item.missed > 0 ? `${plural(item.missed, 'não realizada', 'não realizadas')}` : 'Sem falhas',
                value: `${item.completed} de ${item.evaluated} · ${formatInsightsRate(item.completionRate)}`,
                percent: item.completionRate, tone: 'insights-positive', activities: item.activities,
                note: item.smallSample ? 'Amostra pequena' : '',
            })), 'Nenhuma atividade categorizada com resultado neste período.'),
        insightsChartCard('Maiores dificuldades',
            'Tarefas e hábitos com mais não realizações. O percentual considera apenas atividades com resultado registrado.',
            difficulties.map(item => ({
                label: item.name, hint: item.kind === 'TASK' ? 'Tarefa' : 'Hábito',
                value: `${item.missed} de ${item.evaluated} · ${formatInsightsRate(item.missedRate)}`,
                percent: item.missedRate, tone: 'insights-attention', activities: item.activities,
                note: item.smallSample ? 'Poucas avaliações: o percentual ainda não indica um padrão.' : '',
            })), 'Nenhuma tarefa ou hábito não realizado neste período.'),
        insightsChartCard('Desempenho por dia da semana',
            'Conclusão sobre as atividades avaliadas em cada dia. Poucas avaliações não indicam um padrão.',
            weekdays.map(item => ({
                label: INSIGHTS_WEEKDAYS[item.day] ?? item.day,
                value: item.evaluated
                    ? `${formatInsightsRate(item.completionRate)} · ${plural(item.evaluated, 'avaliada', 'avaliadas')}`
                    : 'Sem dados',
                percent: item.completionRate, tone: 'insights-positive', activities: item.activities,
                note: item.evaluated && item.smallSample ? 'Amostra pequena' : '',
            })), 'Sem dados neste período.'),
    ];
    if (records) cards.push(insightsRecordsCard(records));
    if (correlations) cards.push(insightsCorrelationsCard(correlations));
    return cards;
}

function insightsRecordsCard(records) {
    const panel = progressElement('section', null, 'panel insights-card insights-wide');
    panel.append(
        progressElement('h2', 'Recordes do período'),
        progressElement('p', 'Destaques de consistência consolidados a partir dos seus registros.', 'panel-meta')
    );
    const grid = progressElement('div', null, 'insights-mini-grid');
    const items = [
        ['Sequência atual', `${records.currentStreakDays} ${records.currentStreakDays === 1 ? 'dia' : 'dias'}`],
        ['Melhor sequência', `${records.bestStreakDays} ${records.bestStreakDays === 1 ? 'dia' : 'dias'}`],
        ['Dias ativos', `${records.activeDays} ${records.activeDays === 1 ? 'dia' : 'dias'}`],
        ['Total realizado', `${records.totalCompleted}`],
        ['Melhor dia', records.bestWeekday ? (INSIGHTS_WEEKDAYS[records.bestWeekday] ?? records.bestWeekday) : '—'],
        ['Categoria destaque', records.topCategory ?? '—'],
    ];
    for (const [label, value] of items) {
        const box = progressElement('div', null, 'insights-mini-stat');
        box.append(progressElement('span', label), progressElement('strong', value));
        grid.append(box);
    }
    panel.append(grid);
    return panel;
}

function insightsCorrelationsCard(corr) {
    const panel = progressElement('section', null, 'panel insights-card insights-wide');
    panel.append(
        progressElement('h2', 'Correlação com humor e energia'),
        progressElement('p', corr.checkinDays
            ? `Baseado em ${plural(corr.checkinDays, 'check-in diário', 'check-ins diários')} registrados no Diário.`
            : 'Registre humor e energia no módulo Diário para acompanhar como influenciam sua rotina.', 'panel-meta')
    );
    if (!corr.checkinDays) {
        const btn = progressElement('button', 'Abrir Diário rápido', 'quiet');
        btn.type = 'button';
        btn.addEventListener('click', () => run(btn, () => openView('journal')));
        panel.append(btn);
        return panel;
    }
    const fmtScore = (val) => val == null ? '—' : `${val.toLocaleString('pt-BR', { maximumFractionDigits: 1 })} / 5`;
    const grid = progressElement('div', null, 'insights-mini-grid');
    const stats = [
        ['Humor médio', fmtScore(corr.avgMood)],
        ['Energia média', fmtScore(corr.avgEnergy)],
        ['Conclusão (humor alto 4–5)', corr.highMoodDays ? `${formatInsightsRate(corr.highMoodCompletionRate)} (${corr.highMoodDays}d)` : '—'],
        ['Conclusão (humor baixo 1–2)', corr.lowMoodDays ? `${formatInsightsRate(corr.lowMoodCompletionRate)} (${corr.lowMoodDays}d)` : '—'],
        ['Conclusão (energia alta 4–5)', corr.highEnergyDays ? `${formatInsightsRate(corr.highEnergyCompletionRate)} (${corr.highEnergyDays}d)` : '—'],
        ['Conclusão (energia baixa 1–2)', corr.lowEnergyDays ? `${formatInsightsRate(corr.lowEnergyCompletionRate)} (${corr.lowEnergyDays}d)` : '—'],
    ];
    for (const [label, value] of stats) {
        const box = progressElement('div', null, 'insights-mini-stat');
        box.append(progressElement('span', label), progressElement('strong', value));
        grid.append(box);
    }
    panel.append(grid);
    return panel;
}

let insightsTab = 'summary';
let lastInsightsData = null;

function setInsightsTab(tab) {
    insightsTab = tab;
    document.querySelectorAll('[data-insights-tab]').forEach((btn) => {
        btn.setAttribute('aria-selected', String(btn.dataset.insightsTab === tab));
    });
    const results = find('insights-results');
    const heatmap = find('insights-heatmap-section');
    if (heatmap) heatmap.hidden = tab !== 'heatmap';
    if (results) results.hidden = tab === 'heatmap';
    if (tab === 'heatmap') {
        void loadHeatmap();
    } else if (lastInsightsData && results) {
        renderInsights(lastInsightsData, results);
    }
}

document.querySelectorAll('[data-insights-tab]').forEach((btn) => {
    btn.addEventListener('click', () => setInsightsTab(btn.dataset.insightsTab));
});

function insightsWeekdayBarCard(weekdays) {
    const panel = progressElement('section', null, 'panel insights-card insights-wide');
    const best = weekdays.filter((w) => w.evaluated > 0 && w.completionRate != null)
        .sort((a, b) => b.completionRate - a.completionRate)[0];
    panel.append(
        progressElement('h2', 'Por dia da semana'),
        progressElement('p', best
            ? `Melhor dia: ${INSIGHTS_WEEKDAYS[best.day]} (${formatInsightsRate(best.completionRate)})`
            : 'Sem atividades avaliadas no período.', 'panel-meta')
    );
    const chart = progressElement('div', null, 'vbar-chart');
    const shortLabels = { MONDAY: 'Seg', TUESDAY: 'Ter', WEDNESDAY: 'Qua', THURSDAY: 'Qui', FRIDAY: 'Sex', SATURDAY: 'Sáb', SUNDAY: 'Dom' };
    for (const item of weekdays) {
        const col = progressElement('div', null, 'vbar-col');
        const pct = item.completionRate;
        const pctText = pct == null ? '—' : `${Math.round(pct)}%`;
        const bar = progressElement('div', null, 'vbar-bar'
            + (pct == null ? ' is-empty' : pct >= 85 ? ' is-high' : pct < 50 ? ' is-low' : ''));
        bar.style.height = pct == null ? '8px' : `${Math.max(12, Math.round(pct * 1.35))}px`;
        bar.title = `${INSIGHTS_WEEKDAYS[item.day]}: ${pct == null ? 'Sem dados' : `${formatInsightsRate(pct)} (${item.completed}/${item.evaluated})`}`;
        col.append(
            progressElement('span', pctText, 'vbar-pct'),
            bar,
            progressElement('span', shortLabels[item.day] ?? item.day, 'vbar-day')
        );
        chart.append(col);
    }
    panel.append(chart);
    return panel;
}

function renderInsights(data, results) {
    lastInsightsData = data;
    const heatmap = find('insights-heatmap-section');
    if (heatmap) heatmap.hidden = insightsTab !== 'heatmap';
    results.hidden = insightsTab === 'heatmap';
    if (insightsTab === 'heatmap') return;

    const { completionRate, completed, outcomes, early, bestStreak, reasons, withoutReason, difficulties, weekdays, categories = [], records, correlations } = data;
    const rate = formatInsightsRate(completionRate);
    const missed = outcomes.filter(activity => activity.state === 'MISSED');
    let streakRange = 'Sem dias registrados';
    if (bestStreak.days === 1) streakRange = formatCompactDate(bestStreak.from);
    if (bestStreak.days > 1) streakRange = `${formatCompactDate(bestStreak.from)} a ${formatCompactDate(bestStreak.to)}`;

    if (insightsTab === 'difficulties') {
        const totalMissed = missed.length;
        const topReason = Math.max(1, ...reasons.map(item => item.count));
        const reasonRows = reasons.map(item => ({
            label: MISSED_REASONS[item.reason] ?? item.reason, value: String(item.count), tone: 'insights-attention',
            percent: 100 * item.count / topReason, activities: item.activities,
        }));
        results.replaceChildren(
            insightsCard('Não realizadas', totalMissed, 'Marcadas como não realizadas', 'insights-attention', missed),
            insightsCard('Sem motivo informado', withoutReason.count,
                totalMissed ? `de ${totalMissed} não realizadas` : 'Tudo registrado', 'insights-attention', withoutReason.activities),
            insightsChartCard('Por que não realizou?',
                totalMissed ? `${plural(totalMissed, 'ocorrência', 'ocorrências')} no período` : 'Nenhuma falha no período',
                reasonRows,
                totalMissed ? 'Nenhum motivo informado neste período.' : 'Sem atividades não realizadas.'),
            insightsChartCard('Maiores dificuldades',
                'Atividades com mais não realizações no período.',
                difficulties.map(item => ({
                    label: item.name, hint: item.kind === 'TASK' ? 'Tarefa' : 'Hábito',
                    value: `${item.missed}/${item.evaluated} · ${formatInsightsRate(item.missedRate)}`,
                    percent: item.missedRate, tone: 'insights-attention', activities: item.activities,
                    note: item.smallSample ? 'Amostra pequena' : '',
                })), 'Nenhuma atividade não realizada neste período.')
        );
        return;
    }

    if (insightsTab === 'wellbeing') {
        results.replaceChildren(
            correlations ? insightsCorrelationsCard(correlations) : progressElement('p', 'Sem registros no Diário.', 'panel-meta'),
            ...(records ? [insightsRecordsCard(records)] : [])
        );
        return;
    }

    // Aba padrão: Resumo (Opção B limpa e espaçosa)
    const sugPanel = progressElement('section', null, 'panel insights-card insights-wide insights-suggestions');
    sugPanel.append(progressElement('h2', 'Sugestões'));
    if (!data.suggestions.length) {
        sugPanel.append(progressElement('p', data.enoughDataForSuggestions
            ? 'Ritmo equilibrado — nenhuma ação urgente neste período.'
            : 'Continue registrando suas atividades para liberar sugestões personalizadas.', 'insights-empty'));
    } else {
        const sugGrid = progressElement('div', null, 'insights-sug-grid');
        for (const item of data.suggestions) {
            const box = progressElement('div', null, 'insights-sug-item');
            box.append(
                progressElement('strong', item.title),
                progressElement('p', `${item.reason} ${item.action}`)
            );
            sugGrid.append(box);
        }
        sugPanel.append(sugGrid);
    }

    const catCard = insightsChartCard('Por categoria',
        'Taxa de conclusão agrupada por área.',
        categories.map(item => ({
            label: item.category,
            hint: item.missed > 0 ? `${plural(item.missed, 'falha', 'falhas')}` : '100% em dia',
            value: `${item.completed}/${item.evaluated} · ${formatInsightsRate(item.completionRate)}`,
            percent: item.completionRate, tone: 'insights-positive', activities: item.activities,
            note: item.smallSample ? 'Amostra pequena' : '',
        })), 'Adicione categorias às suas atividades para ver esta análise.');

    results.replaceChildren(
        insightsCard('Taxa de conclusão', rate, outcomes.length
            ? `${completed} de ${outcomes.length} atividades` : 'Sem registros', 'insights-positive', outcomes),
        insightsCard('Não realizadas', missed.length,
            missed.length ? `${withoutReason.count} sem motivo` : 'Nenhuma falha', 'insights-attention', missed),
        insightsCard('Antecipadas', early.length, 'Tarefas e hábitos antes do prazo', 'insights-positive', early),
        insightsCard('Melhor sequência', `${bestStreak.days} ${bestStreak.days === 1 ? 'dia' : 'dias'}`,
            records ? `Atual: ${records.currentStreakDays}d · ${streakRange}` : streakRange, '', bestStreak.activities),
        sugPanel,
        catCard,
        insightsWeekdayBarCard(weekdays),
        ...(records ? [insightsRecordsCard(records)] : [])
    );
}

insightsFilters.forEach(button => button.addEventListener('click', () => {
    setInsightsFilter(button.dataset.insightsDays);
    void loadInsights();
}));

function progressChart(rows) {
    const list = progressElement('ul', null, 'indicator-chart');
    for (const { label, value, amount, max } of rows) {
        const line = progressElement('li');
        line.append(progressElement('span', label), progressElement('strong', value));
        if (max > 0) {
            const meter = progressElement('meter');
            meter.max = max;
            meter.value = Math.min(max, amount);
            meter.setAttribute('aria-hidden', 'true');
            line.append(meter);
        }
        list.append(line);
    }
    return list;
}

function renderActivityCalendar(days) {
    const months = new Map();
    for (const day of days) {
        const key = day.date.slice(0, 7);
        if (!months.has(key)) months.set(key, []);
        months.get(key).push(day);
    }
    const calendar = progressPanel('Calendário de atividades', 'Hábito realizado, consumo de água ou exercício registrado.');
    const formatter = new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric' });
    for (const month of months.values()) {
        const grid = progressElement('ul', null, 'activity-calendar');
        const detail = progressElement('p', 'Selecione um dia para ver os registros.', 'panel-meta');
        detail.setAttribute('aria-live', 'polite');
        const first = parseIsoDate(month[0].date);
        calendar.append(progressElement('h3', formatter.format(first)));
        ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'].forEach((day) =>
            grid.append(progressElement('li', day, 'calendar-weekday')));
        for (let index = 0; index < (first.getUTCDay() + 6) % 7; index++) {
            const spacer = progressElement('li');
            spacer.setAttribute('aria-hidden', 'true');
            grid.append(spacer);
        }
        for (const { date, habits, water, exercise } of month) {
            const activity = [];
            if (habits.completed) activity.push(`${habits.completed} hábito(s)`);
            if (water.entryCount) activity.push(formatMl(water.consumedMl));
            if (exercise.sessions) activity.push(`${exercise.sessions} exercício(s)`);
            const cell = progressElement('li');
            const button = progressElement('button', String(Number(date.slice(-2))),
                activity.length ? 'calendar-active' : 'calendar-day');
            button.type = 'button';
            const description = activity.join(' · ') || 'Sem registro de atividade';
            const accessible = `${formatFullDate(date)} · ${description}`;
            button.setAttribute('aria-label', accessible);
            button.addEventListener('click', () => { detail.textContent = accessible; });
            cell.append(button);
            grid.append(cell);
        }
        calendar.append(grid, detail);
    }
    return calendar;
}

function renderProgress({ from, to, days, goals: trends, categories = [] }) {
    const range = progressElement('p', `${formatPeriodRange(from, to)} · Visão clara da sua evolução`, 'panel-meta');
    const scheduled = days.reduce((sum, day) => sum + day.habits.scheduled, 0);
    const done = days.reduce((sum, day) => sum + day.habits.completedAsScheduled, 0);
    const overallPct = scheduled ? Math.round(done * 100 / scheduled) : null;

    // Sequência ativa de dias com alguma conclusão no período
    let currentStreak = 0;
    for (let i = days.length - 1; i >= 0; i--) {
        if (days[i].habits.completed > 0 || days[i].exercise.sessions > 0) currentStreak++;
        else if (i < days.length - 1) break;
    }

    const waterDays = days.filter(({ water }) => water && (water.entryCount || water.targetMl != null));
    const waterWithEntries = waterDays.filter(({ water }) => water.entryCount > 0);
    const avgWater = waterWithEntries.length
        ? Math.round(waterWithEntries.reduce((s, d) => s + d.water.consumedMl, 0) / waterWithEntries.length) : 0;
    const waterTargets = waterDays.filter(({ water }) => water.targetMl != null);
    const waterHits = waterTargets.filter(({ water }) => water.consumedMl >= water.targetMl).length;

    const exerciseDays = days.filter(({ exercise }) => exercise.sessions);
    const sessions = exerciseDays.reduce((sum, day) => sum + day.exercise.sessions, 0);
    const minutes = exerciseDays.reduce((sum, day) => sum + day.exercise.minutes, 0);

    const makeKpi = (label, value, sub, tone = '') => {
        const card = progressElement('div', null, 'kpi-card');
        card.append(
            progressElement('span', label, 'kpi-label'),
            progressElement('strong', value, `kpi-value ${tone}`),
            progressElement('span', sub, 'kpi-sub')
        );
        return card;
    };

    const kpis = progressElement('div', null, 'kpi-strip-4');
    kpis.append(
        makeKpi('Consistência geral', overallPct == null ? '—' : `${overallPct}%`,
            scheduled ? `${done} de ${scheduled} atividades concluídas` : 'Sem atividades no período', 'kpi-green'),
        makeKpi('Sequência ativa', `${currentStreak} ${currentStreak === 1 ? 'dia' : 'dias'}`,
            `${days.filter(d => d.habits.completed > 0).length} dias com atividade`, 'kpi-purple'),
        makeKpi('Hidratação média', avgWater ? formatMl(avgWater) : '0 ml',
            waterTargets.length ? `Meta batida em ${waterHits} de ${waterTargets.length} dias` : 'Sem meta definida', 'kpi-blue'),
        makeKpi('Exercícios', `${plural(sessions, 'treino', 'treinos')}`,
            sessions ? `${minutes} min acumulados` : 'Nenhum treino no período')
    );

    // Gráfico vertical Evolução diária (últimos até 14 dias legíveis)
    const dailyCard = progressElement('section', null, 'panel');
    dailyCard.append(
        progressElement('h2', 'Evolução diária'),
        progressElement('p', 'Percentual de conclusão das atividades por dia', 'panel-meta')
    );
    const recentDays = days.slice(-14);
    const vbar = progressElement('div', null, 'vbar-chart');
    for (const day of recentDays) {
        const col = progressElement('div', null, 'vbar-col');
        const pct = day.habits.scheduled ? Math.round(day.habits.completedAsScheduled * 100 / day.habits.scheduled) : null;
        const bar = progressElement('div', null, 'vbar-bar'
            + (pct == null ? ' is-empty' : pct >= 90 ? ' is-high' : pct < 50 ? ' is-low' : ''));
        bar.style.height = pct == null ? '8px' : `${Math.max(12, Math.round(pct * 1.4))}px`;
        bar.title = `${formatCompactDate(day.date)}: ${day.habits.completedAsScheduled}/${day.habits.scheduled}`;
        col.append(
            progressElement('span', pct == null ? '—' : `${pct}%`, 'vbar-pct'),
            bar,
            progressElement('span', day.date.slice(8, 10) + '/' + day.date.slice(5, 7), 'vbar-day')
        );
        vbar.append(col);
    }
    dailyCard.append(vbar);

    // Progresso por categoria
    const catCard = progressElement('section', null, 'panel');
    catCard.append(
        progressElement('h2', 'Progresso por categoria'),
        progressElement('p', categories.length ? 'Onde você manteve maior constância' : 'Nenhuma atividade categorizada no período.', 'panel-meta')
    );
    if (categories.length) {
        const list = progressElement('ul', null, 'hbar-list');
        for (const cat of categories) {
            const li = progressElement('li');
            const head = progressElement('div', null, 'hbar-head');
            head.append(
                progressElement('strong', cat.category),
                progressElement('span', `${formatPercent(cat.percentage)} · ${cat.completed}/${cat.total}`, cat.percentage >= 85 ? 'kpi-green' : 'kpi-purple')
            );
            const track = progressElement('div', null, 'hbar-track');
            const fill = progressElement('div', null, `hbar-fill${cat.percentage >= 85 ? ' is-green' : ''}`);
            fill.style.width = `${Math.min(100, Math.max(0, cat.percentage))}%`;
            track.append(fill);
            li.append(head, track);
            list.append(li);
        }
        catCard.append(list);
    }

    const middle = progressElement('div', null, 'progress-two-col');
    middle.append(dailyCard, catCard);

    // Metas em andamento (cards compactos)
    const goalsCard = progressElement('section', null, 'panel');
    goalsCard.append(
        progressElement('h2', 'Metas em andamento'),
        progressElement('p', trends.length ? 'Resumo direto do período atual' : 'Nenhuma meta ativa neste período.', 'panel-meta')
    );
    if (trends.length) {
        const gGrid = progressElement('div', null, 'progress-goals-grid');
        for (const goal of trends) {
            const latest = goal.periods[0];
            const pct = latest ? Math.round(Number(latest.percentage ?? 0)) : 0;
            const mini = progressElement('div', null, 'progress-goal-mini');
            const top = progressElement('div', null, 'hbar-head');
            top.append(
                progressElement('strong', goal.name),
                progressElement('span', `${pct}%`, pct >= 100 ? 'kpi-green' : 'kpi-purple')
            );
            const track = progressElement('div', null, 'hbar-track');
            const fill = progressElement('div', null, `hbar-fill${pct >= 100 ? ' is-green' : ''}`);
            fill.style.width = `${Math.min(100, Math.max(0, pct))}%`;
            track.append(fill);
            const sub = latest
                ? `${formatDecimal(latest.achievedAmount)} de ${formatDecimal(latest.targetAmount)} ${goal.unit}`
                : 'Sem registros ainda';
            mini.append(top, track, progressElement('span', sub, 'kpi-sub'));
            gGrid.append(mini);
        }
        goalsCard.append(gGrid);
    }

    find('progress-results').replaceChildren(range, kpis, middle, goalsCard);
}

/* ---------- Tarefas (KR-009 preservada) ---------- */

function setTaskFilter(value) {
    taskFilter = value;
    taskFilterButtons.forEach((button) => button.setAttribute('aria-pressed', String(button.dataset.filter === taskFilter)));
}

function resetTaskEditor() {
    editingTaskId = null;
    taskForm.reset();
    if (find('task-recurrence')) find('task-recurrence').value = 'ONCE';
    if (find('task-recurrence-wrap')) find('task-recurrence-wrap').hidden = false;
    if (find('task-weekdays-group')) find('task-weekdays-group').hidden = true;
    document.querySelectorAll('[data-task-rec]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.taskRec === 'ONCE')));
    document.querySelectorAll('[data-task-time-mode]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.taskTimeMode === 'fixed')));
    if (find('task-fixed-time-fields')) find('task-fixed-time-fields').hidden = false;
    if (find('task-window-time-fields')) find('task-window-time-fields').hidden = true;
    if (find('task-window-badge')) find('task-window-badge').textContent = '';
    find('form-title').textContent = 'Nova tarefa';
    find('save-task').textContent = 'Adicionar tarefa';
    find('cancel-edit').hidden = true;
}

function editTask(task) {
    editingTaskId = task.id;
    if (find('task-recurrence-wrap')) find('task-recurrence-wrap').hidden = false;
    const rec = task.recurrenceFrequency || 'ONCE';
    if (find('task-recurrence')) find('task-recurrence').value = rec;
    document.querySelectorAll('[data-task-rec]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.taskRec === rec)));
    if (find('task-weekdays-group')) find('task-weekdays-group').hidden = rec !== 'WEEKLY';
    document.querySelectorAll('input[name="task-weekday"]').forEach((box) => {
        box.checked = (task.recurrenceWeekdays ?? []).includes(Number(box.value));
    });
    find('task-title').value = task.title;
    if (find('task-category')) find('task-category').value = task.category ?? '';
    find('task-notes').value = task.notes ?? '';
    find('task-date').value = task.scheduledDate ?? '';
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

async function toggleTask(task) {
    return changeActivity(task, task.scheduledDate, task.state === 'PENDING' ? 'DONE' : 'PENDING');
}

function confirmTaskDeletion(task) {
    return window.confirm(`Excluir “${task.title}”?`);
}

async function deleteTask(task) {
    await request(`/api/tasks/${task.id}`, { method: 'DELETE' });
    tasks = tasks.filter(item => item.id !== task.id);
    if (editingTaskId === task.id) resetTaskEditor();
    renderTasks();
    renderTodayTasks();
    if (typeof renderMyRoutine === 'function') renderMyRoutine();
    return 'Tarefa excluída.';
}

function renderTask(task) {
    const row = find('task-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = task.title;
    const details = [plannerStateLabel(false, plannerState(task)),
        task.scheduledDate ? formatCompactDate(task.scheduledDate) : 'Sem data'];
    if (task.category) details.push(task.category);
    if (task.punctuality) details.push(TASK_PUNCTUALITY_LABELS[task.punctuality]);
    if (task.scheduledTime) details.push(task.scheduledTime.slice(0, 5));
    if (task.durationMinutes) details.push(`${task.durationMinutes} min`);
    row.querySelector('.task-meta').textContent = details.join(' · ');
    const notes = row.querySelector('.task-notes');
    notes.textContent = task.notes ?? '';
    notes.hidden = !task.notes;
    const toggle = row.querySelector('.toggle');
    toggle.textContent = task.state === 'PENDING' ? 'Concluir' : 'Reabrir';
    toggle.setAttribute('aria-label', `${toggle.textContent} ${task.title}`);
    toggle.addEventListener('click', () => run(toggle, async () => {
        const message = await toggleTask(task);
        if (message == null) return;
        find('tasks-title').focus({ preventScroll: true });
        notice(message);
    }));
    const edit = row.querySelector('.edit');
    edit.setAttribute('aria-label', `Editar ${task.title}`);
    edit.addEventListener('click', () => {
        if (!busy) editTask(task);
    });
    const actions = row.querySelector('.task-menu');
    actions.setAttribute('aria-label', `Ações de ${task.title}`);
    actions.addEventListener('click', () => openActivity(task, task.scheduledDate, actions));
    const remove = row.querySelector('.delete');
    remove.setAttribute('aria-label', `Excluir ${task.title}`);
    remove.addEventListener('click', () => {
        if (busy || !confirmTaskDeletion(task)) return;
        run(remove, async () => {
            const message = await deleteTask(task);
            find('tasks-title').focus();
            notice(message);
        });
    });
    return row;
}

function renderTasks() {
    const pending = tasks.filter((task) => task.state === 'PENDING').length;
    find('summary').textContent = `${plural(pending, 'pendente', 'pendentes')} · ${tasks.length} no total`;
    const visible = tasks.filter((task) => taskFilter === 'all' ||
        task.state === (taskFilter === 'done' ? 'DONE' : 'PENDING'));
    taskList.replaceChildren(...visible.map(task => renderTask(task)));
    const empty = find('empty');
    empty.hidden = visible.length > 0;
    empty.textContent = tasks.length ? 'Nenhuma tarefa neste filtro.' : 'Adicione sua primeira tarefa.';
}

/* ---------- Hábitos e Histórico (KR-010 preservada) ---------- */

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

function populateDatalist(elementId, values) {
    const list = find(elementId);
    if (!list) return;
    list.replaceChildren(...[...values].map((val) => {
        const option = document.createElement('option');
        option.value = val;
        return option;
    }));
}

function refreshSuggestionLists() {
    const habitCats = new Set(['Saúde', 'Bem-estar', 'Higiene', 'Alimentação', 'Estudos', 'Trabalho', 'Foco', 'Exercício', 'Casa', 'Finanças', 'Lazer', 'Organização']);
    habits.forEach((h) => { if (h.category) habitCats.add(h.category); });
    tasks.forEach((t) => { if (t.category) habitCats.add(t.category); });
    populateDatalist('habit-categories', habitCats);

    const goalCats = new Set(['Estudos', 'Leitura', 'Carreira', 'Saúde', 'Exercício']);
    const goalUnits = new Set(['horas', 'minutos', 'sessões', 'páginas', 'candidaturas', 'km']);
    goals.forEach((g) => {
        if (g.category) goalCats.add(g.category);
        if (g.unit) goalUnits.add(g.unit);
    });
    populateDatalist('goal-categories', goalCats);
    populateDatalist('goal-units', goalUnits);

    const exTypes = new Set(['Corrida', 'Musculação', 'Caminhada', 'Ciclismo', 'Natação', 'Alongamento']);
    const exCats = new Set(['Cardio', 'Força', 'Mobilidade', 'Esporte']);
    exercises.forEach((e) => {
        if (e.exerciseType) exTypes.add(e.exerciseType);
        if (e.category) exCats.add(e.category);
    });
    populateDatalist('exercise-types', exTypes);
    populateDatalist('exercise-categories', exCats);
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
    const seriesHistory = row.querySelector('.habit-series-history');
    seriesHistory.addEventListener('click', () => run(seriesHistory, () => showSeriesHistory(habit, seriesHistory)));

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
        await loadTodayContext(selectedDate);
        if (historyHabitId === habit.id) await loadHistory(habit.id);
        notice('Hábito pausado.');
    }));

    resumeBtn.setAttribute('aria-label', `Retomar ${habit.name}`);
    resumeBtn.addEventListener('click', () => run(resumeBtn, async () => {
        const updated = await request(`/api/habits/${habit.id}/resume`, { method: 'POST' });
        replaceHabit(updated);
        renderHabits();
        await loadTodayContext(selectedDate);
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
            await loadTodayContext(selectedDate);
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
    habitInsights = null;
    find('habit-insights').replaceChildren();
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
    [historyEntries, habitInsights] = await Promise.all([
        request(`/api/habits/${habitId}/history${query}`),
        request(insightsPath('HABIT', habitId)),
    ]);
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

    renderActivityInsights('habit-insights', 'HABIT', habit.id, habitInsights, 'ocorrência', 'ocorrências');
    historyList.replaceChildren(...historyEntries.map((entry) => {
        const row = find('history-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.history-date').textContent = formatShortDate(entry.date);
        const badge = row.querySelector('.history-state');
        badge.textContent = STATE_LABELS[entry.state] ?? entry.state;
        badge.classList.add(STATE_CLASSES[entry.state] ?? 'badge-pending');

        reflectionAction(row, 'HABIT', habit.id, entry.occurrenceDate, habitInsights, false);
        const actions = row.querySelector('.occurrence-menu');
        actions.setAttribute('aria-label', `Ações da ocorrência em ${formatCompactDate(entry.date)}`);
        actions.addEventListener('click', () => openActivity({
            ...habit, ...entry, habitId: habit.id, habitStatus: habit.status,
        }, entry.date, actions));
        const toggle = row.querySelector('.history-toggle');
        const pending = entry.state === 'PENDING';
        toggle.hidden = pending && !entry.scheduled;
        toggle.textContent = pending ? 'Marcar realizado' : 'Reabrir';
        toggle.setAttribute('aria-label', `${toggle.textContent} em ${formatCompactDate(entry.date)}`);
        toggle.addEventListener('click', () => run(toggle, async () => {
            notice(await changeActivity({ ...entry, habitId: habit.id }, entry.date, pending ? 'DONE' : 'PENDING'));
        }));
        return row;
    }));
    find('history-empty').hidden = historyEntries.length > 0;
}

/* ---------- Metas Personalizadas (KR-011) ---------- */

function setGoalFilter(value) {
    goalFilter = value;
    goalFilterButtons.forEach((button) =>
        button.setAttribute('aria-pressed', String(button.dataset.goalFilter === goalFilter)));
}

function updateGoalLivePreview() {
    const box = find('goal-live-preview');
    if (!box) return;
    const name = find('goal-name').value.trim();
    const target = find('goal-target').value.trim();
    const unit = find('goal-unit').value.trim();
    const freq = find('goal-frequency').value;
    const freqWord = freq === 'DAILY' ? 'por dia' : freq === 'MONTHLY' ? 'por mês' : 'por semana';
    if (!name && !target && !unit) {
        box.textContent = 'Preencha o objetivo acima para ver o resumo da sua meta.';
        return;
    }
    box.textContent = `Resumo: atingir ${target || '___'} ${unit || 'unidades'} ${freqWord}${name ? ` em “${name}”` : ''}.`;
}

function syncGoalWizardChips() {
    const freq = find('goal-frequency')?.value || 'WEEKLY';
    document.querySelectorAll('[data-goal-freq]').forEach((b) =>
        b.setAttribute('aria-pressed', String(b.dataset.goalFreq === freq)));
    const unit = (find('goal-unit')?.value || '').trim().toLowerCase();
    document.querySelectorAll('[data-goal-unit]').forEach((b) =>
        b.setAttribute('aria-pressed', String(b.dataset.goalUnit !== '__custom__' && b.dataset.goalUnit === unit)));
    const cat = (find('goal-category')?.value || '').trim().toLowerCase();
    document.querySelectorAll('[data-goal-cat]').forEach((b) =>
        b.setAttribute('aria-pressed', String(b.dataset.goalCat.toLowerCase() === cat)));
    updateGoalLivePreview();
}

function resetGoalEditor() {
    editingGoalId = null;
    goalForm.reset();
    find('goal-frequency').value = 'WEEKLY';
    find('goal-start').value = serverToday || '';
    find('goal-form-title').textContent = 'Criar nova meta';
    find('save-goal').textContent = 'Criar meta';
    find('cancel-goal-edit').hidden = true;
    syncGoalWizardChips();
}

function editGoal(goal) {
    editingGoalId = goal.id;
    find('goal-name').value = goal.name;
    find('goal-category').value = goal.category ?? '';
    find('goal-description').value = goal.description ?? '';
    find('goal-target').value = Number(goal.configuredTargetAmount);
    find('goal-unit').value = goal.unit;
    find('goal-frequency').value = goal.frequency;
    find('goal-start').value = goal.startDate;
    find('goal-form-title').textContent = 'Editar meta';
    find('save-goal').textContent = 'Salvar alterações';
    find('cancel-goal-edit').hidden = false;
    syncGoalWizardChips();
    find('goal-name').focus();
}

function resetGoalEntryEditor() {
    editingGoalEntryId = null;
    goalEntryForm.reset();
    find('goal-entry-date').value = serverToday || '';
    find('goal-entry-form-title').textContent = 'Registrar progresso';
    find('save-goal-entry').textContent = 'Salvar registro';
    find('cancel-goal-entry-edit').hidden = true;
}

function closeGoalDetailPanel() {
    detailGoalId = null;
    goalHistory = null;
    goalInsights = null;
    find('goal-insights').replaceChildren();
    resetGoalEntryEditor();
    find('goal-detail-panel').hidden = true;
    goalPeriodsList.replaceChildren();
    goalEntriesList.replaceChildren();
}

async function openGoalDetail(goalId, { focusEntry = false } = {}) {
    detailGoalId = goalId;
    resetGoalEntryEditor();
    await loadGoalHistory(goalId);
    find('goal-detail-panel').hidden = false;
    if (focusEntry && !goalEntryForm.hidden) {
        find('goal-entry-amount').focus();
    } else {
        find('goal-detail-title').focus();
    }
}

async function loadGoalHistory(goalId) {
    [goalHistory, goalInsights] = await Promise.all([
        request(`/api/goals/${goalId}/history`),
        request(insightsPath('GOAL', goalId)),
    ]);
    renderGoalDetail();
}

function renderGoal(goal) {
    const row = find('goal-template').content.firstElementChild.cloneNode(true);
    const period = goal.currentPeriod;
    row.querySelector('h3').textContent = goal.name;

    const freqBadge = row.querySelector('.goal-frequency-badge');
    freqBadge.textContent = GOAL_FREQ_LABELS[goal.frequency] ?? goal.frequency;
    freqBadge.classList.add('badge-pending');

    const statusBadge = row.querySelector('.goal-status-badge');
    statusBadge.textContent = GOAL_STATUS_LABELS[goal.status] ?? goal.status;
    statusBadge.classList.add(GOAL_STATUS_CLASSES[goal.status] ?? 'badge-active');

    const meta = [];
    if (goal.category) meta.push(goal.category);
    meta.push(`Período: ${formatPeriodRange(period.periodStart, period.periodEnd)}`);
    meta.push(`Início: ${formatCompactDate(goal.startDate)}`);
    row.querySelector('.goal-meta').textContent = meta.join(' · ');

    row.querySelector('.goal-progress-text').textContent =
        `${formatDecimal(period.achievedAmount)} / ${formatDecimal(period.targetAmount)} ${goal.unit}`;
    const pctText = Number(period.percentage) > 100
        ? `${formatPercent(period.percentage)} (meta superada)`
        : formatPercent(period.percentage);
    row.querySelector('.goal-progress-percent').textContent = pctText;
    applyProgress(row.querySelector('.progress-track'), row.querySelector('.progress-fill'), period.percentage);

    const scheduled = row.querySelector('.goal-scheduled-target');
    if (goal.nextTargetAmount != null && goal.nextTargetEffectiveFrom) {
        scheduled.textContent =
            `Nova meta de ${formatDecimal(goal.nextTargetAmount)} ${goal.unit} a partir de ${formatCompactDate(goal.nextTargetEffectiveFrom)}.`;
        scheduled.hidden = false;
    } else {
        scheduled.hidden = true;
    }

    const notes = row.querySelector('.task-notes');
    notes.textContent = goal.description ?? '';
    notes.hidden = !goal.description;

    const logBtn = row.querySelector('.goal-log');
    const historyBtn = row.querySelector('.goal-history');
    const editBtn = row.querySelector('.goal-edit');
    const archiveBtn = row.querySelector('.goal-archive');

    logBtn.hidden = goal.status === 'ARCHIVED';
    editBtn.hidden = goal.status === 'ARCHIVED';
    archiveBtn.hidden = goal.status === 'ARCHIVED';

    logBtn.setAttribute('aria-label', `Registrar progresso em ${goal.name}`);
    logBtn.addEventListener('click', () => run(logBtn, () => openGoalDetail(goal.id, { focusEntry: true })));

    historyBtn.setAttribute('aria-label', `Histórico de ${goal.name}`);
    historyBtn.addEventListener('click', () => run(historyBtn, () => openGoalDetail(goal.id)));

    editBtn.setAttribute('aria-label', `Editar ${goal.name}`);
    editBtn.addEventListener('click', () => { if (!busy) editGoal(goal); });

    archiveBtn.setAttribute('aria-label', `Arquivar ${goal.name}`);
    archiveBtn.addEventListener('click', () => {
        if (busy || !window.confirm(`Arquivar “${goal.name}”? Todos os registros e históricos serão preservados.`)) return;
        run(archiveBtn, async () => {
            await request(`/api/goals/${goal.id}/archive`, { method: 'POST' });
            if (editingGoalId === goal.id) resetGoalEditor();
            await loadGoalsData();
            notice('Meta arquivada com histórico preservado.');
        });
    });

    return row;
}

function renderGoals() {
    const active = goals.filter((g) => g.status === 'ACTIVE');
    const archived = goals.filter((g) => g.status === 'ARCHIVED');
    const reached = active.filter((g) => g.currentPeriod.completed).length;
    find('goals-summary').textContent =
        `${plural(active.length, 'ativa', 'ativas')} (${plural(reached, 'atingida', 'atingidas')} no período) · ${plural(archived.length, 'arquivada', 'arquivadas')}`;
    const visible = goals.filter((g) => goalFilter === 'ALL' || g.status === goalFilter);
    goalList.replaceChildren(...visible.map(renderGoal));
    const empty = find('goals-empty');
    empty.hidden = visible.length > 0;
    empty.textContent = goals.length ? 'Nenhuma meta neste filtro.' : 'Cadastre sua primeira meta quantitativa.';
}

function renderGoalDetail() {
    if (!goalHistory) {
        closeGoalDetailPanel();
        return;
    }
    const isArchived = goalHistory.status === 'ARCHIVED';
    find('goal-detail-title').textContent =
        `${goalHistory.goalName} · ${GOAL_FREQ_LABELS[goalHistory.frequency]} (${GOAL_STATUS_LABELS[goalHistory.status]})`;
    find('goal-detail-summary').textContent =
        `Unidade: ${goalHistory.unit} · Início: ${formatCompactDate(goalHistory.startDate)} · ${plural(goalHistory.periods.length, 'período', 'períodos')}`;
    find('goal-entry-unit').textContent = goalHistory.unit;
    find('goal-entry-date').min = goalHistory.startDate;
    find('goal-entry-date').max = goalHistory.today;

    goalEntryForm.hidden = isArchived && editingGoalEntryId === null;

    renderActivityInsights('goal-insights', 'GOAL', goalHistory.goalId, goalInsights, 'período', 'períodos');
    goalPeriodsList.replaceChildren(...goalHistory.periods.map((period) => {
        const row = find('goal-period-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.period-range').textContent = formatPeriodRange(period.periodStart, period.periodEnd);
        const badge = row.querySelector('.period-badge');
        badge.textContent = formatPercent(period.percentage);
        badge.classList.add(period.completed ? 'badge-done' : 'badge-pending');
        applyProgress(row.querySelector('.progress-track'), row.querySelector('.progress-fill'), period.percentage);
        row.querySelector('.period-meta').textContent =
            `${formatDecimal(period.achievedAmount)} / ${formatDecimal(period.targetAmount)} ${goalHistory.unit} · ${plural(period.entryCount, 'registro', 'registros')}`;
        const closed = period.periodEnd < goalHistory.today
            && (!goalHistory.archivedAt || period.periodEnd <= goalHistory.archivedAt);
        reflectionAction(row, 'GOAL', goalHistory.goalId, period.periodStart, goalInsights, closed && !period.completed);
        return row;
    }));
    find('goal-periods-empty').hidden = goalHistory.periods.length > 0;

    goalEntriesList.replaceChildren(...goalHistory.entries.map((entry) => {
        const row = find('goal-entry-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.entry-amount').textContent = `${formatDecimal(entry.amount)} ${goalHistory.unit}`;
        row.querySelector('.entry-date').textContent = formatCompactDate(entry.entryDate);
        const sourceBadge = row.querySelector('.entry-source');
        sourceBadge.textContent = ENTRY_SOURCE_LABELS[entry.source] ?? entry.source;
        sourceBadge.classList.add(entry.source === 'EXERCISE' ? 'badge-active' : 'badge-pending');

        const notes = row.querySelector('.entry-notes');
        notes.textContent = entry.notes ?? '';
        notes.hidden = !entry.notes;

        const editBtn = row.querySelector('.entry-edit');
        const deleteBtn = row.querySelector('.entry-delete');
        const isExercise = entry.source === 'EXERCISE';
        editBtn.hidden = isExercise;
        deleteBtn.hidden = isExercise;

        if (!isExercise) {
            editBtn.setAttribute('aria-label', `Corrigir registro de ${formatCompactDate(entry.entryDate)}`);
            editBtn.addEventListener('click', () => {
                if (busy) return;
                editingGoalEntryId = entry.id;
                goalEntryForm.hidden = false;
                find('goal-entry-date').value = entry.entryDate;
                find('goal-entry-amount').value = Number(entry.amount);
                find('goal-entry-notes').value = entry.notes ?? '';
                find('goal-entry-form-title').textContent = 'Corrigir registro de progresso';
                find('save-goal-entry').textContent = 'Salvar correção';
                find('cancel-goal-entry-edit').hidden = false;
                find('goal-entry-amount').focus();
            });
            deleteBtn.setAttribute('aria-label', `Excluir registro de ${formatCompactDate(entry.entryDate)}`);
            deleteBtn.addEventListener('click', () => {
                if (busy || !window.confirm('Excluir este registro de progresso?')) return;
                run(deleteBtn, async () => {
                    await request(`/api/goals/${goalHistory.goalId}/entries/${entry.id}`, { method: 'DELETE' });
                    if (editingGoalEntryId === entry.id) resetGoalEntryEditor();
                    await loadGoalsData();
                    notice('Registro de progresso excluído.');
                });
            });
        }
        return row;
    }));
    find('goal-entries-empty').hidden = goalHistory.entries.length > 0;
}

/* ---------- Hidratação (KR-011) ---------- */

function resetHydrationEntryEditor() {
    editingHydrationEntryId = null;
    hydrationEntryForm.reset();
    find('hydration-entry-date').value = hydrationDate && hydrationDate <= serverToday ? hydrationDate : (serverToday || '');
    find('hydration-entry-form-title').textContent = 'Quantidade personalizada';
    find('save-hydration-entry').textContent = 'Registrar consumo';
    find('cancel-hydration-edit').hidden = true;
}

function renderHydration() {
    if (!hydrationDay) return;
    const isToday = hydrationDay.date === hydrationDay.today;
    const isFuture = hydrationDay.date > hydrationDay.today;
    const suffix = isToday ? ' · Hoje' : isFuture ? ' · Data futura' : ' · Data anterior';
    find('hydration-date-label').textContent = `${formatFullDate(hydrationDay.date)}${suffix}`;
    find('hydration-go-today').hidden = isToday;
    find('hydration-summary').textContent = hydrationDay.targetMl != null
        ? `Meta vigente nesta data: ${formatMl(hydrationDay.targetMl)}`
        : 'Nenhuma meta diária configurada para esta data.';

    const valueEl = find('hydration-progress-value');
    const percentBadge = find('hydration-progress-percent');
    percentBadge.className = 'badge';
    if (hydrationDay.targetMl != null) {
        valueEl.textContent = `${formatMl(hydrationDay.consumedMl)} / ${formatMl(hydrationDay.targetMl)}`;
        percentBadge.textContent = formatPercent(hydrationDay.percentage);
        percentBadge.classList.add(Number(hydrationDay.percentage) >= 100 ? 'badge-done' : 'badge-pending');
        applyProgress(find('hydration-bar'), find('hydration-fill'), hydrationDay.percentage);
        find('hydration-goal-note').textContent = Number(hydrationDay.percentage) > 100
            ? 'Meta diária superada.'
            : `${plural(hydrationDay.entries.length, 'registro', 'registros')} nesta data.`;
    } else {
        valueEl.textContent = formatMl(hydrationDay.consumedMl);
        percentBadge.textContent = 'Sem meta';
        percentBadge.classList.add('badge-archived');
        applyProgress(find('hydration-bar'), find('hydration-fill'), 0);
        find('hydration-goal-note').textContent =
            'Configure sua meta diária no painel ao lado para acompanhar o percentual.';
    }

    find('hydration-quick-group').hidden = isFuture;
    hydrationEntryForm.hidden = isFuture && editingHydrationEntryId === null;

    if (hydrationDay.configuredTargetMl != null && document.activeElement !== find('hydration-target-ml')) {
        find('hydration-target-ml').value = hydrationDay.configuredTargetMl;
    }
    const scheduledNote = find('hydration-scheduled-note');
    if (hydrationDay.scheduledTargetMl != null && hydrationDay.scheduledEffectiveFrom) {
        scheduledNote.textContent =
            `Nova meta de ${formatMl(hydrationDay.scheduledTargetMl)} válida a partir de ${formatCompactDate(hydrationDay.scheduledEffectiveFrom)}.`;
        scheduledNote.hidden = false;
    } else {
        scheduledNote.hidden = true;
    }

    hydrationEntriesList.replaceChildren(...hydrationDay.entries.map((entry) => {
        const row = find('hydration-entry-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.hydration-amount').textContent = formatMl(entry.amountMl);
        row.querySelector('.hydration-time').textContent = `Registrado às ${formatTime(entry.recordedAt)}`;

        const editBtn = row.querySelector('.hydration-edit');
        editBtn.setAttribute('aria-label', `Editar registro de ${formatMl(entry.amountMl)}`);
        editBtn.addEventListener('click', () => {
            if (busy) return;
            editingHydrationEntryId = entry.id;
            hydrationEntryForm.hidden = false;
            find('hydration-entry-date').value = entry.date;
            find('hydration-entry-amount').value = entry.amountMl;
            find('hydration-entry-form-title').textContent = 'Corrigir registro de água';
            find('save-hydration-entry').textContent = 'Salvar correção';
            find('cancel-hydration-edit').hidden = false;
            find('hydration-entry-amount').focus();
        });

        const deleteBtn = row.querySelector('.hydration-delete');
        deleteBtn.setAttribute('aria-label', `Excluir registro de ${formatMl(entry.amountMl)}`);
        deleteBtn.addEventListener('click', () => {
            if (busy || !window.confirm(`Excluir o registro de ${formatMl(entry.amountMl)}?`)) return;
            run(deleteBtn, async () => {
                await request(`/api/hydration/entries/${entry.id}`, { method: 'DELETE' });
                if (editingHydrationEntryId === entry.id) resetHydrationEntryEditor();
                await loadHydrationData(hydrationDate, { reloadHistory: true });
                if (selectedDate !== hydrationDate) {
                    todayHydration = await request(`/api/hydration?date=${encodeURIComponent(selectedDate)}`);
                    renderTodayHydration();
                }
                notice('Registro de água excluído.');
            });
        });
        return row;
    }));
    find('hydration-entries-empty').hidden = hydrationDay.entries.length > 0;
}

function renderHydrationHistory() {
    renderActivityInsights('hydration-insights', 'HYDRATION', 0, hydrationInsights, 'dia', 'dias');
    hydrationHistoryList.replaceChildren(...hydrationHistory.map((day) => {
        const row = find('hydration-history-template').content.firstElementChild.cloneNode(true);
        row.querySelector('.history-date').textContent = formatShortDate(day.date);
        row.querySelector('.history-ratio').textContent = day.targetMl != null
            ? `${formatMl(day.consumedMl)} / ${formatMl(day.targetMl)} (${formatPercent(day.percentage)})`
            : `${formatMl(day.consumedMl)} · Sem meta`;
        applyProgress(row.querySelector('.progress-track'), row.querySelector('.progress-fill'), day.percentage ?? 0);
        reflectionAction(row, 'HYDRATION', 0, day.date, hydrationInsights,
            day.date < serverToday && day.targetMl != null && day.consumedMl < day.targetMl);
        const openBtn = row.querySelector('.hydration-open-day');
        openBtn.setAttribute('aria-label', `Abrir hidratação de ${formatCompactDate(day.date)}`);
        openBtn.addEventListener('click', () => run(openBtn, async () => {
            resetHydrationEntryEditor();
            await loadHydrationData(day.date);
            find('hydration-title').focus();
        }));
        return row;
    }));
}

function insightsPath(kind, id) {
    return `/api/activity-insights/${kind}/${id}`;
}

function renderActivityInsights(containerId, kind, id, data, singular, pluralName) {
    const container = find(containerId);
    container.replaceChildren();
    if (!data) return;
    const { current, longest } = data.streaks;
    container.append(progressElement('p',
        `Sequência atual: ${plural(current, singular, pluralName)} · Recorde: ${plural(longest, singular, pluralName)}`,
        'panel-meta'));
    if (!data.notes.length) return;

    const archive = progressElement('details');
    archive.append(progressElement('summary', plural(data.notes.length, 'anotação', 'anotações')));
    const list = progressElement('ul', null, 'compact-list');
    const select = find('reflection-reason');
    const labels = new Map([...select.options].map((option) => [option.value, option.textContent]));
    for (const note of data.notes) {
        const row = progressElement('li', null, 'compact-item');
        row.append(progressElement('span', `${formatCompactDate(note.periodStart)} · ${labels.get(note.reason)}`));
        const button = progressElement('button', 'Abrir', 'quiet');
        button.type = 'button';
        button.setAttribute('aria-label', `Abrir anotação de ${formatCompactDate(note.periodStart)}`);
        button.addEventListener('click', () => openReflection(kind, id, note.periodStart, note));
        row.append(button);
        list.append(row);
    }
    archive.append(list);
    container.append(archive);
}

function reflectionAction(row, kind, id, date, data, eligible) {
    const button = row.querySelector('.reflection-action');
    const note = data?.notes.find((entry) => entry.periodStart === date);
    if (!eligible && !note) return;
    button.hidden = false;
    button.textContent = note ? 'Anotação' : 'Anotar motivo';
    button.setAttribute('aria-label', `${button.textContent} em ${formatCompactDate(date)}`);
    button.addEventListener('click', () => openReflection(kind, id, date, note));
}

function openReflection(kind, id, date, note) {
    if (busy) return;
    reflectionContext = { kind, id, date };
    find('reflection-title').textContent = note ? 'Editar anotação' : 'Anotar dificuldade';
    const scopes = { HABIT: 'Hábito', GOAL: 'Início do período da meta', HYDRATION: 'Hidratação' };
    find('reflection-context').textContent = `${scopes[kind]} · ${formatFullDate(date)}`;
    find('reflection-reason').value = note?.reason ?? '';
    find('reflection-details').value = note?.details ?? '';
    find('reflection-error').hidden = true;
    find('reflection-delete').hidden = !note;
    find('reflection-dialog').showModal();
}

function closeReflection() {
    const dialog = find('reflection-dialog');
    if (dialog.open) dialog.close();
    reflectionContext = null;
    find('reflection-form').reset();
    find('reflection-error').replaceChildren();
    find('reflection-error').hidden = true;
}

async function changeReflection(method, body) {
    const { kind, id, date } = reflectionContext;
    const path = insightsPath(kind, id);
    find('reflection-error').hidden = true;
    try {
        await request(`${path}/notes/${date}`, { method, body });
    } catch (error) {
        if (error.status === 401) throw error;
        find('reflection-error').textContent = error instanceof ApiError
            ? error.message : 'Não foi possível salvar a alteração.';
        find('reflection-error').hidden = false;
        return;
    }
    closeReflection();
    const data = await request(path);
    if (kind === 'HABIT') {
        habitInsights = data;
        renderHistory();
    } else if (kind === 'GOAL') {
        goalInsights = data;
        renderGoalDetail();
    } else {
        hydrationInsights = data;
        renderHydrationHistory();
    }
    notice(method === 'DELETE' ? 'Anotação excluída.' : 'Anotação salva.');
}

/* ---------- Exercícios Físicos (KR-011) ---------- */

let editingWorkoutPlanId = null;

function resetExerciseEditor() {
    editingExerciseId = null;
    editingWorkoutPlanId = null;
    editingExerciseLinkedIds = [];
    exerciseForm.reset();
    find('exercise-date').value = serverToday || '';
    if (find('exercise-duration')) find('exercise-duration').value = '45';
    if (find('exercise-frequency')) find('exercise-frequency').value = 'ONCE';
    if (find('exercise-show-routine')) find('exercise-show-routine').checked = true;
    if (find('exercise-weekdays-group')) find('exercise-weekdays-group').hidden = true;
    document.querySelectorAll('[data-ex-freq]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exFreq === 'ONCE')));
    document.querySelectorAll('[data-ex-time-mode]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exTimeMode === 'fixed')));
    document.querySelectorAll('[data-ex-type]').forEach((b) => b.setAttribute('aria-pressed', 'false'));
    if (find('exercise-fixed-fields')) find('exercise-fixed-fields').hidden = false;
    if (find('exercise-window-fields')) find('exercise-window-fields').hidden = true;
    if (find('exercise-window-badge')) find('exercise-window-badge').textContent = '';
    find('exercise-form-title').textContent = 'Novo treino / exercício';
    find('save-exercise').textContent = 'Salvar treino';
    find('cancel-exercise-edit').hidden = true;
    renderExerciseGoalOptions();
}

function editExercise(exercise) {
    editingExerciseId = exercise.id;
    editingExerciseLinkedIds = (exercise.linkedGoals ?? []).map((item) => item.goalId);
    find('exercise-type').value = exercise.exerciseType;
    find('exercise-category').value = exercise.category ?? '';
    find('exercise-date').value = exercise.exerciseDate;
    find('exercise-duration').value = exercise.durationMinutes;
    find('exercise-notes').value = exercise.notes ?? '';
    find('exercise-form-title').textContent = 'Editar exercício';
    find('save-exercise').textContent = 'Salvar alterações';
    find('cancel-exercise-edit').hidden = false;
    renderExerciseGoalOptions(editingExerciseLinkedIds);
    find('exercise-type').focus();
}

function renderExerciseGoalOptions(selectedIds = null) {
    const container = find('exercise-goals-options');
    const checkedIds = selectedIds
        ? new Set(selectedIds)
        : new Set([...container.querySelectorAll('input[name="exercise-goal-link"]:checked')].map((el) => Number(el.value)));

    const compatible = goals.filter((goal) =>
        goal.exerciseCompatibility && goal.exerciseCompatibility !== 'NONE'
        && (goal.status === 'ACTIVE' || checkedIds.has(goal.id)));

    container.replaceChildren(...compatible.map((goal) => {
        const label = document.createElement('label');
        label.className = 'goal-link-option';
        const checkbox = document.createElement('input');
        checkbox.type = 'checkbox';
        checkbox.name = 'exercise-goal-link';
        checkbox.value = String(goal.id);
        checkbox.checked = checkedIds.has(goal.id);
        const text = document.createElement('span');
        const suffix = goal.status === 'ARCHIVED' ? ' · Arquivada' : '';
        text.textContent = `${goal.name} (${goal.unit}, ${GOAL_FREQ_LABELS[goal.frequency]}${suffix})`;
        label.append(checkbox, text);
        return label;
    }));
    find('exercise-goals-empty').hidden = compatible.length > 0;
}

function renderExercise(exercise) {
    const row = find('exercise-template').content.firstElementChild.cloneNode(true);
    row.querySelector('h3').textContent = exercise.exerciseType;
    row.querySelector('.exercise-duration-badge').textContent = `${exercise.durationMinutes} min`;

    const meta = [formatShortDate(exercise.exerciseDate)];
    if (exercise.category) meta.push(exercise.category);
    row.querySelector('.exercise-meta').textContent = meta.join(' · ');

    const notes = row.querySelector('.task-notes');
    notes.textContent = exercise.notes ?? '';
    notes.hidden = !exercise.notes;

    const linkedRow = row.querySelector('.linked-goals-row');
    const linked = exercise.linkedGoals ?? [];
    if (linked.length > 0) {
        linkedRow.replaceChildren(...linked.map((link) => {
            const chip = document.createElement('span');
            chip.className = 'badge badge-done';
            chip.textContent = `Meta: ${link.goalName} (+${formatDecimal(link.contributedAmount)} ${link.unit})`;
            return chip;
        }));
        linkedRow.hidden = false;
    } else {
        linkedRow.hidden = true;
    }

    const editBtn = row.querySelector('.exercise-edit');
    editBtn.setAttribute('aria-label', `Editar ${exercise.exerciseType}`);
    editBtn.addEventListener('click', () => { if (!busy) editExercise(exercise); });

    const deleteBtn = row.querySelector('.exercise-delete');
    deleteBtn.setAttribute('aria-label', `Excluir ${exercise.exerciseType}`);
    deleteBtn.addEventListener('click', () => {
        if (busy || !window.confirm(`Excluir “${exercise.exerciseType}”? O progresso vinculado em metas será atualizado automaticamente.`)) return;
        run(deleteBtn, async () => {
            await request(`/api/exercises/${exercise.id}`, { method: 'DELETE' });
            if (editingExerciseId === exercise.id) resetExerciseEditor();
            await Promise.all([loadExercisesData(), loadGoalsData()]);
            notice('Exercício excluído e metas vinculadas atualizadas.');
        });
    });

    return row;
}

function renderExercises() {
    const totalMinutes = exercises.reduce((acc, item) => acc + item.durationMinutes, 0);
    find('exercises-summary').textContent = exercises.length
        ? `${plural(exercises.length, 'exercício registrado', 'exercícios registrados')} · ${totalMinutes} min no total`
        : 'Registre suas atividades físicas e vincule opcionalmente às suas metas.';
    exerciseList.replaceChildren(...exercises.map(renderExercise));
    const empty = find('exercises-empty');
    empty.hidden = exercises.length > 0;
    empty.textContent = find('exercise-filter-from').value || find('exercise-filter-to').value
        ? 'Nenhum exercício encontrado neste período.'
        : 'Registre seu primeiro exercício físico.';
}

/* ---------- Eventos ---------- */

authModeButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    notice();
    setAuthMode(button.dataset.authMode);
}));

find('go-register')?.addEventListener('click', () => {
    if (busy) return;
    notice();
    const current = find('login-username').value.trim();
    setAuthMode('register', { email: current.includes('@') ? current : '' });
});

find('go-verify')?.addEventListener('click', () => {
    if (busy) return;
    notice();
    const current = find('login-username').value.trim();
    setAuthMode('verify', { email: current.includes('@') ? current : '' });
});

find('register-to-login')?.addEventListener('click', () => {
    if (busy) return;
    notice();
    setAuthMode('login', { email: find('register-email').value.trim() });
});

find('verify-to-login')?.addEventListener('click', () => {
    if (busy) return;
    notice();
    setAuthMode('login', { email: find('verify-email').value.trim() });
});

loginForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        await request('/api/auth/login', {
            method: 'POST', body: new URLSearchParams(new FormData(loginForm)),
        });
        csrf = undefined;
        await showApp(await request('/api/auth/session'));
        notice();
        (find('my-routine-title') ?? find('today-title')).focus();
    }, { login: true }).finally(() => { find('login-password').value = ''; });
});

registerForm?.addEventListener('submit', (event) => {
    event.preventDefault();
    if (busy) return;
    const email = find('register-email').value.trim();
    const password = find('register-password').value;
    const confirmPassword = find('register-password-confirm').value;
    if (password !== confirmPassword) {
        notice('A confirmação da senha não confere.', true);
        find('register-password-confirm').focus();
        return;
    }
    if ([...password].length < 8 || new TextEncoder().encode(password).length > 72
            || !/\p{Lu}/u.test(password) || !/[^\p{L}\p{N}\s]/u.test(password)) {
        notice('A senha deve ter pelo menos 8 caracteres (até 72 bytes), com letra maiúscula e símbolo.', true);
        find('register-password').focus();
        return;
    }
    run(event.submitter, async () => {
        const result = await request('/api/auth/register', {
            method: 'POST', body: { email, password },
        });
        registerForm.reset();
        setAuthMode('verify', { email: result.email });
        notice('Conta criada. Informe o código de 6 dígitos enviado ao seu e-mail.');
    }).finally(() => {
        find('register-password').value = '';
        find('register-password-confirm').value = '';
    });
});

verifyForm?.addEventListener('submit', (event) => {
    event.preventDefault();
    if (busy) return;
    const email = find('verify-email').value.trim();
    const code = find('verify-code').value.trim();
    run(event.submitter, async () => {
        await request('/api/auth/verify-email', {
            method: 'POST', body: { email, code },
        });
        verifyForm.reset();
        setAuthMode('login', { email });
        notice('E-mail confirmado com sucesso. Entre com sua senha.');
    });
});

find('resend-code')?.addEventListener('click', () => {
    if (busy) return;
    const emailInput = find('verify-email');
    if (!emailInput.reportValidity()) return;
    run(find('resend-code'), async () => {
        await request('/api/auth/resend-verification', {
            method: 'POST', body: { email: emailInput.value.trim() },
        });
        notice('Se houver cadastro pendente fora do intervalo de 60 segundos, um novo código foi enviado.');
        find('verify-code').focus();
    });
});

find('go-forgot')?.addEventListener('click', () => {
    setAuthMode('forgot', { email: find('login-username').value.includes('@') ? find('login-username').value.trim() : '' });
});
find('forgot-to-login')?.addEventListener('click', () => setAuthMode('login'));

find('forgot-send-code')?.addEventListener('click', () => {
    if (busy) return;
    const emailInput = find('forgot-email');
    if (!emailInput.reportValidity()) return;
    run(find('forgot-send-code'), async () => {
        await request('/api/auth/forgot-password', {
            method: 'POST', body: { email: emailInput.value.trim() },
        });
        notice('Se o e-mail estiver cadastrado e confirmado, enviamos um código de 6 dígitos.');
        find('forgot-code').focus();
    });
});

forgotForm?.addEventListener('submit', (event) => {
    event.preventDefault();
    if (busy) return;
    const email = find('forgot-email').value.trim();
    const code = find('forgot-code').value.trim();
    const newPassword = find('forgot-password').value;
    const confirm = find('forgot-password-confirm').value;
    if (newPassword !== confirm) {
        notice('As senhas informadas não coincidem.', true);
        find('forgot-password-confirm').focus();
        return;
    }
    run(find('forgot-submit'), async () => {
        await request('/api/auth/reset-password', {
            method: 'POST', body: { email, code, newPassword },
        });
        forgotForm.reset();
        setAuthMode('login', { email });
        notice('Senha redefinida com sucesso! Agora você já pode entrar.');
    });
});

find('reflection-form').addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, () => changeReflection('PUT', {
        reason: find('reflection-reason').value,
        details: find('reflection-details').value,
    }));
});
find('reflection-delete').addEventListener('click', () => {
    if (!busy && window.confirm('Excluir esta anotação?')) {
        run(find('reflection-delete'), () => changeReflection('DELETE'));
    }
});
find('reflection-close').addEventListener('click', () => { if (!busy) closeReflection(); });
find('reflection-dialog').addEventListener('cancel', (event) => {
    event.preventDefault();
    if (!busy) closeReflection();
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
    run(null, () => openView(button.dataset.view));
}));

find('day-extras').addEventListener('toggle', () => {
    if (find('day-extras').open && !busy) run(null, loadDayExtras);
});
find('day-extras').querySelector('summary').addEventListener('click', (event) => {
    if (busy) event.preventDefault();
});

find('progress-period').addEventListener('change', syncProgressFilter);
find('progress-filter').addEventListener('submit', (event) => {
    event.preventDefault();
    run(find('progress-submit'), loadProgress);
});

function navigateCalendar(direction) {
    const mode = find('agenda').hidden ? 'day' : calendarMode;
    const date = shiftCalendarDate(mode, selectedCalendarDate(), direction);
    const [earliest, latest] = calendarBounds();
    const target = date < earliest ? earliest : date > latest ? latest : date;
    return find('agenda').hidden ? loadTodayContext(target) : loadCalendarPeriod(mode, target);
}

find('prev-day').addEventListener('click', () => run(null, () => navigateCalendar(-1)));
find('next-day').addEventListener('click', () => run(null, () => navigateCalendar(1)));
find('go-today').addEventListener('click', () => run(null, () => find('agenda').hidden
    ? loadTodayContext('') : loadCalendarPeriod('day', '')));
find('routine-date').addEventListener('change', (event) => {
    const value = event.target.value;
    const valid = event.target.validity.valid;
    event.target.value = selectedCalendarDate();
    if (!value) return;
    if (!valid) return notice('Data fora do período permitido.', true);
    run(event.target, () => find('agenda').hidden ? loadTodayContext(value) : loadCalendarPeriod(calendarMode, value));
});
document.querySelectorAll('[data-calendar-mode]').forEach(button => {
    button.addEventListener('click', () => {
        const mode = button.dataset.calendarMode;
        if (mode !== calendarMode) run(button, () => loadCalendarPeriod(mode, selectedCalendarDate()));
    });
});
['calendar-tasks', 'calendar-habits'].forEach(id => find(id).addEventListener('change', () => renderTodayTasks()));
find('go-create-habit').addEventListener('click', () => { if (!busy) run(null, () => openView('habits')); });
find('open-tasks').addEventListener('click', () => { if (!busy) run(null, () => openView('tasks')); });
find('open-goals').addEventListener('click', () => { if (!busy) run(null, () => openView('goals')); });
find('open-hydration').addEventListener('click', () => { if (!busy) run(null, () => openView('hydration')); });
find('open-exercises').addEventListener('click', () => { if (!busy) run(null, () => openView('exercises')); });

todayWaterButtons.forEach((button) => button.addEventListener('click', () => run(button, async () => {
    const amountMl = Number(button.dataset.todayWater);
    const date = todayHydration.date;
    await request('/api/hydration/entries', { method: 'POST', body: { date, amountMl } });
    todayHydration = await request(`/api/hydration?date=${encodeURIComponent(date)}`);
    renderTodayHydration();
    notice(`${formatMl(amountMl)} adicionados.`);
})));

taskForm.addEventListener('submit', (event) => {
    event.preventDefault();
    if (busy) return;
    const recurrence = find('task-recurrence')?.value || 'ONCE';
    const recurrenceWeekdays = recurrence === 'WEEKLY'
        ? [...document.querySelectorAll('input[name="task-weekday"]:checked')].map((b) => Number(b.value))
        : [];
    if (recurrence === 'WEEKLY' && !recurrenceWeekdays.length) {
        notice('Selecione pelo menos um dia da semana para a recorrência.', true);
        return;
    }
    const timeMode = document.querySelector('[data-task-time-mode][aria-pressed="true"]')?.dataset.taskTimeMode || 'fixed';
    let scheduledTime = find('task-time').value || null;
    let durationMinutes = find('task-duration').value ? find('task-duration').valueAsNumber : null;
    if (timeMode === 'window') {
        const start = find('task-window-start').value;
        const end = find('task-window-end').value;
        const calc = calculateIntervalDuration(start, end);
        if (!calc.valid) {
            notice(calc.error, true);
            return;
        }
        scheduledTime = start;
        durationMinutes = calc.durationMinutes;
    }

    const body = {
        title: find('task-title').value.trim(),
        category: find('task-category')?.value.trim() || null,
        notes: find('task-notes').value,
        scheduledDate: find('task-date').value || (recurrence !== 'ONCE' ? serverToday : null),
        scheduledTime,
        durationMinutes,
        recurrenceFrequency: recurrence,
        recurrenceWeekdays,
    };
    const id = editingTaskId;
    const existing = tasks.find(item => item.id === id);
    const isNew = id === null;
    const persist = (control, observation) => run(control, async () => {
        const task = await request(isNew ? '/api/tasks' : `/api/tasks/${id}`, {
            method: isNew ? 'POST' : 'PUT', body: { ...body, observation, expectedSchedule: existing ? scheduleSnapshot(existing) : null },
        });
        closeActivity();
        if (isNew) {
            tasks.unshift(task);
            setTaskFilter('all');
        } else {
            replaceTask(task);
        }
        const quick = taskDialog.open;
        if (quick && draft.id === task.id) {
            // O editor de Tarefas não deve restaurar os valores anteriores ao salvamento.
            draft.fields = [...taskForm.querySelectorAll('input, textarea')].map(field => field.value);
        }
        if (quick) closeQuickTask();
        else resetTaskEditor();
        renderTasks();
        renderTodayTasks();
        if (typeof renderMyRoutine === 'function') renderMyRoutine();
        refreshSuggestionLists();
        if (quick) find('agenda-title').focus({ preventScroll: true });
        if (!quick) find('task-title').focus();
        else if (calendarMode === 'day' && task.scheduledDate === selectedDate && task.scheduledTime) {
            const hours = find('hours');
            hours.scrollTop = Math.max(0, (timeMinutes(task.scheduledTime) - 30) / 1440 * hours.firstElementChild.offsetHeight);
        }
        notice(isNew ? 'Tarefa adicionada.' : 'Tarefa atualizada.');
    });
    const previous = existing && scheduleSnapshot(existing);
    const next = scheduleSnapshot(body);
    if (previous && JSON.stringify(previous) !== JSON.stringify(next)) {
        confirmScheduleChange({ name: body.title, previous, next, trigger: event.submitter, submit: persist });
    } else persist(event.submitter, null);
});

find('cancel-edit').addEventListener('click', () => {
    if (busy) return;
    if (taskDialog.open) return closeQuickTask();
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
    if (busy) return;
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
    const id = editingHabitId;
    const existing = habits.find(item => item.id === id);
    const isNew = id === null;
    const persist = (control, observation) => run(control, async () => {
        const saved = await request(isNew ? '/api/habits' : `/api/habits/${id}`, {
            method: isNew ? 'POST' : 'PUT', body: { ...body, observation,
                expectedSchedule: existing ? scheduleSnapshot(existing, existing.startDate, true) : null },
        });
        closeActivity();
        if (isNew) {
            habits.push(saved);
            setHabitFilter('ACTIVE');
        } else {
            replaceHabit(saved);
        }
        resetHabitEditor();
        renderHabits();
        refreshSuggestionLists();
        await loadTodayContext(selectedDate);
        if (historyHabitId === saved.id) await loadHistory(saved.id);
        find('habit-name').focus();
        notice(isNew ? 'Hábito cadastrado.' : 'Hábito atualizado.');
    });
    const previous = existing && scheduleSnapshot(existing, existing.startDate, true);
    const next = scheduleSnapshot(body, body.startDate, true);
    if (previous && JSON.stringify(previous) !== JSON.stringify(next)) {
        confirmScheduleChange({ name: body.name, previous, next, trigger: event.submitter,
            scope: 'Configuração da recorrência', submit: persist });
    } else persist(event.submitter, null);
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

/* Metas */

goalFilterButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    setGoalFilter(button.dataset.goalFilter);
    renderGoals();
}));

goalForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const body = {
            name: find('goal-name').value.trim(),
            description: find('goal-description').value,
            category: find('goal-category').value.trim() || null,
            targetAmount: Number(find('goal-target').value),
            unit: find('goal-unit').value.trim(),
            frequency: find('goal-frequency').value,
            startDate: find('goal-start').value,
        };
        const isNew = editingGoalId === null;
        await request(isNew ? '/api/goals' : `/api/goals/${editingGoalId}`, {
            method: isNew ? 'POST' : 'PUT', body,
        });
        if (isNew) setGoalFilter('ACTIVE');
        resetGoalEditor();
        await loadGoalsData();
        find('goal-name').focus();
        notice(isNew ? 'Meta cadastrada.' : 'Meta atualizada.');
    });
});

find('cancel-goal-edit').addEventListener('click', () => {
    if (busy) return;
    resetGoalEditor();
    find('goal-name').focus();
});

find('close-goal-detail').addEventListener('click', () => {
    if (busy) return;
    closeGoalDetailPanel();
});

goalEntryForm.addEventListener('submit', (event) => {
    event.preventDefault();
    if (detailGoalId === null) return;
    run(event.submitter, async () => {
        const body = {
            entryDate: find('goal-entry-date').value,
            amount: Number(find('goal-entry-amount').value),
            notes: find('goal-entry-notes').value,
        };
        const isNew = editingGoalEntryId === null;
        await request(
            isNew ? `/api/goals/${detailGoalId}/entries` : `/api/goals/${detailGoalId}/entries/${editingGoalEntryId}`,
            { method: isNew ? 'POST' : 'PUT', body },
        );
        resetGoalEntryEditor();
        await loadGoalsData();
        notice(isNew ? 'Progresso registrado.' : 'Registro de progresso corrigido.');
    });
});

find('cancel-goal-entry-edit').addEventListener('click', () => {
    if (busy) return;
    resetGoalEntryEditor();
    if (goalHistory?.status === 'ARCHIVED') {
        goalEntryForm.hidden = true;
    }
});

/* Hidratação */

find('hydration-prev-day').addEventListener('click', () => run(find('hydration-prev-day'), () => {
    resetHydrationEntryEditor();
    return loadHydrationData(shiftIsoDate(hydrationDate, -1));
}));
find('hydration-next-day').addEventListener('click', () => run(find('hydration-next-day'), () => {
    resetHydrationEntryEditor();
    return loadHydrationData(shiftIsoDate(hydrationDate, 1));
}));
find('hydration-go-today').addEventListener('click', () => run(find('hydration-go-today'), () => {
    resetHydrationEntryEditor();
    return loadHydrationData(serverToday);
}));
find('hydration-date').addEventListener('change', (event) => {
    const value = event.target.value;
    if (value) {
        resetHydrationEntryEditor();
        run(event.target, () => loadHydrationData(value));
    }
});

hydrationWaterButtons.forEach((button) => button.addEventListener('click', () => run(button, async () => {
    const amountMl = Number(button.dataset.waterMl);
    await request('/api/hydration/entries', { method: 'POST', body: { date: hydrationDate, amountMl } });
    await loadHydrationData(hydrationDate, { reloadHistory: true });
    if (selectedDate !== hydrationDate) {
        todayHydration = await request(`/api/hydration?date=${encodeURIComponent(selectedDate)}`);
        renderTodayHydration();
    }
    notice(`${formatMl(amountMl)} adicionados.`);
})));

hydrationGoalForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const targetMl = find('hydration-target-ml').valueAsNumber;
        await request('/api/hydration/goal', { method: 'PUT', body: { targetMl } });
        await loadHydrationData(hydrationDate, { reloadHistory: true });
        if (selectedDate !== hydrationDate) {
            todayHydration = await request(`/api/hydration?date=${encodeURIComponent(selectedDate)}`);
            renderTodayHydration();
        }
        notice('Meta diária de hidratação salva.');
    });
});

hydrationEntryForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const body = {
            date: find('hydration-entry-date').value,
            amountMl: find('hydration-entry-amount').valueAsNumber,
        };
        const isNew = editingHydrationEntryId === null;
        await request(isNew ? '/api/hydration/entries' : `/api/hydration/entries/${editingHydrationEntryId}`, {
            method: isNew ? 'POST' : 'PUT', body,
        });
        resetHydrationEntryEditor();
        await loadHydrationData(body.date, { reloadHistory: true });
        if (selectedDate !== body.date) {
            todayHydration = await request(`/api/hydration?date=${encodeURIComponent(selectedDate)}`);
            renderTodayHydration();
        }
        notice(isNew ? 'Consumo de água registrado.' : 'Registro de água corrigido.');
    });
});

find('cancel-hydration-edit').addEventListener('click', () => {
    if (busy) return;
    resetHydrationEntryEditor();
});

hydrationHistoryForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(find('hydration-history-submit'), () => loadHydrationHistory());
});

/* Exercícios & Treinos programados */

function renderWorkoutDashboard() {
    const list = find('workout-plan-list');
    const empty = find('workout-plans-empty');
    if (!list || !workoutDashboard) return;
    const { weekSessions, weekMinutes, weeklyStreak, scheduledWeeklySessions, plans } = workoutDashboard;

    find('ex-kpi-sessions').textContent = scheduledWeeklySessions > 0
        ? `${weekSessions} de ${scheduledWeeklySessions}` : String(weekSessions);
    const pct = scheduledWeeklySessions > 0 ? Math.min(100, Math.round(weekSessions * 100 / scheduledWeeklySessions)) : (weekSessions > 0 ? 100 : 0);
    find('ex-kpi-bar').style.width = `${pct}%`;
    find('ex-kpi-sessions-sub').textContent = scheduledWeeklySessions > 0
        ? `Meta semanal: ${plural(scheduledWeeklySessions, 'treino', 'treinos')}` : 'Crie treinos programados ao lado';
    const hrs = Math.floor(weekMinutes / 60);
    const rem = weekMinutes % 60;
    find('ex-kpi-minutes').textContent = hrs > 0 ? `${hrs}h ${rem}min` : `${weekMinutes} min`;
    find('ex-kpi-streak').textContent = `${weeklyStreak} ${weeklyStreak === 1 ? 'semana' : 'semanas'}`;

    if (!plans.length) {
        list.replaceChildren();
        empty.hidden = false;
        return;
    }
    empty.hidden = true;
    list.replaceChildren(...plans.map((plan) => {
        const li = progressElement('li', null, 'task');
        const head = progressElement('div', null, 'item-title-row');
        const left = progressElement('div', null, 'badge-group');
        left.append(progressElement('h3', plan.exerciseType));
        if (plan.category) left.append(progressElement('span', plan.category, 'badge badge-archived'));
        const right = progressElement('div', null, 'badge-group');
        if (plan.showInRoutine) right.append(progressElement('span', 'Na Minha Rotina', 'badge badge-routine'));
        head.append(left, right);

        const freqLabel = plan.frequency === 'DAILY'
            ? 'Todos os dias'
            : plan.frequency === 'WEEKLY'
                ? plan.weekdays.map((d) => WEEKDAY_LABELS[d]).join(', ')
                : `Única · ${formatCompactDate(plan.startDate)}`;
        const timeLabel = plan.scheduledTime ? ` · ${formatRoutineTimeRange(plan.scheduledTime, plan.durationMinutes)}` : '';
        const meta = progressElement('p', `${freqLabel}${timeLabel} (${plan.durationMinutes} min)`, 'task-meta');

        const actions = progressElement('div', null, 'task-actions');
        const doneBtn = progressElement('button', 'Registrar hoje ✓', 'toggle');
        doneBtn.type = 'button';
        doneBtn.addEventListener('click', () => run(doneBtn, async () => {
            await request(`/api/workouts/${plan.id}/complete`, { method: 'POST' });
            await Promise.all([loadExercisesData(), loadGoalsData(), loadTodayContext(selectedDate)]);
            notice(`Treino “${plan.exerciseType}” registrado hoje e sincronizado!`);
        }));
        const editBtn = progressElement('button', 'Editar', 'quiet');
        editBtn.type = 'button';
        editBtn.addEventListener('click', () => editWorkoutPlan(plan));
        const delBtn = progressElement('button', 'Remover', 'delete');
        delBtn.type = 'button';
        delBtn.addEventListener('click', () => {
            if (!window.confirm(`Remover o treino programado “${plan.exerciseType}”? O histórico já registrado será preservado.`)) return;
            run(delBtn, async () => {
                await request(`/api/workouts/${plan.id}`, { method: 'DELETE' });
                await Promise.all([loadExercisesData(), loadTodayContext(selectedDate)]);
                notice('Treino removido da programação.');
            });
        });
        actions.append(doneBtn, editBtn, delBtn);
        li.append(head, meta, actions);
        return li;
    }));
}

function editWorkoutPlan(plan) {
    editingExerciseId = null;
    editingWorkoutPlanId = plan.id;
    editingExerciseLinkedIds = [...(plan.linkedGoalIds ?? [])];
    find('exercise-type').value = plan.exerciseType;
    find('exercise-category').value = plan.category ?? '';
    find('exercise-date').value = plan.startDate;
    find('exercise-duration').value = plan.durationMinutes;
    find('exercise-notes').value = plan.notes ?? '';
    if (find('exercise-show-routine')) find('exercise-show-routine').checked = Boolean(plan.showInRoutine);
    const freq = plan.frequency || 'ONCE';
    if (find('exercise-frequency')) find('exercise-frequency').value = freq;
    document.querySelectorAll('[data-ex-freq]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exFreq === freq)));
    if (find('exercise-weekdays-group')) find('exercise-weekdays-group').hidden = freq !== 'WEEKLY';
    document.querySelectorAll('input[name="exercise-weekday"]').forEach((box) => {
        box.checked = (plan.weekdays ?? []).includes(Number(box.value));
    });
    if (find('exercise-time-fixed')) find('exercise-time-fixed').value = plan.scheduledTime ? plan.scheduledTime.slice(0, 5) : '';
    document.querySelectorAll('[data-ex-time-mode]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exTimeMode === 'fixed')));
    if (find('exercise-fixed-fields')) find('exercise-fixed-fields').hidden = false;
    if (find('exercise-window-fields')) find('exercise-window-fields').hidden = true;
    find('exercise-form-title').textContent = 'Editar treino programado';
    find('save-exercise').textContent = 'Salvar alterações';
    find('cancel-exercise-edit').hidden = false;
    renderExerciseGoalOptions(editingExerciseLinkedIds);
    find('exercise-type').focus();
}

exerciseForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        const linkedGoalIds = [...document.querySelectorAll('input[name="exercise-goal-link"]:checked')]
            .map((box) => Number(box.value));
        const timeMode = document.querySelector('[data-ex-time-mode][aria-pressed="true"]')?.dataset.exTimeMode || 'fixed';
        let scheduledTime = find('exercise-time-fixed')?.value || null;
        let durationMinutes = find('exercise-duration').valueAsNumber;
        if (timeMode === 'window') {
            const start = find('exercise-time-start').value;
            const end = find('exercise-time-end').value;
            const calc = calculateIntervalDuration(start, end);
            if (!calc.valid) {
                notice(calc.error, true);
                return;
            }
            scheduledTime = start;
            durationMinutes = calc.durationMinutes;
        }

        if (editingExerciseId !== null) {
            await request(`/api/exercises/${editingExerciseId}`, {
                method: 'PUT',
                body: {
                    exerciseType: find('exercise-type').value.trim(),
                    category: find('exercise-category').value.trim() || null,
                    exerciseDate: find('exercise-date').value,
                    durationMinutes,
                    notes: find('exercise-notes').value,
                    linkedGoalIds,
                },
            });
            resetExerciseEditor();
            await Promise.all([loadExercisesData(), loadGoalsData()]);
            notice('Exercício atualizado.');
            return;
        }

        const frequency = find('exercise-frequency')?.value || 'ONCE';
        const showInRoutine = Boolean(find('exercise-show-routine')?.checked);
        const weekdays = frequency === 'WEEKLY'
            ? [...document.querySelectorAll('input[name="exercise-weekday"]:checked')].map((b) => Number(b.value))
            : [];
        if (frequency === 'WEEKLY' && !weekdays.length) {
            notice('Selecione pelo menos um dia da semana para o treino.', true);
            return;
        }

        if (editingWorkoutPlanId !== null) {
            await request(`/api/workouts/${editingWorkoutPlanId}`, {
                method: 'PUT',
                body: {
                    exerciseType: find('exercise-type').value.trim(),
                    category: find('exercise-category').value.trim() || null,
                    durationMinutes,
                    scheduledTime,
                    frequency,
                    weekdays,
                    startDate: find('exercise-date').value || serverToday,
                    showInRoutine,
                    linkedGoalIds,
                    notes: find('exercise-notes').value || null,
                },
            });
            resetExerciseEditor();
            await Promise.all([loadExercisesData(), loadGoalsData(), loadTodayContext(selectedDate)]);
            notice('Treino programado atualizado!');
            find('exercise-type').focus();
            return;
        }

        if (frequency !== 'ONCE' || showInRoutine) {
            await request('/api/workouts', {
                method: 'POST',
                body: {
                    exerciseType: find('exercise-type').value.trim(),
                    category: find('exercise-category').value.trim() || null,
                    durationMinutes,
                    scheduledTime,
                    frequency,
                    weekdays,
                    startDate: find('exercise-date').value || serverToday,
                    showInRoutine,
                    linkedGoalIds,
                    notes: find('exercise-notes').value || null,
                },
            });
            resetExerciseEditor();
            await Promise.all([loadExercisesData(), loadGoalsData(), loadTodayContext(selectedDate)]);
            notice(showInRoutine ? 'Treino salvo e adicionado à Minha Rotina!' : 'Treino programado salvo!');
        } else {
            await request('/api/exercises', {
                method: 'POST',
                body: {
                    exerciseType: find('exercise-type').value.trim(),
                    category: find('exercise-category').value.trim() || null,
                    exerciseDate: find('exercise-date').value,
                    durationMinutes,
                    notes: find('exercise-notes').value,
                    linkedGoalIds,
                },
            });
            resetExerciseEditor();
            await Promise.all([loadExercisesData(), loadGoalsData()]);
            notice('Exercício registrado.');
        }
        find('exercise-type').focus();
    });
});

find('cancel-exercise-edit').addEventListener('click', () => {
    if (busy) return;
    resetExerciseEditor();
    find('exercise-type').focus();
});

exerciseFilterForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(find('exercise-filter-submit'), () => loadExercisesData());
});

find('exercise-filter-clear').addEventListener('click', () => run(find('exercise-filter-clear'), () => {
    find('exercise-filter-from').value = '';
    find('exercise-filter-to').value = '';
    return loadExercisesData();
}));

/* ---------- KR-019.1: Minha rotina & Cadastro unificado ---------- */

const ROUTINE_CATEGORY_OPTIONS = [
    'Saúde', 'Bem-estar', 'Higiene', 'Alimentação', 'Exercício',
    'Estudos', 'Trabalho', 'Foco', 'Casa', 'Finanças', 'Lazer', 'Organização',
];

const currentYearDateFormatter = new Intl.DateTimeFormat('pt-BR', {
    weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC',
});

function formatRoutineHeadingDate(iso, referenceIso = serverToday) {
    if (!iso) return '';
    const sameYear = referenceIso && iso.slice(0, 4) === referenceIso.slice(0, 4);
    const formatter = sameYear ? currentYearDateFormatter : fullDateFormatter;
    const text = formatter.format(parseIsoDate(iso));
    return text.charAt(0).toUpperCase() + text.slice(1);
}

function combineRoutineActivities(routineItems = [], allTasks = [], date = selectedDate) {
    const habitEntries = routineItems.map((item) => ({ ...item, _kind: 'habit' }));
    const taskEntries = allTasks
        .filter((task) => task.scheduledDate === date)
        .map((task) => ({ ...task, _kind: 'task' }));
    return [...habitEntries, ...taskEntries].sort((a, b) => {
        const timeA = a.scheduledTime ? a.scheduledTime.slice(0, 5) : '99:99';
        const timeB = b.scheduledTime ? b.scheduledTime.slice(0, 5) : '99:99';
        if (timeA !== timeB) return timeA.localeCompare(timeB);
        const nameA = (a.title ?? a.name ?? '').toLocaleLowerCase('pt-BR');
        const nameB = (b.title ?? b.name ?? '').toLocaleLowerCase('pt-BR');
        if (nameA !== nameB) return nameA.localeCompare(nameB, 'pt-BR');
        if (a._kind !== b._kind) return a._kind === 'habit' ? -1 : 1;
        return (a.habitId ?? a.id ?? 0) - (b.habitId ?? b.id ?? 0);
    });
}

function computeDailyRoutineProgress(activities = []) {
    const eligible = activities.filter((item) => item.state !== 'CANCELLED');
    const total = eligible.length;
    if (total === 0) {
        return {
            hasActivities: false,
            total: 0,
            completed: 0,
            percentage: 0,
            label: '—',
            caption: 'Sem atividades programadas',
        };
    }
    const completed = eligible.filter((item) => item.state === 'DONE').length;
    const exactPct = completed * 100 / total;
    let displayPct = Math.round(exactPct);
    if (completed > 0 && displayPct === 0) displayPct = 1;
    if (completed < total && displayPct === 100) displayPct = 99;
    return {
        hasActivities: true,
        total,
        completed,
        percentage: exactPct,
        label: `${displayPct}%`,
        caption: `${completed} de ${total} ${total === 1 ? 'realizada' : 'realizadas'}`,
    };
}

function calculateIntervalDuration(startTime, endTime) {
    if (!startTime || !endTime) {
        return { valid: false, durationMinutes: null, error: 'Informe os horários de início e fim.' };
    }
    const start = timeMinutes(startTime);
    const end = timeMinutes(endTime);
    if (end <= start) {
        return { valid: false, durationMinutes: null, error: 'O horário final deve ser posterior ao início.' };
    }
    return { valid: true, durationMinutes: end - start, error: '' };
}

function formatRoutineTimeRange(scheduledTime, durationMinutes) {
    if (!scheduledTime) return 'Sem horário';
    const start = scheduledTime.slice(0, 5);
    if (!durationMinutes) return start;
    return `${start} – ${activityEnd({ scheduledTime, durationMinutes })}`;
}

function createSvgIcon(paths) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('aria-hidden', 'true');
    svg.setAttribute('viewBox', '0 0 24 24');
    for (const d of paths) {
        const path = document.createElementNS(ns, 'path');
        path.setAttribute('d', d);
        svg.append(path);
    }
    return svg;
}

function renderMyRoutineHydration() {
    const consumedEl = find('my-routine-water-consumed');
    if (!consumedEl) return;
    const targetEl = find('my-routine-water-target');
    const setGoalBtn = find('my-routine-water-set-goal');
    const bar = find('my-routine-water-bar');
    const fill = find('my-routine-water-fill');
    const pills = [...document.querySelectorAll('[data-routine-water]')];

    if (!todayHydration) {
        consumedEl.textContent = '0 ml';
        targetEl.textContent = '';
        setGoalBtn.hidden = true;
        fill.style.width = '0%';
        bar.setAttribute('aria-valuenow', '0');
        pills.forEach((btn) => { btn.disabled = true; });
        return;
    }

    const isFuture = todayHydration.date > todayHydration.today;
    consumedEl.textContent = formatMl(todayHydration.consumedMl);
    if (todayHydration.targetMl != null) {
        targetEl.textContent = `/ ${formatMl(todayHydration.targetMl)}`;
        targetEl.hidden = false;
        setGoalBtn.hidden = true;
        const pct = Math.max(0, Math.min(100, Number(todayHydration.percentage ?? 0)));
        fill.style.width = `${pct}%`;
        bar.setAttribute('aria-valuenow', String(Math.round(Number(todayHydration.percentage ?? 0))));
        bar.setAttribute('aria-valuetext', `${formatMl(todayHydration.consumedMl)} de ${formatMl(todayHydration.targetMl)}`);
    } else {
        targetEl.textContent = '';
        targetEl.hidden = true;
        setGoalBtn.hidden = false;
        fill.style.width = '0%';
        bar.setAttribute('aria-valuenow', '0');
        bar.setAttribute('aria-valuetext', `${formatMl(todayHydration.consumedMl)}, sem meta configurada`);
    }
    pills.forEach((btn) => {
        btn.disabled = isFuture;
        btn.title = isFuture ? 'Não é possível registrar consumo em data futura' : '';
    });
}

function renderMyRoutine() {
    const listEl = find('my-routine-list');
    if (!listEl || !routine) return;

    const [earliest, latest] = calendarBounds();
    const isToday = selectedDate === serverToday;
    const isFuture = selectedDate > serverToday;

    find('my-routine-date-label').textContent = formatRoutineHeadingDate(selectedDate, serverToday);
    find('my-routine-today').hidden = isToday;
    find('my-routine-prev').disabled = selectedDate <= earliest;
    find('my-routine-next').disabled = selectedDate >= latest;
    const dateInput = find('my-routine-date-input');
    dateInput.min = earliest;
    dateInput.max = latest;
    dateInput.value = selectedDate;

    find('my-routine-list-title').textContent = isToday ? 'Atividades de hoje' : 'Atividades do dia';

    const activities = combineRoutineActivities(routine.items, tasks, selectedDate);
    const progress = computeDailyRoutineProgress(activities);

    find('my-routine-progress-value').textContent = progress.label;
    find('my-routine-progress-caption').textContent = progress.caption;
    const progressTrack = find('my-routine-progress-bar');
    const progressFill = find('my-routine-progress-fill');
    const clampedPct = Math.max(0, Math.min(100, progress.percentage));
    progressFill.style.width = `${clampedPct}%`;
    progressTrack.setAttribute('aria-valuenow', String(Math.round(clampedPct)));
    progressTrack.setAttribute('aria-valuetext', progress.hasActivities
        ? `${progress.label} (${progress.caption})` : progress.caption);

    const emptyEl = find('my-routine-empty');
    if (activities.length === 0) {
        listEl.replaceChildren();
        listEl.hidden = true;
        emptyEl.hidden = false;
        return;
    }

    emptyEl.hidden = true;
    listEl.hidden = false;
    listEl.replaceChildren(...activities.map((item) => renderMyRoutineRow(item, selectedDate, isFuture)));
}

async function transitionRoutineState(item, date, targetState, extra = {}) {
    const currentState = item.state ?? (item.completed ? 'DONE' : 'PENDING');
    if (currentState === targetState && targetState !== 'MISSED') return null;
    if (currentState !== 'PENDING' && targetState !== 'PENDING' && currentState !== targetState) {
        const reopened = await request(activityPath(item, date) + '/state', {
            method: 'PATCH', body: { state: 'PENDING', expectedState: currentState },
        });
        item = { ...item, ...reopened, _kind: item._kind };
    }
    return changeActivity(item, date, targetState, extra);
}

function renderMyRoutineRow(item, date, isFuture) {
    const isHabit = item.habitId != null;
    const name = item.title ?? item.name;
    const state = item.state ?? (item.completed ? 'DONE' : 'PENDING');

    const li = progressElement('li', null, 'my-routine-row');
    li.dataset.state = state;
    li.dataset.kind = isHabit ? 'habit' : 'task';

    const statesBox = progressElement('div', null, 'my-routine-states');

    const checkBtn = progressElement('button', null, 'my-routine-check');
    checkBtn.type = 'button';
    checkBtn.setAttribute('aria-pressed', String(state === 'DONE'));
    checkBtn.setAttribute('aria-label', state === 'DONE' ? `Desmarcar conclusão de ${name}` : `Concluir ${name}`);
    checkBtn.append(createSvgIcon(['M5 12.5 9.5 17 19 7.5']));

    const missBtn = progressElement('button', null, 'my-routine-miss');
    missBtn.type = 'button';
    missBtn.setAttribute('aria-pressed', String(state === 'MISSED'));
    missBtn.setAttribute('aria-label', state === 'MISSED'
        ? `Desmarcar não realização de ${name}` : `Marcar ${name} como não realizada`);
    missBtn.append(createSvgIcon(['M7 7l10 10M17 7 7 17']));

    checkBtn.addEventListener('click', () => run(checkBtn, async () => {
        const nextState = state === 'DONE' ? 'PENDING' : 'DONE';
        const msg = await transitionRoutineState(item, date, nextState);
        if (msg != null) notice();
    }));

    if (isHabit && isFuture && state === 'PENDING') {
        missBtn.disabled = true;
        missBtn.title = 'Não realização só pode ser registrada a partir da data programada';
    } else {
        missBtn.addEventListener('click', () => {
            if (busy) return;
            if (state === 'MISSED') {
                run(missBtn, async () => {
                    await transitionRoutineState(item, date, 'PENDING');
                    notice();
                });
            } else {
                openRoutineMissedModal(item, date, missBtn);
            }
        });
    }
    statesBox.append(checkBtn, missBtn);

    const info = progressElement('div', null, 'my-routine-info');
    const titleLine = progressElement('div', null, 'my-routine-title-line');
    titleLine.append(progressElement('span', name, 'my-routine-name'));
    const isEarlyDone = state === 'DONE' && (item.punctuality === 'EARLY' || item.completedEarly === true);
    if (isEarlyDone) {
        titleLine.append(progressElement('span', 'Concluída antecipadamente', 'badge badge-early'));
    }
    if (!isHabit && item.recurrenceFrequency && item.recurrenceFrequency !== 'ONCE') {
        const recText = item.recurrenceFrequency === 'DAILY'
            ? 'Diária'
            : (item.recurrenceWeekdays ?? []).map((d) => WEEKDAY_LABELS[d]).join(', ');
        if (recText) titleLine.append(progressElement('span', recText, 'badge badge-routine'));
    }
    if (item.category) {
        titleLine.append(progressElement('span', item.category, 'my-routine-category'));
    }

    const meta = progressElement('p', null, 'my-routine-meta');
    meta.append(progressElement('span', formatRoutineTimeRange(item.scheduledTime, item.durationMinutes)));
    if (state === 'CANCELLED') {
        meta.append(progressElement('span', '· Cancelada'));
    }
    if (item.observation) {
        const obsTag = progressElement('span', '· Com observação', 'my-routine-obs-dot');
        obsTag.title = item.observation;
        meta.append(obsTag);
    }

    info.append(titleLine, meta);

    const moreBtn = progressElement('button', null, 'my-routine-more');
    moreBtn.type = 'button';
    moreBtn.setAttribute('aria-haspopup', 'dialog');
    moreBtn.setAttribute('aria-label', `Opções de ${name}`);
    moreBtn.append(createSvgIcon(['M12 5.5v.01M12 12v.01M12 18.5v.01']));
    moreBtn.addEventListener('click', () => openRoutineContextMenu(item, date, moreBtn));

    li.append(statesBox, info, moreBtn);
    return li;
}

const routineActionModal = find('routine-action-modal');
let routineActionReturnFocus = null;

function showRoutineActionModal({ subtitle = '', title, content, trigger }) {
    find('routine-action-subtitle').textContent = subtitle;
    find('routine-action-subtitle').hidden = !subtitle;
    find('routine-action-title').textContent = title;
    find('routine-action-content').replaceChildren(content);
    const err = find('routine-action-error');
    err.textContent = '';
    err.hidden = true;
    routineActionReturnFocus = trigger ?? null;
    if (!routineActionModal.open) routineActionModal.showModal();
}

function closeRoutineActionModal() {
    if (!routineActionModal?.open) return;
    routineActionModal.close();
    find('routine-action-content').replaceChildren();
    find('routine-action-error').hidden = true;
    if (routineActionReturnFocus?.isConnected) {
        routineActionReturnFocus.focus({ preventScroll: true });
    }
    routineActionReturnFocus = null;
}

find('routine-action-close').addEventListener('click', () => { if (!busy) closeRoutineActionModal(); });
routineActionModal.addEventListener('cancel', (event) => {
    event.preventDefault();
    if (!busy) closeRoutineActionModal();
});

function openRoutineMissedModal(item, date, trigger, existingEntry = null) {
    const name = item.title ?? item.name;
    const form = progressElement('form', null, 'activity-form');

    const reasonLabel = progressElement('label', 'Motivo (opcional)');
    const reasonSelect = progressElement('select');
    reasonSelect.id = 'routine-missed-reason';
    reasonSelect.add(new Option('Sem motivo informado', ''));
    for (const [value, label] of Object.entries(MISSED_REASONS)) {
        reasonSelect.add(new Option(label, value));
    }
    reasonSelect.value = existingEntry?.reason ?? '';
    reasonLabel.append(reasonSelect);

    const detailsLabel = progressElement('label', 'Observação (opcional)');
    const detailsInput = progressElement('textarea');
    detailsInput.id = 'routine-missed-details';
    detailsInput.rows = 3;
    detailsInput.maxLength = 500;
    detailsInput.placeholder = 'Se desejar, anote o contexto ou observação';
    detailsInput.value = existingEntry?.details ?? item.observation ?? '';
    detailsLabel.append(detailsInput);

    const actions = progressElement('div', null, 'inline-actions routine-modal-actions');
    const confirmBtn = progressElement('button', 'Confirmar', 'my-routine-add-btn');
    confirmBtn.type = 'submit';
    const cancelBtn = progressElement('button', 'Cancelar', 'quiet');
    cancelBtn.type = 'button';
    cancelBtn.addEventListener('click', () => { if (!busy) closeRoutineActionModal(); });
    actions.append(confirmBtn, cancelBtn);

    form.append(reasonLabel, detailsLabel, actions);
    form.addEventListener('submit', (event) => {
        event.preventDefault();
        run(confirmBtn, async () => {
            await transitionRoutineState(item, date, 'MISSED', {
                reason: reasonSelect.value || null,
                details: detailsInput.value,
            });
            closeRoutineActionModal();
            notice();
        });
    });

    showRoutineActionModal({
        subtitle: 'Não realizada',
        title: name,
        content: form,
        trigger,
    });
    reasonSelect.focus();
}

async function openRoutineObservationModal(item, date, trigger) {
    const name = item.title ?? item.name;
    const isHabit = item.habitId != null;
    if (item.state === 'MISSED') {
        let latestMissed = null;
        await run(trigger, async () => {
            const entries = await request(activityPath(item, date) + '/history');
            latestMissed = entries.find((e) => e.newState === 'MISSED') ?? null;
        });
        openRoutineMissedModal(item, date, trigger, latestMissed);
        return;
    }

    const form = progressElement('form', null, 'activity-form');
    const label = progressElement('label', 'Observação');
    const textarea = progressElement('textarea');
    textarea.id = 'routine-observation-input';
    textarea.rows = 3;
    textarea.maxLength = 500;
    textarea.placeholder = 'Adicione uma observação sobre esta atividade';
    textarea.value = item.observation ?? '';
    label.append(textarea);

    const actions = progressElement('div', null, 'inline-actions routine-modal-actions');
    const saveBtn = progressElement('button', 'Salvar', 'my-routine-add-btn');
    saveBtn.type = 'submit';
    const cancelBtn = progressElement('button', 'Cancelar', 'quiet');
    cancelBtn.type = 'button';
    cancelBtn.addEventListener('click', () => { if (!busy) closeRoutineActionModal(); });
    actions.append(saveBtn, cancelBtn);

    form.append(label, actions);
    form.addEventListener('submit', (event) => {
        event.preventDefault();
        run(saveBtn, async () => {
            const updated = await request(activityPath(item, date) + '/observation', {
                method: 'PATCH',
                body: { observation: textarea.value },
            });
            if (isHabit) {
                await loadTodayContext(selectedDate);
            } else {
                replaceTask(updated);
                renderTasks();
                renderTodayTasks();
                renderMyRoutine();
            }
            closeRoutineActionModal();
            notice('Observação salva.');
        });
    });

    showRoutineActionModal({
        subtitle: item.observation ? 'Editar observação' : 'Adicionar observação',
        title: name,
        content: form,
        trigger,
    });
    textarea.focus();
}

function openRoutineDeleteModal(item, date, trigger) {
    const isHabit = item.habitId != null;
    const name = item.title ?? item.name;
    const form = progressElement('form', null, 'activity-form');

    if (!isHabit) {
        form.append(progressElement('p', `Tem certeza de que deseja excluir “${name}”?`, 'panel-meta'));
        const actions = progressElement('div', null, 'inline-actions routine-modal-actions');
        const deleteBtn = progressElement('button', 'Excluir', 'routine-danger-btn');
        deleteBtn.type = 'submit';
        const cancelBtn = progressElement('button', 'Cancelar', 'quiet');
        cancelBtn.type = 'button';
        cancelBtn.addEventListener('click', () => { if (!busy) closeRoutineActionModal(); });
        actions.append(deleteBtn, cancelBtn);
        form.append(actions);
        form.addEventListener('submit', (event) => {
            event.preventDefault();
            run(deleteBtn, async () => {
                await deleteTask(item);
                closeRoutineActionModal();
                notice('Atividade excluída.');
            });
        });
    } else {
        form.append(progressElement('p', 'Escolha como deseja excluir esta atividade recorrente:', 'panel-meta'));
        const optionsBox = progressElement('div', null, 'routine-delete-options');

        const makeOption = (value, titleText, descText, checked) => {
            const label = progressElement('label', null, 'routine-delete-choice');
            const radio = progressElement('input');
            radio.type = 'radio';
            radio.name = 'routine-delete-scope';
            radio.value = value;
            radio.checked = checked;
            const textWrap = progressElement('span');
            textWrap.append(progressElement('strong', titleText), progressElement('small', descText));
            label.append(radio, textWrap);
            return label;
        };

        optionsBox.append(
            makeOption('ONLY_THIS', 'Somente esta ocorrência',
                `Remove apenas em ${formatCompactDate(date)}, mantendo as demais datas e o histórico.`, true),
            makeOption('THIS_AND_FOLLOWING', 'Esta e as próximas ocorrências',
                `Encerra a repetição a partir de ${formatCompactDate(date)}, preservando os registros anteriores.`, false),
        );

        const actions = progressElement('div', null, 'inline-actions routine-modal-actions');
        const deleteBtn = progressElement('button', 'Excluir', 'routine-danger-btn');
        deleteBtn.type = 'submit';
        const cancelBtn = progressElement('button', 'Cancelar', 'quiet');
        cancelBtn.type = 'button';
        cancelBtn.addEventListener('click', () => { if (!busy) closeRoutineActionModal(); });
        actions.append(deleteBtn, cancelBtn);

        form.append(optionsBox, actions);
        form.addEventListener('submit', (event) => {
            event.preventDefault();
            const chosenScope = form.querySelector('input[name="routine-delete-scope"]:checked')?.value ?? 'ONLY_THIS';
            run(deleteBtn, async () => {
                const origin = item.occurrenceDate ?? date;
                const params = new URLSearchParams({ scope: chosenScope, selectedDate: date });
                await request(`/api/habits/${item.habitId}/occurrences/${origin}?${params}`, { method: 'DELETE' });
                await loadTodayContext(selectedDate);
                if (habits.length) {
                    habits = await request('/api/habits');
                    renderHabits();
                }
                if (historyHabitId === item.habitId) await loadHistory(item.habitId);
                closeRoutineActionModal();
                notice(chosenScope === 'ONLY_THIS' ? 'Ocorrência excluída.' : 'Ocorrência e próximas excluídas.');
            });
        });
    }

    showRoutineActionModal({
        subtitle: 'Confirmar exclusão',
        title: name,
        content: form,
        trigger,
    });
}

function openRoutineContextMenu(item, date, trigger) {
    if (busy) return;
    const isHabit = item.habitId != null;
    const name = item.title ?? item.name;
    const content = document.createDocumentFragment();

    if (item.observation) {
        content.append(progressElement('p', item.observation, 'routine-obs-preview'));
    }

    const actions = progressElement('div', null, 'activity-actions');
    activityAction(actions, item.observation ? 'Editar observação' : 'Adicionar observação', '✎', '', () => {
        closeActivity();
        void openRoutineObservationModal(item, date, trigger);
    });
    if (!isHabit || item.habitStatus !== 'ARCHIVED') {
        activityAction(actions, 'Editar atividade', '⚙', '', () => {
            closeActivity();
            void openUnifiedDialog({ item, date, trigger });
        });
    }
    activityAction(actions, 'Excluir', '×', 'activity-danger', () => {
        closeActivity();
        openRoutineDeleteModal(item, date, trigger);
    });
    content.append(actions);
    showActivity(trigger, formatRoutineTimeRange(item.scheduledTime, item.durationMinutes), name, content);
}

/* ---------- Formulário de Cadastro e Edição Unificado ---------- */

const unifiedDialog = find('unified-dialog');
const unifiedForm = find('unified-form');
const unifiedTimeModes = [...document.querySelectorAll('input[name="unified-time-mode"]')];
const unifiedRecurrenceRadios = [...document.querySelectorAll('input[name="unified-recurrence"]')];
const unifiedWeekdayBoxes = [...document.querySelectorAll('input[name="unified-weekday"]')];
let unifiedContext = null;

function populateUnifiedCategoryOptions(selectedCategory = '') {
    const select = find('unified-category-select');
    const customInput = find('unified-category-custom');
    const options = new Set(ROUTINE_CATEGORY_OPTIONS);
    habits.forEach((h) => { if (h.category) options.add(h.category); });
    tasks.forEach((t) => { if (t.category) options.add(t.category); });
    if (routine?.items) routine.items.forEach((i) => { if (i.category) options.add(i.category); });

    select.replaceChildren(new Option('Sem categoria', ''));
    for (const cat of options) {
        select.add(new Option(cat, cat));
    }
    select.add(new Option('Outra categoria…', '__custom__'));

    const clean = (selectedCategory ?? '').trim();
    if (!clean) {
        select.value = '';
        customInput.value = '';
        customInput.hidden = true;
    } else if (options.has(clean)) {
        select.value = clean;
        customInput.value = '';
        customInput.hidden = true;
    } else {
        select.value = '__custom__';
        customInput.value = clean;
        customInput.hidden = false;
    }
}

function getUnifiedSelectedCategory() {
    const select = find('unified-category-select');
    if (select.value === '__custom__') {
        return find('unified-category-custom').value.trim() || null;
    }
    return select.value.trim() || null;
}

function getUnifiedTimeMode() {
    return unifiedTimeModes.find((r) => r.checked)?.value ?? 'FIXED';
}

function getUnifiedRecurrence() {
    return unifiedRecurrenceRadios.find((r) => r.checked)?.value ?? 'NONE';
}

function syncUnifiedTimeFields() {
    const interval = getUnifiedTimeMode() === 'INTERVAL';
    find('unified-fixed-box').hidden = interval;
    find('unified-interval-box').hidden = !interval;
    const preview = find('unified-duration-preview');
    if (!interval) {
        preview.hidden = true;
        preview.textContent = '';
        return;
    }
    const start = find('unified-time-start').value;
    const end = find('unified-time-end').value;
    if (!start || !end) {
        preview.hidden = true;
        return;
    }
    const result = calculateIntervalDuration(start, end);
    preview.hidden = false;
    preview.textContent = result.valid
        ? `Duração calculada: ${result.durationMinutes} min`
        : result.error;
}

function syncUnifiedRecurrenceFields() {
    const rec = getUnifiedRecurrence();
    find('unified-weekdays-box').hidden = rec !== 'WEEKLY';
    if (rec === 'WEEKLY' && unifiedWeekdayBoxes.every((b) => !b.checked)) {
        const refDate = find('unified-date').value || selectedDate || serverToday;
        if (refDate) {
            const isoWeekday = ((parseIsoDate(refDate).getUTCDay() + 6) % 7) + 1;
            const box = unifiedWeekdayBoxes.find((b) => Number(b.value) === isoWeekday);
            if (box) box.checked = true;
        }
    }
}

function applyTimeValuesToUnified(scheduledTime, durationMinutes) {
    const start = scheduledTime ? scheduledTime.slice(0, 5) : '';
    if (start && durationMinutes != null && durationMinutes > 0) {
        const endMinutes = timeMinutes(start) + durationMinutes;
        if (endMinutes < 1440) {
            unifiedTimeModes.forEach((r) => { r.checked = r.value === 'INTERVAL'; });
            find('unified-time-start').value = start;
            find('unified-time-end').value = plannerTime(endMinutes);
            find('unified-time-fixed').value = start;
            syncUnifiedTimeFields();
            return;
        }
    }
    unifiedTimeModes.forEach((r) => { r.checked = r.value === 'FIXED'; });
    find('unified-time-fixed').value = start;
    find('unified-time-start').value = start || '07:00';
    find('unified-time-end').value = start ? plannerTime(Math.min(1439, timeMinutes(start) + 30)) : '07:30';
    syncUnifiedTimeFields();
}

async function syncUnifiedHabitEditScope() {
    if (!unifiedContext || unifiedContext.mode !== 'edit-habit') return;
    const scope = find('unified-edit-scope').value;
    const { item, date } = unifiedContext;
    const single = scope === 'ONLY_THIS';

    find('unified-identity-fields').hidden = single;
    find('unified-recurrence-box').hidden = single;
    find('unified-date-box').hidden = !single;
    find('unified-date-label').textContent = 'Data da ocorrência';
    find('unified-confirm-all-wrap').hidden = scope !== 'ALL';
    find('unified-confirm-all').required = scope === 'ALL';
    if (scope !== 'ALL') find('unified-confirm-all').checked = false;

    if (single) {
        find('unified-name').required = false;
        find('unified-date').required = true;
        find('unified-date').value = date;
        applyTimeValuesToUnified(item.scheduledTime, item.durationMinutes);
        unifiedContext.seriesConfig = null;
        return;
    }

    find('unified-name').required = true;
    find('unified-date').required = false;
    const effectiveFrom = scope === 'ALL' || date < serverToday ? serverToday : date;
    const config = await request(`/api/habits/${item.habitId}/scheduling?date=${effectiveFrom}`);
    unifiedContext.seriesConfig = config;
    unifiedContext.effectiveFrom = effectiveFrom < config.startDate ? config.startDate : effectiveFrom;

    find('unified-name').value = config.name;
    populateUnifiedCategoryOptions(config.category ?? '');
    find('unified-description').value = config.description ?? '';
    applyTimeValuesToUnified(config.scheduledTime, config.durationMinutes);

    const freq = config.frequency === 'WEEKLY' ? 'WEEKLY' : 'DAILY';
    unifiedRecurrenceRadios.forEach((r) => { r.checked = r.value === freq; });
    const days = new Set(config.weekdays ?? []);
    unifiedWeekdayBoxes.forEach((b) => { b.checked = days.has(Number(b.value)); });
    syncUnifiedRecurrenceFields();
}

async function openUnifiedDialog({ item = null, date = selectedDate || serverToday, trigger = null } = {}) {
    if (busy && item) return;
    unifiedForm.reset();
    const err = find('unified-error');
    err.textContent = '';
    err.hidden = true;
    const [earliest, latest] = calendarBounds();
    const dateField = find('unified-date');
    dateField.min = earliest;
    dateField.max = latest;

    if (!item) {
        unifiedContext = { mode: 'create', date, trigger };
        find('unified-dialog-title').textContent = 'Adicionar atividade';
        find('unified-submit').textContent = 'Adicionar';
        find('unified-edit-scope-box').hidden = true;
        find('unified-identity-fields').hidden = false;
        find('unified-name').required = true;
        find('unified-date-box').hidden = false;
        find('unified-date-label').textContent = 'Data de início';
        dateField.required = true;
        dateField.value = date;
        find('unified-recurrence-box').hidden = false;
        find('unified-rec-none-wrap').hidden = false;
        find('unified-confirm-all-wrap').hidden = true;
        find('unified-confirm-all').required = false;

        populateUnifiedCategoryOptions('');
        unifiedTimeModes.forEach((r) => { r.checked = r.value === 'FIXED'; });
        find('unified-time-fixed').value = '';
        find('unified-time-start').value = '07:00';
        find('unified-time-end').value = '08:00';
        syncUnifiedTimeFields();

        unifiedRecurrenceRadios.forEach((r) => { r.checked = r.value === 'NONE'; });
        unifiedWeekdayBoxes.forEach((b) => { b.checked = false; });
        syncUnifiedRecurrenceFields();

        unifiedDialog.showModal();
        find('unified-name').focus();
        return;
    }

    if (item.habitId == null) {
        unifiedContext = { mode: 'edit-task', item, date, trigger };
        find('unified-dialog-title').textContent = 'Editar atividade';
        find('unified-submit').textContent = 'Salvar alterações';
        find('unified-edit-scope-box').hidden = true;
        find('unified-identity-fields').hidden = false;
        find('unified-name').required = true;
        find('unified-name').value = item.title;
        populateUnifiedCategoryOptions(item.category ?? '');
        find('unified-description').value = item.notes ?? '';
        applyTimeValuesToUnified(item.scheduledTime, item.durationMinutes);

        find('unified-date-box').hidden = false;
        find('unified-date-label').textContent = 'Data';
        dateField.required = Boolean(item.scheduledDate);
        dateField.value = item.scheduledDate ?? '';
        find('unified-recurrence-box').hidden = true;
        find('unified-confirm-all-wrap').hidden = true;
        find('unified-confirm-all').required = false;

        unifiedDialog.showModal();
        find('unified-name').focus();
        return;
    }

    unifiedContext = { mode: 'edit-habit', item, date, trigger, seriesConfig: null, effectiveFrom: date };
    find('unified-dialog-title').textContent = 'Editar atividade recorrente';
    find('unified-submit').textContent = 'Salvar alterações';
    find('unified-edit-scope-box').hidden = false;
    find('unified-rec-none-wrap').hidden = true;
    find('unified-edit-scope').value = 'THIS_AND_FOLLOWING';

    await run(trigger, () => syncUnifiedHabitEditScope());
    unifiedDialog.showModal();
    find('unified-edit-scope').focus();
}

function closeUnifiedDialog() {
    if (!unifiedDialog?.open) return;
    const returnTo = unifiedContext?.trigger;
    unifiedDialog.close();
    unifiedContext = null;
    find('unified-error').hidden = true;
    if (returnTo?.isConnected) returnTo.focus({ preventScroll: true });
}

find('unified-category-select').addEventListener('change', () => {
    const isCustom = find('unified-category-select').value === '__custom__';
    const customInput = find('unified-category-custom');
    customInput.hidden = !isCustom;
    if (isCustom) customInput.focus();
});
unifiedTimeModes.forEach((r) => r.addEventListener('change', syncUnifiedTimeFields));
find('unified-time-start').addEventListener('input', syncUnifiedTimeFields);
find('unified-time-end').addEventListener('input', syncUnifiedTimeFields);
unifiedRecurrenceRadios.forEach((r) => r.addEventListener('change', syncUnifiedRecurrenceFields));
find('unified-edit-scope').addEventListener('change', () => {
    if (!busy) void run(find('unified-edit-scope'), () => syncUnifiedHabitEditScope());
});
find('unified-close').addEventListener('click', () => { if (!busy) closeUnifiedDialog(); });
find('unified-cancel').addEventListener('click', () => { if (!busy) closeUnifiedDialog(); });
unifiedDialog.addEventListener('cancel', (event) => {
    event.preventDefault();
    if (!busy) closeUnifiedDialog();
});

function readUnifiedTiming() {
    if (getUnifiedTimeMode() === 'FIXED') {
        const fixed = find('unified-time-fixed').value;
        return { valid: true, scheduledTime: fixed || null, durationMinutes: null };
    }
    const start = find('unified-time-start').value;
    const end = find('unified-time-end').value;
    const calc = calculateIntervalDuration(start, end);
    if (!calc.valid) return { valid: false, error: calc.error };
    return { valid: true, scheduledTime: start, durationMinutes: calc.durationMinutes };
}

unifiedForm.addEventListener('submit', (event) => {
    event.preventDefault();
    if (busy || !unifiedContext) return;

    const timing = readUnifiedTiming();
    if (!timing.valid) {
        notice(timing.error, true);
        return;
    }

    const { mode } = unifiedContext;
    if (mode === 'create') {
        const name = find('unified-name').value.trim();
        if (!name) {
            notice('Informe o nome da atividade.', true);
            find('unified-name').focus();
            return;
        }
        const category = getUnifiedSelectedCategory();
        const description = find('unified-description').value.trim() || null;
        const startDate = find('unified-date').value;
        const recurrence = getUnifiedRecurrence();

        if (recurrence === 'NONE') {
            run(event.submitter, async () => {
                const created = await request('/api/tasks', {
                    method: 'POST',
                    body: {
                        title: name,
                        category,
                        notes: description,
                        scheduledDate: startDate || null,
                        scheduledTime: timing.scheduledTime,
                        durationMinutes: timing.durationMinutes,
                    },
                });
                tasks.unshift(created);
                renderTasks();
                renderTodayTasks();
                renderMyRoutine();
                refreshSuggestionLists();
                closeUnifiedDialog();
                notice('Atividade adicionada.');
            });
            return;
        }

        const weekdays = recurrence === 'WEEKLY'
            ? unifiedWeekdayBoxes.filter((b) => b.checked).map((b) => Number(b.value))
            : [];
        if (recurrence === 'WEEKLY' && weekdays.length === 0) {
            notice('Escolha ao menos um dia da semana.', true);
            return;
        }
        run(event.submitter, async () => {
            const saved = await request('/api/habits', {
                method: 'POST',
                body: {
                    name,
                    category,
                    description,
                    scheduledTime: timing.scheduledTime,
                    durationMinutes: timing.durationMinutes,
                    startDate,
                    frequency: recurrence,
                    weekdays,
                },
            });
            if (habits.length) {
                habits.push(saved);
                renderHabits();
            }
            refreshSuggestionLists();
            await loadTodayContext(selectedDate);
            closeUnifiedDialog();
            notice('Atividade recorrente adicionada.');
        });
        return;
    }

    if (mode === 'edit-task') {
        const { item } = unifiedContext;
        const name = find('unified-name').value.trim();
        if (!name) {
            notice('Informe o nome da atividade.', true);
            find('unified-name').focus();
            return;
        }
        const category = getUnifiedSelectedCategory();
        const description = find('unified-description').value.trim() || null;
        const nextDate = find('unified-date').value || null;
        run(event.submitter, async () => {
            const updated = await request(`/api/tasks/${item.id}`, {
                method: 'PUT',
                body: {
                    title: name,
                    category,
                    notes: description,
                    scheduledDate: nextDate,
                    scheduledTime: timing.scheduledTime,
                    durationMinutes: timing.durationMinutes,
                    expectedSchedule: scheduleSnapshot(item),
                },
            });
            replaceTask(updated);
            renderTasks();
            renderTodayTasks();
            renderMyRoutine();
            refreshSuggestionLists();
            closeUnifiedDialog();
            notice('Atividade atualizada.');
        });
        return;
    }

    if (mode === 'edit-habit') {
        const { item, date, seriesConfig, effectiveFrom } = unifiedContext;
        const scope = find('unified-edit-scope').value;
        const origin = item.occurrenceDate ?? date;

        if (scope === 'ONLY_THIS') {
            const targetDate = find('unified-date').value;
            const previous = scheduleSnapshot(item, date, false);
            run(event.submitter, async () => {
                await request(`/api/habits/${item.habitId}/occurrences/${origin}/scheduling`, {
                    method: 'PATCH',
                    body: {
                        scope: 'ONLY_THIS',
                        selectedDate: date,
                        effectiveDate: targetDate,
                        scheduledTime: timing.scheduledTime,
                        durationMinutes: timing.durationMinutes,
                        expectedSchedule: previous,
                    },
                });
                await loadTodayContext(selectedDate);
                if (historyHabitId === item.habitId) await loadHistory(item.habitId);
                closeUnifiedDialog();
                notice('Ocorrência atualizada.');
            });
            return;
        }

        const name = find('unified-name').value.trim();
        if (!name) {
            notice('Informe o nome da atividade.', true);
            find('unified-name').focus();
            return;
        }
        const recurrence = getUnifiedRecurrence();
        const frequency = recurrence === 'WEEKLY' ? 'WEEKLY' : 'DAILY';
        const weekdays = frequency === 'WEEKLY'
            ? unifiedWeekdayBoxes.filter((b) => b.checked).map((b) => Number(b.value))
            : [];
        if (frequency === 'WEEKLY' && weekdays.length === 0) {
            notice('Escolha ao menos um dia da semana.', true);
            return;
        }
        if (scope === 'ALL' && !find('unified-confirm-all').checked) {
            notice('Confirme a alteração de todas as ocorrências.', true);
            find('unified-confirm-all').focus();
            return;
        }
        const previous = seriesConfig ? scheduleSnapshot(seriesConfig, effectiveFrom, true) : null;
        run(event.submitter, async () => {
            await request(`/api/habits/${item.habitId}/occurrences/${origin}/scheduling`, {
                method: 'PATCH',
                body: {
                    scope,
                    selectedDate: date,
                    scheduledTime: timing.scheduledTime,
                    durationMinutes: timing.durationMinutes,
                    frequency,
                    weekdays,
                    confirmed: scope === 'ALL' ? find('unified-confirm-all').checked : false,
                    expectedSchedule: previous,
                    name,
                    category: getUnifiedSelectedCategory(),
                    description: find('unified-description').value.trim() || null,
                },
            });
            await loadTodayContext(selectedDate);
            if (habits.length) {
                habits = await request('/api/habits');
                renderHabits();
            }
            refreshSuggestionLists();
            if (historyHabitId === item.habitId) await loadHistory(item.habitId);
            closeUnifiedDialog();
            notice('Atividade recorrente atualizada.');
        });
    }
});

/* Eventos da Minha rotina */
find('my-routine-prev').addEventListener('click', () => {
    if (!busy) run(null, () => loadTodayContext(shiftIsoDate(selectedDate, -1)));
});
find('my-routine-next').addEventListener('click', () => {
    if (!busy) run(null, () => loadTodayContext(shiftIsoDate(selectedDate, 1)));
});
find('my-routine-today').addEventListener('click', () => {
    if (!busy) run(null, () => loadTodayContext(''));
});
find('my-routine-pick').addEventListener('click', () => {
    if (busy) return;
    const input = find('my-routine-date-input');
    if (typeof input.showPicker === 'function') {
        input.showPicker();
    } else {
        input.focus();
        input.click();
    }
});
find('my-routine-date-input').addEventListener('change', (event) => {
    const value = event.target.value;
    const valid = event.target.validity.valid;
    event.target.value = selectedDate;
    if (!value) return;
    if (!valid) {
        notice('Data fora do período permitido.', true);
        return;
    }
    run(null, () => loadTodayContext(value));
});
find('my-routine-add').addEventListener('click', () => {
    void openUnifiedDialog({ date: selectedDate, trigger: find('my-routine-add') });
});
find('my-routine-empty-add').addEventListener('click', () => {
    void openUnifiedDialog({ date: selectedDate, trigger: find('my-routine-empty-add') });
});
find('my-routine-water-set-goal').addEventListener('click', () => {
    if (!busy) run(null, () => openView('hydration'));
});
document.querySelectorAll('[data-routine-water]').forEach((btn) => {
    btn.addEventListener('click', () => run(btn, async () => {
        if (!todayHydration) return;
        const amountMl = Number(btn.dataset.routineWater);
        const date = todayHydration.date;
        await request('/api/hydration/entries', { method: 'POST', body: { date, amountMl } });
        todayHydration = await request(`/api/hydration?date=${encodeURIComponent(date)}`);
        renderTodayHydration();
    }));
});

/* ---------- Heatmap de Consistência (Mensal e Anual) ---------- */

let heatmapMode = 'month';
let heatmapYear = null;
let heatmapMonth = null;
let heatmapRequest = 0;

function ensureHeatmapDate() {
    const ref = serverToday || new Date().toISOString().slice(0, 10);
    if (heatmapYear == null) heatmapYear = Number(ref.slice(0, 4));
    if (heatmapMonth == null) heatmapMonth = Number(ref.slice(5, 7));
}

function setHeatmapMode(mode) {
    heatmapMode = mode;
    document.querySelectorAll('[data-heatmap-mode]').forEach((btn) => {
        btn.setAttribute('aria-pressed', String(btn.dataset.heatmapMode === mode));
    });
}

async function loadHeatmap() {
    const wrap = find('heatmap-grid-wrap');
    if (!wrap) return;
    ensureHeatmapDate();
    const version = ++heatmapRequest;
    const label = find('heatmap-label');
    label.textContent = 'Carregando heatmap…';
    try {
        const params = new URLSearchParams({ mode: heatmapMode, year: String(heatmapYear) });
        if (heatmapMode === 'month') params.set('month', String(heatmapMonth));
        const data = await request(`/api/insights/heatmap?${params.toString()}`);
        if (version !== heatmapRequest) return;
        renderHeatmap(data);
    } catch {
        if (version === heatmapRequest) label.textContent = 'Não foi possível carregar o heatmap.';
    }
}

function renderHeatmap(data) {
    const label = find('heatmap-label');
    const stats = find('heatmap-stats');
    const wrap = find('heatmap-grid-wrap');
    const monthNames = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho',
        'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];
    label.textContent = data.mode === 'year'
        ? `Ano ${data.year}`
        : `${monthNames[(data.month ?? 1) - 1]} de ${data.year}`;

    stats.replaceChildren();
    const statItems = [
        ['Dias ativos: ', String(data.activeDays)],
        ['Realizadas: ', String(data.completedCount)],
        ['Não realizadas: ', String(data.missedCount)],
        ['Dias 100%: ', String(data.perfectDays)],
        ['Maior sequência: ', `${data.longestStreak} ${data.longestStreak === 1 ? 'dia' : 'dias'}`],
    ];
    for (const [k, v] of statItems) {
        const span = progressElement('span', k);
        span.append(progressElement('strong', v));
        stats.append(span);
    }

    const tooltipFor = (day) => {
        const dateStr = formatCompactDate(day.date);
        if (day.future) return `${dateStr} · Data futura`;
        const parts = [`${dateStr}: ${day.completed} de ${day.total} realizadas`];
        if (day.missed > 0) parts.push(`${day.missed} não realizadas`);
        if (day.completionRate != null) parts.push(`(${formatInsightsRate(day.completionRate)})`);
        if (day.mood != null) parts.push(`· Humor ${day.mood}/5`);
        if (day.energy != null) parts.push(`· Energia ${day.energy}/5`);
        return parts.join(' ');
    };

    if (data.mode === 'month') {
        const grid = progressElement('div', null, 'heatmap-month-grid');
        for (const wd of ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom']) {
            grid.append(progressElement('div', wd, 'heatmap-weekday-head'));
        }
        const firstDay = parseIsoDate(data.from);
        const offset = (firstDay.getUTCDay() + 6) % 7;
        for (let i = 0; i < offset; i++) {
            grid.append(progressElement('div', '', 'heatmap-month-cell is-empty'));
        }
        for (const day of data.days) {
            const cell = progressElement('div', String(Number(day.date.slice(8, 10))),
                `heatmap-month-cell${day.future ? ' is-future' : ''}`);
            cell.dataset.level = String(day.level);
            cell.title = tooltipFor(day);
            grid.append(cell);
        }
        wrap.replaceChildren(grid);
    } else {
        const grid = progressElement('div', null, 'heatmap-year-grid');
        const firstDay = parseIsoDate(data.from);
        const offset = (firstDay.getUTCDay() + 6) % 7;
        for (let i = 0; i < offset; i++) {
            const pad = progressElement('div', '', 'heatmap-cell');
            pad.style.visibility = 'hidden';
            grid.append(pad);
        }
        for (const day of data.days) {
            const cell = progressElement('div', '', 'heatmap-cell');
            cell.dataset.level = String(day.level);
            if (day.future) cell.style.opacity = '.3';
            cell.title = tooltipFor(day);
            grid.append(cell);
        }
        wrap.replaceChildren(grid);
    }
}

document.querySelectorAll('[data-heatmap-mode]').forEach((btn) => {
    btn.addEventListener('click', () => {
        setHeatmapMode(btn.dataset.heatmapMode);
        void loadHeatmap();
    });
});
find('heatmap-prev')?.addEventListener('click', () => {
    ensureHeatmapDate();
    if (heatmapMode === 'year') {
        heatmapYear--;
    } else {
        heatmapMonth--;
        if (heatmapMonth < 1) { heatmapMonth = 12; heatmapYear--; }
    }
    void loadHeatmap();
});
find('heatmap-next')?.addEventListener('click', () => {
    ensureHeatmapDate();
    if (heatmapMode === 'year') {
        heatmapYear++;
    } else {
        heatmapMonth++;
        if (heatmapMonth > 12) { heatmapMonth = 1; heatmapYear++; }
    }
    void loadHeatmap();
});
find('heatmap-today')?.addEventListener('click', () => {
    const ref = serverToday || new Date().toISOString().slice(0, 10);
    heatmapYear = Number(ref.slice(0, 4));
    heatmapMonth = Number(ref.slice(5, 7));
    void loadHeatmap();
});

/* ---------- Diário Rápido e Revisão Semanal ---------- */

let journalMood = null;
let journalEnergy = null;
let journalReviewWeekStart = null;

function setJournalTab(tab) {
    document.querySelectorAll('[data-journal-tab]').forEach((btn) => {
        btn.setAttribute('aria-pressed', String(btn.dataset.journalTab === tab));
    });
    find('journal-daily-panel').hidden = tab !== 'daily';
    find('journal-weekly-panel').hidden = tab !== 'weekly';
}

function setScaleValue(scale, value) {
    if (scale === 'mood') journalMood = value;
    else journalEnergy = value;
    document.querySelectorAll(`[data-scale="${scale}"]`).forEach((btn) => {
        btn.setAttribute('aria-pressed', String(Number(btn.dataset.value) === value));
    });
}

async function loadJournalView() {
    const dateInput = find('journal-date');
    if (!dateInput) return;
    dateInput.max = serverToday;
    if (!dateInput.value || dateInput.value > serverToday) dateInput.value = serverToday;
    if (!journalReviewWeekStart) journalReviewWeekStart = weekStart(serverToday);
    await Promise.all([
        loadDailyCheckin(dateInput.value),
        loadRecentCheckins(),
        loadWeeklyReview(journalReviewWeekStart),
        loadRecentReviews(),
    ]);
}

async function loadDailyCheckin(date) {
    const data = await request(`/api/journal/checkins/${encodeURIComponent(date)}`);
    setScaleValue('mood', data.mood ?? null);
    setScaleValue('energy', data.energy ?? null);
    find('journal-note').value = data.note ?? '';
    find('journal-highlights').value = data.highlights ?? '';
    find('journal-adjustments').value = data.adjustments ?? '';
}

async function loadRecentCheckins() {
    const list = find('journal-recent-list');
    const items = await request('/api/journal/checkins');
    if (!items.length) {
        list.replaceChildren(progressElement('li', 'Nenhum check-in registrado nos últimos 30 dias.', 'panel-meta'));
        return;
    }
    list.replaceChildren(...items.map((item) => {
        const li = progressElement('li', null, 'journal-entry-card');
        const head = progressElement('div', null, 'journal-entry-head');
        const dateBtn = progressElement('button', formatCompactDate(item.date), 'quiet');
        dateBtn.type = 'button';
        dateBtn.addEventListener('click', () => run(dateBtn, async () => {
            find('journal-date').value = item.date;
            await loadDailyCheckin(item.date);
        }));
        const badges = progressElement('div', null, 'badge-group');
        if (item.mood != null) badges.append(progressElement('span', `Humor ${item.mood}/5`, 'badge badge-pending'));
        if (item.energy != null) badges.append(progressElement('span', `Energia ${item.energy}/5`, 'badge badge-done'));
        head.append(dateBtn, badges);
        li.append(head);
        if (item.note) li.append(progressElement('p', item.note, 'journal-entry-text'));
        if (item.highlights) li.append(progressElement('p', `Destaques: ${item.highlights}`, 'panel-meta'));
        if (item.adjustments) li.append(progressElement('p', `Ajustes: ${item.adjustments}`, 'panel-meta'));
        return li;
    }));
}

async function loadWeeklyReview(weekDate) {
    const data = await request(`/api/journal/reviews/${encodeURIComponent(weekDate)}`);
    journalReviewWeekStart = data.weekStart;
    find('journal-review-range').textContent = `${formatCompactDate(data.weekStart)} a ${formatCompactDate(data.weekEnd)}`;
    find('journal-wins').value = data.wins ?? '';
    find('journal-obstacles').value = data.obstacles ?? '';
    find('journal-goal-adjustments').value = data.goalAdjustments ?? '';
    const currentStart = weekStart(serverToday);
    find('journal-week-next').disabled = journalReviewWeekStart >= currentStart;
}

async function loadRecentReviews() {
    const list = find('journal-reviews-list');
    const items = await request('/api/journal/reviews');
    if (!items.length) {
        list.replaceChildren(progressElement('li', 'Nenhuma revisão semanal registrada ainda.', 'panel-meta'));
        return;
    }
    list.replaceChildren(...items.map((item) => {
        const li = progressElement('li', null, 'journal-entry-card');
        const btn = progressElement('button',
            `Semana de ${formatCompactDate(item.weekStart)} a ${formatCompactDate(item.weekEnd)}`, 'quiet');
        btn.type = 'button';
        btn.addEventListener('click', () => run(btn, () => loadWeeklyReview(item.weekStart)));
        li.append(btn);
        if (item.wins) li.append(progressElement('p', `Vitórias: ${item.wins}`, 'journal-entry-text'));
        if (item.obstacles) li.append(progressElement('p', `Obstáculos: ${item.obstacles}`, 'panel-meta'));
        if (item.goalAdjustments) li.append(progressElement('p', `Ajustes: ${item.goalAdjustments}`, 'panel-meta'));
        return li;
    }));
}

document.querySelectorAll('[data-journal-tab]').forEach((btn) => {
    btn.addEventListener('click', () => setJournalTab(btn.dataset.journalTab));
});
document.querySelectorAll('[data-scale]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const scale = btn.dataset.scale;
        const val = Number(btn.dataset.value);
        const current = scale === 'mood' ? journalMood : journalEnergy;
        setScaleValue(scale, current === val ? null : val);
    });
});
find('journal-date')?.addEventListener('change', (event) => {
    const value = event.target.value;
    if (value) run(null, () => loadDailyCheckin(value));
});
find('journal-checkin-form')?.addEventListener('submit', (event) => {
    event.preventDefault();
    const date = find('journal-date').value || serverToday;
    run(find('journal-save-btn'), async () => {
        await request(`/api/journal/checkins/${encodeURIComponent(date)}`, {
            method: 'PUT',
            body: {
                mood: journalMood,
                energy: journalEnergy,
                note: find('journal-note').value,
                highlights: find('journal-highlights').value,
                adjustments: find('journal-adjustments').value,
            },
        });
        await loadRecentCheckins();
        notice('Check-in diário salvo.');
    });
});
find('journal-clear-btn')?.addEventListener('click', () => {
    const date = find('journal-date').value || serverToday;
    run(find('journal-clear-btn'), async () => {
        await request(`/api/journal/checkins/${encodeURIComponent(date)}`, { method: 'DELETE' });
        await Promise.all([loadDailyCheckin(date), loadRecentCheckins()]);
        notice('Check-in removido.');
    });
});
find('journal-week-prev')?.addEventListener('click', () => {
    if (!journalReviewWeekStart) journalReviewWeekStart = weekStart(serverToday);
    run(null, () => loadWeeklyReview(shiftIsoDate(journalReviewWeekStart, -7)));
});
find('journal-week-next')?.addEventListener('click', () => {
    if (!journalReviewWeekStart) journalReviewWeekStart = weekStart(serverToday);
    const next = shiftIsoDate(journalReviewWeekStart, 7);
    if (next <= weekStart(serverToday)) run(null, () => loadWeeklyReview(next));
});
find('journal-week-current')?.addEventListener('click', () => {
    run(null, () => loadWeeklyReview(weekStart(serverToday)));
});
find('journal-review-form')?.addEventListener('submit', (event) => {
    event.preventDefault();
    const targetWeek = journalReviewWeekStart || weekStart(serverToday);
    run(find('journal-review-save-btn'), async () => {
        await request(`/api/journal/reviews/${encodeURIComponent(targetWeek)}`, {
            method: 'PUT',
            body: {
                wins: find('journal-wins').value,
                obstacles: find('journal-obstacles').value,
                goalAdjustments: find('journal-goal-adjustments').value,
            },
        });
        await loadRecentReviews();
        notice('Revisão semanal salva.');
    });
});

/* ---------- Interações dos novos formulários (Metas, Tarefas, Exercícios) ---------- */

document.querySelectorAll('[data-goal-unit]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const val = btn.dataset.goalUnit;
        const unitInput = find('goal-unit');
        if (val === '__custom__') {
            unitInput.value = '';
            unitInput.focus();
        } else {
            unitInput.value = val;
        }
        syncGoalWizardChips();
    });
});
document.querySelectorAll('[data-goal-freq]').forEach((btn) => {
    btn.addEventListener('click', () => {
        find('goal-frequency').value = btn.dataset.goalFreq;
        syncGoalWizardChips();
    });
});
document.querySelectorAll('[data-goal-cat]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const catInput = find('goal-category');
        catInput.value = catInput.value.trim().toLowerCase() === btn.dataset.goalCat.toLowerCase() ? '' : btn.dataset.goalCat;
        syncGoalWizardChips();
    });
});
['goal-name', 'goal-target', 'goal-unit', 'goal-category'].forEach((id) => {
    find(id)?.addEventListener('input', syncGoalWizardChips);
});

document.querySelectorAll('[data-task-rec]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const rec = btn.dataset.taskRec;
        find('task-recurrence').value = rec;
        document.querySelectorAll('[data-task-rec]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.taskRec === rec)));
        find('task-weekdays-group').hidden = rec !== 'WEEKLY';
    });
});
document.querySelectorAll('[data-task-time-mode]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const mode = btn.dataset.taskTimeMode;
        document.querySelectorAll('[data-task-time-mode]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.taskTimeMode === mode)));
        find('task-fixed-time-fields').hidden = mode !== 'fixed';
        find('task-window-time-fields').hidden = mode !== 'window';
    });
});
['task-window-start', 'task-window-end'].forEach((id) => {
    find(id)?.addEventListener('input', () => {
        const calc = calculateIntervalDuration(find('task-window-start').value, find('task-window-end').value);
        find('task-window-badge').textContent = calc.valid ? `(${calc.durationMinutes} min)` : '';
    });
});

document.querySelectorAll('[data-ex-type]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const type = btn.dataset.exType;
        document.querySelectorAll('[data-ex-type]').forEach((b) => b.setAttribute('aria-pressed', String(b === btn)));
        if (type) {
            find('exercise-type').value = type;
            if (btn.dataset.exCat) find('exercise-category').value = btn.dataset.exCat;
        } else {
            find('exercise-type').value = '';
            find('exercise-type').focus();
        }
    });
});
document.querySelectorAll('[data-ex-freq]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const freq = btn.dataset.exFreq;
        find('exercise-frequency').value = freq;
        document.querySelectorAll('[data-ex-freq]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exFreq === freq)));
        find('exercise-weekdays-group').hidden = freq !== 'WEEKLY';
    });
});
document.querySelectorAll('[data-ex-time-mode]').forEach((btn) => {
    btn.addEventListener('click', () => {
        const mode = btn.dataset.exTimeMode;
        document.querySelectorAll('[data-ex-time-mode]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.exTimeMode === mode)));
        find('exercise-fixed-fields').hidden = mode !== 'fixed';
        find('exercise-window-fields').hidden = mode !== 'window';
    });
});
['exercise-time-start', 'exercise-time-end'].forEach((id) => {
    find(id)?.addEventListener('input', () => {
        const calc = calculateIntervalDuration(find('exercise-time-start').value, find('exercise-time-end').value);
        find('exercise-window-badge').textContent = calc.valid ? `(${calc.durationMinutes} min)` : '';
    });
});

/* ---------- Módulo de Lembretes e Notificações (inclusive fora da aba) ---------- */

let remindersData = null;
let reminderPreferences = { browserNotifications: true, soundEnabled: true };
let reminderIntervalId = null;
const firedReminderKeys = new Set(JSON.parse(sessionStorage.getItem('kairos_fired_reminders') || '[]'));

function rememberFiredKey(key) {
    firedReminderKeys.add(key);
    try {
        sessionStorage.setItem('kairos_fired_reminders', JSON.stringify([...firedReminderKeys].slice(-100)));
    } catch { /* ignore storage errors */ }
}

function playReminderChime() {
    if (!reminderPreferences.soundEnabled) return;
    try {
        const AudioCtx = window.AudioContext || window.webkitAudioContext;
        if (!AudioCtx) return;
        const ctx = new AudioCtx();
        const now = ctx.currentTime;
        [587.33, 880].forEach((freq, idx) => {
            const osc = ctx.createOscillator();
            const gain = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.value = freq;
            gain.gain.setValueAtTime(0.001, now + idx * 0.14);
            gain.gain.exponentialRampToValueAtTime(0.09, now + idx * 0.14 + 0.03);
            gain.gain.exponentialRampToValueAtTime(0.001, now + idx * 0.14 + 0.25);
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.start(now + idx * 0.14);
            osc.stop(now + idx * 0.14 + 0.26);
        });
    } catch { /* audio blocked until user interaction */ }
}

function showReminderToast({ title, body, tag }) {
    const stack = find('reminder-toast-stack');
    if (!stack) return;
    const toast = progressElement('div', null, 'reminder-toast');
    if (tag) toast.dataset.tag = tag;
    const head = progressElement('div', null, 'reminder-toast-head');
    head.append(progressElement('strong', `🔔 ${title}`));
    const closeBtn = progressElement('button', '×', 'quiet');
    closeBtn.type = 'button';
    closeBtn.setAttribute('aria-label', 'Fechar lembrete');
    closeBtn.style.minHeight = '28px';
    closeBtn.style.padding = '2px 8px';
    closeBtn.addEventListener('click', () => toast.remove());
    head.append(closeBtn);

    const actions = progressElement('div', null, 'inline-actions');
    const goBtn = progressElement('button', 'Ver na Minha Rotina', 'toggle');
    goBtn.type = 'button';
    goBtn.style.minHeight = '32px';
    goBtn.addEventListener('click', () => {
        toast.remove();
        run(null, () => openView('routine'));
    });
    actions.append(goBtn);

    toast.append(head, progressElement('p', body), actions);
    stack.append(toast);
}

function dispatchReminderAlert({ title, body, tag }) {
    playReminderChime();
    showReminderToast({ title, body, tag });
    if (reminderPreferences.browserNotifications && 'Notification' in window && Notification.permission === 'granted') {
        try {
            const notif = new Notification(`KAIROS · ${title}`, {
                body,
                tag: tag || undefined,
                requireInteraction: true,
            });
            notif.onclick = () => {
                window.focus();
                notif.close();
                if (!busy) run(null, () => openView('routine'));
            };
        } catch { /* fallback already shown via toast */ }
    }
}

function updateNotificationPermissionUi() {
    const badge = find('reminder-perm-badge');
    const desc = find('reminder-perm-desc');
    const btn = find('reminder-enable-browser');
    if (!badge || !btn) return;
    if (!('Notification' in window)) {
        badge.textContent = 'Não suportado';
        badge.className = 'badge badge-archived';
        desc.textContent = 'Este navegador não suporta notificações fora da aba. Os alertas continuarão aparecendo dentro do KAIROS.';
        btn.hidden = true;
        return;
    }
    const perm = Notification.permission;
    if (perm === 'granted') {
        badge.textContent = 'Ativadas ✓';
        badge.className = 'badge badge-done';
        desc.textContent = 'Tudo pronto! Os lembretes aparecerão na tela do Windows mesmo se você estiver no YouTube ou em outra aba (basta manter o KAIROS aberto em uma aba).';
        btn.hidden = true;
    } else if (perm === 'denied') {
        badge.textContent = 'Bloqueadas no navegador';
        badge.className = 'badge badge-missed';
        desc.textContent = 'As notificações foram bloqueadas nas configurações do navegador. Clique no ícone ao lado do endereço (127.0.0.1:8080) e permita "Notificações".';
        btn.hidden = true;
    } else {
        badge.textContent = 'Aguardando permissão';
        badge.className = 'badge badge-pending';
        desc.textContent = 'Clique no botão ao lado para permitir que o KAIROS envie alertas na tela mesmo quando você estiver em outra aba.';
        btn.hidden = false;
    }
}

async function pollDueReminders() {
    if (find('login-view') && !find('login-view').hidden) return;
    try {
        const due = await request('/api/reminders/due');
        for (const item of due) {
            if (firedReminderKeys.has(item.triggerKey)) continue;
            rememberFiredKey(item.triggerKey);
            const timeStr = item.scheduledTime ? item.scheduledTime.slice(0, 5) : '';
            const kindLabel = item.kind === 'TASK' ? 'Tarefa' : 'Hábito';
            const remText = item.minutesRemaining <= 0
                ? 'começa agora'
                : item.minutesRemaining === 60
                    ? 'começa em 1 hora'
                    : `começa em ${item.minutesRemaining} min`;
            dispatchReminderAlert({
                title: item.title,
                body: `${kindLabel} às ${timeStr} (${remText}).`,
                tag: item.triggerKey,
            });
        }
    } catch { /* silent background poll */ }
}

function startReminderMonitor() {
    stopReminderMonitor();
    void request('/api/reminders').then((data) => {
        if (data?.preferences) reminderPreferences = data.preferences;
    }).catch(() => {});
    void pollDueReminders();
    reminderIntervalId = window.setInterval(() => {
        void pollDueReminders();
    }, 20_000);
}

function stopReminderMonitor() {
    if (reminderIntervalId !== null) {
        window.clearInterval(reminderIntervalId);
        reminderIntervalId = null;
    }
}

const REMINDER_MINUTES_OPTIONS = [
    [5, '5 min antes'],
    [10, '10 min antes'],
    [60, '1 hora antes'],
];

async function loadRemindersView() {
    updateNotificationPermissionUi();
    remindersData = await request('/api/reminders');
    reminderPreferences = remindersData.preferences;
    if (find('reminder-pref-browser')) find('reminder-pref-browser').checked = Boolean(reminderPreferences.browserNotifications);
    if (find('reminder-pref-sound')) find('reminder-pref-sound').checked = Boolean(reminderPreferences.soundEnabled);
    renderRemindersView();
}

function renderRemindersView() {
    if (!remindersData) return;
    const activeList = find('reminders-active-list');
    const activeEmpty = find('reminders-active-empty');
    const { reminders, eligibleHabits, eligibleTasks } = remindersData;

    if (!reminders.length) {
        activeList.replaceChildren();
        activeEmpty.hidden = false;
    } else {
        activeEmpty.hidden = true;
        activeList.replaceChildren(...reminders.map((r) => {
            const li = progressElement('li', null, 'task');
            const head = progressElement('div', null, 'item-title-row');
            const left = progressElement('div', null, 'badge-group');
            left.append(
                progressElement('h3', r.title),
                progressElement('span', r.kind === 'TASK' ? 'Tarefa' : 'Hábito', 'badge badge-archived')
            );
            const status = progressElement('span', r.enabled ? 'Ativo' : 'Pausado',
                r.enabled ? 'badge badge-done' : 'badge badge-paused');
            head.append(left, status);

            const timeStr = r.scheduledTime ? r.scheduledTime.slice(0, 5) : 'Sem horário';
            const dateStr = r.kind === 'TASK' && r.scheduledDate ? `${formatCompactDate(r.scheduledDate)} · ` : '';
            const meta = progressElement('p', `${dateStr}Horário: ${timeStr}`, 'task-meta');

            const pills = progressElement('div', null, 'reminder-timing-pills');
            for (const [mins, label] of REMINDER_MINUTES_OPTIONS) {
                const btn = progressElement('button', label, 'chip-btn');
                btn.type = 'button';
                btn.setAttribute('aria-pressed', String(r.minutesBefore === mins));
                btn.addEventListener('click', () => run(btn, async () => {
                    await request('/api/reminders', {
                        method: 'PUT',
                        body: { kind: r.kind, targetId: r.targetId, minutesBefore: mins, enabled: r.enabled },
                    });
                    await loadRemindersView();
                    notice(`Lembrete de “${r.title}” ajustado para ${label}.`);
                }));
                pills.append(btn);
            }

            const actions = progressElement('div', null, 'task-actions');
            const toggleBtn = progressElement('button', r.enabled ? 'Pausar' : 'Ativar', 'toggle');
            toggleBtn.type = 'button';
            toggleBtn.addEventListener('click', () => run(toggleBtn, async () => {
                await request('/api/reminders', {
                    method: 'PUT',
                    body: { kind: r.kind, targetId: r.targetId, minutesBefore: r.minutesBefore, enabled: !r.enabled },
                });
                await loadRemindersView();
            }));
            const delBtn = progressElement('button', 'Remover', 'delete');
            delBtn.type = 'button';
            delBtn.addEventListener('click', () => run(delBtn, async () => {
                await request(`/api/reminders/${r.id}`, { method: 'DELETE' });
                await loadRemindersView();
                notice('Lembrete removido.');
            }));
            actions.append(toggleBtn, delBtn);

            li.append(head, meta, pills, actions);
            return li;
        }));
    }

    const renderEligible = (listId, emptyId, items) => {
        const list = find(listId);
        const empty = find(emptyId);
        const unconfigured = items.filter((item) => item.reminderId == null);
        if (!unconfigured.length) {
            list.replaceChildren();
            empty.hidden = false;
            return;
        }
        empty.hidden = true;
        list.replaceChildren(...unconfigured.map((item) => {
            const li = progressElement('li', null, 'compact-item');
            const content = progressElement('div', null, 'compact-content');
            const timeStr = item.scheduledTime ? item.scheduledTime.slice(0, 5) : '';
            const dateStr = item.kind === 'TASK' && item.scheduledDate ? `${formatCompactDate(item.scheduledDate)} · ` : '';
            content.append(
                progressElement('strong', item.title, 'compact-title'),
                progressElement('span', `${dateStr}${timeStr}${item.category ? ` · ${item.category}` : ''}`, 'compact-meta')
            );
            const controls = progressElement('div', null, 'inline-actions');
            const select = document.createElement('select');
            select.style.width = 'auto';
            select.style.marginBottom = '0';
            select.setAttribute('aria-label', `Antecedência para ${item.title}`);
            for (const [mins, label] of REMINDER_MINUTES_OPTIONS) {
                const opt = new Option(label, String(mins));
                if (mins === 10) opt.selected = true;
                select.add(opt);
            }
            const addBtn = progressElement('button', '+ Ativar', 'toggle');
            addBtn.type = 'button';
            addBtn.addEventListener('click', () => run(addBtn, async () => {
                await request('/api/reminders', {
                    method: 'PUT',
                    body: { kind: item.kind, targetId: item.targetId, minutesBefore: Number(select.value), enabled: true },
                });
                await loadRemindersView();
                notice(`Lembrete ativado para “${item.title}”!`);
            }));
            controls.append(select, addBtn);
            li.append(content, controls);
            return li;
        }));
    };

    renderEligible('reminders-habits-list', 'reminders-habits-empty', eligibleHabits);
    renderEligible('reminders-tasks-list', 'reminders-tasks-empty', eligibleTasks);
}

find('reminder-enable-browser')?.addEventListener('click', async () => {
    if (!('Notification' in window)) return;
    await Notification.requestPermission();
    updateNotificationPermissionUi();
    if (Notification.permission === 'granted') {
        notice('Notificações do navegador ativadas! Agora os lembretes aparecerão mesmo fora da aba.');
    }
});

find('reminder-test-btn')?.addEventListener('click', async () => {
    if ('Notification' in window && Notification.permission === 'default') {
        await Notification.requestPermission();
        updateNotificationPermissionUi();
    }
    dispatchReminderAlert({
        title: 'Teste de lembrete do KAIROS',
        body: 'Funcionando! Assim aparecerá o aviso antes das suas tarefas e hábitos (inclusive no YouTube).',
        tag: `kairos-test-${Date.now()}`,
    });
});

async function saveReminderPreferences() {
    const body = {
        browserNotifications: Boolean(find('reminder-pref-browser')?.checked),
        soundEnabled: Boolean(find('reminder-pref-sound')?.checked),
    };
    reminderPreferences = await request('/api/reminders/preferences', { method: 'PUT', body });
    notice('Preferências de lembretes salvas.');
}
find('reminder-pref-browser')?.addEventListener('change', () => run(null, saveReminderPreferences));
find('reminder-pref-sound')?.addEventListener('change', () => run(null, saveReminderPreferences));

try {
    await showApp(await request('/api/auth/session'));
    notice();
} catch (error) {
    showLogin();
    if (error.status === 401) notice();
    else notice('Não foi possível carregar a sessão.', true);
}
