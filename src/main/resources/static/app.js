const find = (id) => document.getElementById(id);
const loginForm = find('login-form');
const taskForm = find('task-form');
const taskList = find('task-list');
const empty = find('empty');
const filterButtons = [...document.querySelectorAll('[data-filter]')];
let csrf;
let tasks = [];
let filter = 'all';
let editingId = null;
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
            404: 'Tarefa não encontrada.',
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

function showLogin() {
    csrf = undefined;
    tasks = [];
    resetEditor();
    taskList.replaceChildren();
    find('username').textContent = '';
    find('summary').textContent = '';
    find('account').hidden = true;
    find('tasks-view').hidden = true;
    find('login-view').hidden = false;
}

async function showTasks(session) {
    tasks = await request('/api/tasks');
    find('username').textContent = session.username;
    find('login-view').hidden = true;
    find('account').hidden = false;
    find('tasks-view').hidden = false;
    renderTasks();
}

async function run(button, action, { login = false } = {}) {
    if (busy) return;
    busy = true;
    button.disabled = true;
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
        button.disabled = false;
        busy = false;
    }
}

function setFilter(value) {
    filter = value;
    filterButtons.forEach((button) => button.setAttribute('aria-pressed', String(button.dataset.filter === filter)));
}

function resetEditor() {
    editingId = null;
    taskForm.reset();
    find('form-title').textContent = 'Nova tarefa';
    find('save-task').textContent = 'Adicionar tarefa';
    find('cancel-edit').hidden = true;
}

function editTask(task) {
    editingId = task.id;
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
    notes.textContent = task.notes;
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
            if (editingId === task.id) resetEditor();
            renderTasks();
            find('tasks-title').focus();
            notice('Tarefa excluída.');
        });
    });
    return row;
}

function renderTasks() {
    const pending = tasks.filter((task) => !task.completed).length;
    find('summary').textContent = `${pending} pendente${pending === 1 ? '' : 's'} · ${tasks.length} no total`;
    const visible = tasks.filter((task) => filter === 'all' || task.completed === (filter === 'done'));
    taskList.replaceChildren(...visible.map(renderTask));
    empty.hidden = visible.length > 0;
    empty.textContent = tasks.length ? 'Nenhuma tarefa neste filtro.' : 'Adicione sua primeira tarefa.';
}

loginForm.addEventListener('submit', (event) => {
    event.preventDefault();
    run(event.submitter, async () => {
        await request('/api/auth/login', {
            method: 'POST', body: new URLSearchParams(new FormData(loginForm)),
        });
        csrf = undefined;
        await showTasks(await request('/api/auth/session'));
        setFilter('all');
        renderTasks();
        find('tasks-title').focus();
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
        const isNew = editingId === null;
        const task = await request(isNew ? '/api/tasks' : `/api/tasks/${editingId}`, {
            method: isNew ? 'POST' : 'PUT', body,
        });
        if (isNew) {
            tasks.unshift(task);
            setFilter('all');
        } else {
            replaceTask(task);
        }
        resetEditor();
        renderTasks();
        find('task-title').focus();
        notice(isNew ? 'Tarefa adicionada.' : 'Tarefa atualizada.');
    });
});

find('cancel-edit').addEventListener('click', () => {
    if (busy) return;
    resetEditor();
    find('task-title').focus();
});
filterButtons.forEach((button) => button.addEventListener('click', () => {
    if (busy) return;
    setFilter(button.dataset.filter);
    renderTasks();
}));

try {
    await showTasks(await request('/api/auth/session'));
    notice();
} catch (error) {
    showLogin();
    if (error.status === 401) notice();
    else notice('Não foi possível carregar a sessão.', true);
}
