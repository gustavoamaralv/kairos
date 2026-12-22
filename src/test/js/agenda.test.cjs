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

test('atraso de tarefa depende da programação e o estado do hábito vem da rotina', () => {
    const context = vm.createContext({ serverToday: '2027-01-04' });
    vm.runInContext(appFunctions('plannerState'), context);
    const state = item => context.plannerState(item, '12:00');
    assert.equal(state({ habitId: 1, state: 'PENDING', scheduledTime: '09:00' }), 'PENDING');
    assert.equal(state({ habitId: 1, state: 'MISSED' }), 'MISSED');
    assert.equal(state({ scheduledDate: '2027-01-03' }), 'LATE');
    assert.equal(state({ scheduledDate: '2027-01-04', scheduledTime: '11:59:00' }), 'LATE');
    assert.equal(state({ scheduledDate: '2027-01-04', scheduledTime: '12:00:00' }), 'PENDING');
    assert.equal(state({ scheduledDate: '2027-01-04' }), 'PENDING');
    assert.equal(state({ scheduledDate: '2027-01-05', scheduledTime: '01:00' }), 'PENDING');
    assert.equal(state({ completed: true, scheduledDate: '2027-01-03' }), 'DONE');
});
