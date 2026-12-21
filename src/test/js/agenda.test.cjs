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
    vm.runInContext(appFunctions('parseIsoDate', 'formatIsoDate', 'shiftIsoDate', 'exerciseWeek'), context);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-03')), ['2026-12-28', '2027-01-03']);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-04')), ['2027-01-04', '2027-01-04']);
    assert.deepEqual(Array.from(context.exerciseWeek('2027-01-11')), ['2027-01-11', '2027-01-04']);
});

test('agenda abre aguardando apenas tarefas e rotina, e mantém todos os registros recebidos', async () => {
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
        renderTasks: noOp,
    });
    vm.runInContext(appFunctions('parseIsoDate', 'formatIsoDate', 'shiftIsoDate', 'showApp'), context);
    await context.showApp({ username: 'agenda.ficticia' });
    assert.deepEqual(requests, ['/api/tasks', '/api/routine']);
    assert.equal(context.tasks.length, 200);
});
