const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { test } = require('node:test');
const vm = require('node:vm');

const source = readFileSync('src/main/resources/static/app.js', 'utf8');

function appFunctions(...names) {
    return names.map(name => {
        const pattern = new RegExp(`^(?:async )?function ${name}\\([^]*?^}`, 'm');
        const match = source.match(pattern);
        assert.ok(match, name);
        return match[0];
    }).join('\n');
}

test('semana civil começa na segunda e termina no domingo ou na data do servidor', () => {
    const context = vm.createContext({ serverToday: '2027-01-04' });
    vm.runInContext(appFunctions('parseIsoDate', 'formatIsoDate', 'shiftIsoDate', 'weekStart', 'exerciseWeek'), context);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-03')), ['2026-12-28', '2027-01-03']);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-04')), ['2027-01-04', '2027-01-04']);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-11')), ['2027-01-11', '2027-01-04']);
});

test('calendário cruza o ano pela segunda-feira e limita o dia em meses mais curtos', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('parseIsoDate', 'formatIsoDate', 'shiftIsoDate', 'weekStart',
        'calendarDates', 'shiftCalendarDate'), context);
    assert.deepEqual(Array.from(context.calendarDates('week', '2027-01-01')), [
        '2026-12-28', '2026-12-29', '2026-12-30', '2026-12-31', '2027-01-01', '2027-01-02', '2027-01-03',
    ]);
    assert.equal(context.calendarDates('month', '2028-02-13').at(-1), '2028-02-29');
    assert.equal(context.shiftCalendarDate('month', '2027-01-31', 1), '2027-02-28');
    assert.equal(context.shiftCalendarDate('month', '2028-03-31', -1), '2028-02-29');
    assert.equal(context.shiftCalendarDate('month', '2026-12-31', 1), '2027-01-31');
    assert.equal(context.shiftCalendarDate('week', '2026-12-31', 1), '2027-01-07');
});

test('agenda renderiza tarefas e rotina antes de carregar a hidratação', async () => {
    const requests = [];
    const tasks = Array.from({ length: 200 }, (_, id) => ({ id }));
    const noOp = () => {};
    const context = vm.createContext({
        request: async path => {
            requests.push(path);
            if (path === '/api/tasks') return tasks;
            if (path === '/api/routine') return { items: [], today: '2027-01-04', date: '2027-01-04' };
            assert.fail(`Consulta antes de abrir o módulo: ${path}`);
        },
        find: () => ({ reset: noOp }),
        header: {},
        compact: {},
        expandMenu: noOp,
        syncProgressFilter: noOp,
        resetHabitEditor: noOp,
        resetGoalEditor: noOp,
        resetGoalEntryEditor: noOp,
        resetHydrationEntryEditor: noOp,
        resetExerciseEditor: noOp,
        setTaskFilter: noOp,
        setHabitFilter: noOp,
        setGoalFilter: noOp,
        setActiveView: noOp,
        renderRoutine: noOp,
        renderTasks: () => { requests.push('tarefas renderizadas'); },
        loadPlannerHydration: async () => { requests.push('hidratação'); },
    });
    vm.runInContext(appFunctions('parseIsoDate', 'formatIsoDate', 'shiftIsoDate', 'showApp'), context);
    await context.showApp({ username: 'agenda.ficticia' });
    assert.deepEqual(requests, ['/api/tasks', '/api/routine', 'tarefas renderizadas', 'hidratação']);
    assert.equal(context.tasks.length, 200);
});

test('intervalos curtos consecutivos mantêm altura e reutilizam a mesma coluna', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('timeMinutes', 'layoutDay'), context);
    const blocks = context.layoutDay([
        { scheduledTime: '06:35', durationMinutes: 25 },
        { scheduledTime: '06:00', durationMinutes: 15 },
        { scheduledTime: '06:15', durationMinutes: 20 },
    ]);
    assert.deepEqual(Array.from(blocks, ({ start, end, lane, columns }) => [start, end, lane, columns]), [
        [360, 375, 0, 1], [375, 395, 0, 1], [395, 420, 0, 1],
    ]);
});

test('sobreposições reais incluem instantes iguais e preservam o horário fora dos quartos de hora', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('timeMinutes', 'layoutDay'), context);
    const blocks = context.layoutDay([
        { scheduledTime: '09:07', durationMinutes: 11 },
        { scheduledTime: '09:13', durationMinutes: 9 },
        { scheduledTime: '09:13' },
        { scheduledTime: '09:22', durationMinutes: 8 },
    ]);
    assert.deepEqual(Array.from(blocks, ({ start, end, lane, columns }) => [start, end, lane, columns]), [
        [547, 558, 0, 3], [553, 562, 1, 3], [553, 553, 2, 3], [562, 570, 0, 1],
    ]);
});

test('atividades perto da meia-noite preservam o início e terminam dentro da grade', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('timeMinutes', 'layoutDay'), context);
    const blocks = context.layoutDay([
        { scheduledTime: '09:30', durationMinutes: 30 },
        { scheduledTime: '10:00', durationMinutes: 60 },
        { scheduledTime: '09:00', durationMinutes: 60 },
        { scheduledTime: '23:59', durationMinutes: 90 },
        { scheduledTime: '23:58' },
        { scheduledTime: null },
    ]);
    assert.deepEqual(Array.from(blocks, ({ start, lane, columns, duration }) => [start, lane, columns, duration]), [
        [540, 0, 2, 60], [570, 1, 2, 30], [600, 0, 1, 60], [1438, 0, 1, 0], [1439, 0, 1, 1],
    ]);
    assert.equal(blocks[4].end, 1440);
});

test('atraso e estados explícitos de tarefas e ocorrências preservam rótulos por tipo', () => {
    const stateLabelsMatch = source.match(/^const STATE_LABELS = [^;]+;/m);
    assert.ok(stateLabelsMatch, 'STATE_LABELS');
    const context = vm.createContext({ serverToday: '2027-01-04' });
    vm.runInContext(`${stateLabelsMatch[0]}\n${appFunctions('plannerState', 'plannerStateLabel')}`, context);
    const state = (item, date) => context.plannerState(item, '12:00', date);
    const label = (habit, value) => context.plannerStateLabel(habit, value);

    assert.equal(state({ habitId: 1, state: 'PENDING', scheduledTime: '09:00' }), 'PENDING');
    assert.equal(state({ habitId: 1, state: 'PENDING', scheduledTime: '09:00' }, '2027-01-04'), 'LATE');
    assert.equal(state({ habitId: 1, state: 'PENDING', scheduledTime: '12:00' }, '2027-01-04'), 'PENDING');
    assert.equal(state({ habitId: 1, state: 'PENDING' }, '2027-01-03'), 'LATE');
    assert.equal(state({ habitId: 1, state: 'MISSED' }, '2027-01-03'), 'MISSED');
    assert.equal(state({ habitId: 1, state: 'CANCELLED' }, '2027-01-03'), 'CANCELLED');
    assert.equal(state({ habitId: 1, state: 'DONE' }, '2027-01-03'), 'DONE');

    assert.equal(state({ scheduledDate: '2027-01-03' }), 'LATE');
    assert.equal(state({ state: 'PENDING', scheduledDate: '2027-01-04', scheduledTime: '11:59:00' }), 'LATE');
    assert.equal(state({ state: 'PENDING', scheduledDate: '2027-01-04', scheduledTime: '12:00:00' }), 'PENDING');
    assert.equal(state({ state: 'PENDING', scheduledDate: '2027-01-04' }), 'PENDING');
    assert.equal(state({ state: 'PENDING', scheduledDate: '2027-01-05', scheduledTime: '01:00' }), 'PENDING');
    assert.equal(state({ state: 'MISSED', scheduledDate: '2027-01-03' }), 'MISSED');
    assert.equal(state({ state: 'CANCELLED', scheduledDate: '2027-01-03' }), 'CANCELLED');
    assert.equal(state({ completed: true, state: 'DONE', scheduledDate: '2027-01-03' }), 'DONE');

    assert.deepEqual(
        ['PENDING', 'LATE', 'DONE', 'MISSED', 'CANCELLED'].map(s => [label(true, s), label(false, s)]),
        [
            ['Pendente', 'Pendente'],
            ['Atrasado', 'Atrasada'],
            ['Realizado', 'Concluída'],
            ['Não realizado', 'Não realizada'],
            ['Cancelado', 'Cancelada'],
        ]
    );
});

test('progresso diário da agenda exclui atividades canceladas do denominador', () => {
    const percentMatch = source.match(/^const percentFormatter = [^;]+;/m);
    assert.ok(percentMatch, 'percentFormatter');
    const agendaCount = { textContent: '' };
    const fill = {
        style: { width: '' },
        classes: new Set(),
        classList: {
            toggle(name, active) {
                if (active) fill.classes.add(name);
                else fill.classes.delete(name);
            },
        },
    };
    const track = {
        firstElementChild: fill,
        attrs: {},
        setAttribute(name, value) {
            track.attrs[name] = value;
        },
    };
    const elements = {
        'calendar-tasks': { checked: true },
        'calendar-habits': { checked: true },
        'agenda-count': agendaCount,
        'planner-progress': track,
    };
    const context = vm.createContext({
        Intl,
        serverToday: '2027-01-04',
        todayRoutine: [
            { habitId: 1, state: 'DONE' },
            { habitId: 2, state: 'MISSED' },
            { habitId: 3, state: 'CANCELLED' },
        ],
        tasks: [
            { id: 10, scheduledDate: '2027-01-04', state: 'DONE', completed: true },
            { id: 11, scheduledDate: '2027-01-04', state: 'CANCELLED', completed: false },
            { id: 12, scheduledDate: '2027-01-05', state: 'DONE', completed: true },
        ],
        find: id => elements[id],
    });
    vm.runInContext(
        `${percentMatch[0]}\n${appFunctions('formatPercent', 'applyProgress', 'filterCalendarItems', 'renderPlannerProgress')}`,
        context
    );
    context.renderPlannerProgress();
    assert.equal(agendaCount.textContent, '2 de 3 atividades concluídas');
    assert.equal(track.attrs['aria-valuenow'], '67');
    assert.equal(track.attrs['aria-valuetext'], '66,7%');

    context.todayRoutine = [{ habitId: 3, state: 'CANCELLED' }];
    context.tasks = [{ id: 11, scheduledDate: '2027-01-04', state: 'CANCELLED', completed: false }];
    context.renderPlannerProgress();
    assert.equal(agendaCount.textContent, 'Nenhuma atividade para hoje');
    assert.equal(fill.style.width, '0%');
    assert.equal(track.attrs['aria-valuenow'], '0');
});

test('resumo da rotina contabiliza não realizados e exclui cancelados da taxa dos programados', () => {
    const percentMatch = source.match(/^const percentFormatter = [^;]+;/m);
    assert.ok(percentMatch, 'percentFormatter');
    const elements = {
        'routine-summary': { textContent: '' },
        'routine-empty': { hidden: false },
        'routine-empty-text': { textContent: '' },
    };
    const context = vm.createContext({
        Intl,
        routine: {
            date: '2027-01-04',
            today: '2027-01-04',
            items: [
                { habitId: 1, scheduled: true, state: 'DONE' },
                { habitId: 2, scheduled: true, state: 'MISSED' },
                { habitId: 3, scheduled: true, state: 'PENDING' },
                { habitId: 4, scheduled: true, state: 'CANCELLED' },
            ],
        },
        routineList: { replaceChildren() {} },
        syncCalendarControls() {},
        renderRoutineItem: item => item,
        renderTodayTasks() {},
        find: id => elements[id],
    });
    vm.runInContext(`${percentMatch[0]}\n${appFunctions('formatPercent', 'plural', 'renderRoutine')}`, context);
    context.renderRoutine();
    assert.equal(
        elements['routine-summary'].textContent,
        '3 programados · 1 realizado · 1 pendente · 1 não realizado · 33,3% dos programados'
    );
});

test('reagendamento encaixa de cinco em cinco minutos e respeita o dia civil', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('snapPlannerMinute', 'plannerTime'), context);
    const snap = context.snapPlannerMinute;
    assert.deepEqual([-20, 0, 542, 543, 1438, 1440, 1500].map(snap),
        [0, 0, 540, 545, 1435, 1435, 1435]);
    assert.equal(context.plannerTime(snap(665)), '11:05');
});

test('alternância da tela inicial sincroniza formulários de login, cadastro e código', () => {
    let focused = '';
    const makeControl = id => ({
        id,
        value: '',
        hidden: false,
        attrs: {},
        setAttribute(k, v) { this.attrs[k] = v; },
        focus() { focused = id; },
    });
    const elements = Object.fromEntries([
        'login-view', 'login-username', 'login-password',
        'register-email', 'register-password',
        'verify-email', 'verify-code',
    ].map(id => [id, makeControl(id)]));
    const authModeButtons = ['login', 'register', 'verify'].map(mode => ({
        dataset: { authMode: mode },
        pressed: '',
        setAttribute(k, v) { if (k === 'aria-pressed') this.pressed = v; },
    }));
    const loginForm = { hidden: false };
    const registerForm = { hidden: true };
    const verifyForm = { hidden: true };
    const context = vm.createContext({
        authModeButtons, loginForm, registerForm, verifyForm,
        find: id => elements[id],
    });
    vm.runInContext(appFunctions('setAuthMode'), context);

    context.setAuthMode('register');
    assert.equal(loginForm.hidden, true);
    assert.equal(registerForm.hidden, false);
    assert.equal(verifyForm.hidden, true);
    assert.deepEqual(authModeButtons.map(b => b.pressed), ['false', 'true', 'false']);
    assert.equal(focused, 'register-email');

    context.setAuthMode('verify', { email: 'ficticio@kairos.test' });
    assert.equal(registerForm.hidden, true);
    assert.equal(verifyForm.hidden, false);
    assert.equal(elements['verify-email'].value, 'ficticio@kairos.test');
    assert.equal(focused, 'verify-code');

    context.setAuthMode('login', { email: 'ficticio@kairos.test' });
    assert.equal(loginForm.hidden, false);
    assert.equal(verifyForm.hidden, true);
    assert.equal(elements['login-username'].value, 'ficticio@kairos.test');
    assert.equal(focused, 'login-password');
});

test('Minha rotina ordena tarefas e hábitos cronologicamente mantendo atividades sem horário acessíveis no final', () => {
    const context = vm.createContext({ selectedDate: '2026-12-23' });
    vm.runInContext(appFunctions('combineRoutineActivities'), context);

    const combined = context.combineRoutineActivities(
        [
            { habitId: 2, name: 'Escovar os dentes', scheduledTime: '07:10:00', state: 'DONE' },
            { habitId: 5, name: 'Leitura livre', scheduledTime: null, state: 'PENDING' },
            { habitId: 1, name: 'Acordar', scheduledTime: '07:00:00', state: 'DONE' },
        ],
        [
            { id: 10, title: 'Revisar código', scheduledDate: '2026-12-23', scheduledTime: '09:30:00', state: 'PENDING' },
            { id: 11, title: 'Organizar mesa', scheduledDate: '2026-12-23', scheduledTime: null, state: 'PENDING' },
            { id: 12, title: 'Outro dia', scheduledDate: '2026-12-24', scheduledTime: '06:00:00', state: 'PENDING' },
        ],
        '2026-12-23',
    );

    assert.deepEqual(
        Array.from(combined, (item) => [item.title ?? item.name, item._kind]),
        [
            ['Acordar', 'habit'],
            ['Escovar os dentes', 'habit'],
            ['Revisar código', 'task'],
            ['Leitura livre', 'habit'],
            ['Organizar mesa', 'task'],
        ],
    );
});

test('progresso da Minha rotina diferencia ausência de atividades de progresso parcial e ignora canceladas', () => {
    const context = vm.createContext({});
    vm.runInContext(appFunctions('computeDailyRoutineProgress'), context);

    const empty = context.computeDailyRoutineProgress([]);
    assert.equal(empty.hasActivities, false);
    assert.equal(empty.label, '—');
    assert.equal(empty.caption, 'Sem atividades programadas');

    const onlyCancelled = context.computeDailyRoutineProgress([{ state: 'CANCELLED' }]);
    assert.equal(onlyCancelled.hasActivities, false);
    assert.equal(onlyCancelled.label, '—');

    const zeroDone = context.computeDailyRoutineProgress([{ state: 'PENDING' }, { state: 'MISSED' }]);
    assert.equal(zeroDone.hasActivities, true);
    assert.equal(zeroDone.label, '0%');
    assert.equal(zeroDone.caption, '0 de 2 realizadas');

    const partial = context.computeDailyRoutineProgress([
        { state: 'DONE' },
        { state: 'DONE' },
        { state: 'PENDING' },
        { state: 'MISSED' },
        { state: 'PENDING' },
        { state: 'CANCELLED' },
    ]);
    assert.equal(partial.hasActivities, true);
    assert.equal(partial.label, '40%');
    assert.equal(partial.caption, '2 de 5 realizadas');
});

test('cadastro unificado calcula duração de intervalos e formata horário fixo, intervalo e data', () => {
    const fullFmtMatch = source.match(/^const fullDateFormatter = [^;]+;/m);
    const curFmtMatch = source.match(/^const currentYearDateFormatter = [^;]+;/m);
    assert.ok(fullFmtMatch && curFmtMatch);
    const context = vm.createContext({ Intl, serverToday: '2026-12-23' });
    vm.runInContext(
        `${fullFmtMatch[0]}\n${curFmtMatch[0]}\n${appFunctions(
            'parseIsoDate', 'timeMinutes', 'activityEnd', 'calculateIntervalDuration',
            'formatRoutineTimeRange', 'formatRoutineHeadingDate',
        )}`,
        context,
    );

    assert.deepEqual(Object.assign({}, context.calculateIntervalDuration('07:00', '08:30')), {
        valid: true, durationMinutes: 90, error: '',
    });
    assert.equal(context.calculateIntervalDuration('08:30', '07:00').valid, false);
    assert.equal(context.calculateIntervalDuration('07:00', '07:00').valid, false);

    assert.equal(context.formatRoutineTimeRange(null, null), 'Sem horário');
    assert.equal(context.formatRoutineTimeRange('07:00:00', null), '07:00');
    assert.equal(context.formatRoutineTimeRange('07:10:00', 50), '07:10 – 08:00');
    assert.equal(context.formatRoutineHeadingDate('2026-12-23', '2026-12-23'), 'Quarta-feira, 23 de dezembro');
});
