
'use strict';

const C = WorkerCore;
const $ = selector => document.querySelector(selector);
const endpoints = { ...C.DEFAULTS };

let sort = [{ field: 'id', direction: 'asc' }];
let appliedSearch = { sort: ['id'] };
let organizationScope = null;
let organizations = [];
let organizationSequence = 0;
let workerPickerPage = 1;
let workerPickerTotalPages = 0;
let workerPickerQuery = '';
let workerPickerSequence = 0;
let selectedWorker = null;
let currentPage = 1;
let totalPages = 0;
let listSequence = 0;
let listController;
let editorId = null;
let editorBusy = false;
let openSequence = 0;
let mutationBusy = false;
let statisticsRevision = 0;

const numberFormat = new Intl.NumberFormat('ru-RU', {
  maximumFractionDigits: 2
});

const enumFilterDefinitions = [
  ['position', 'Должность', 'position'],
  ['status', 'Статус', 'status'],
  ['personEyeColor', 'Цвет глаз', 'eyeColor'],
  ['personNationality', 'Гражданство', 'nationality']
];

function element(tag, text, className) {
  const node = document.createElement(tag);
  if (text != null) node.textContent = text;
  if (className) node.className = className;
  return node;
}

function option(value, label) {
  const node = element('option', label);
  node.value = value;
  return node;
}

function message(id, text = '', kind = '') {
  const node = $(id);
  node.textContent = text;
  node.className = `message ${kind}`;
  node.hidden = !text;
}

function values(form) {
  return Object.fromEntries(new FormData(form));
}

function enumLabel(key, value) {
  return value == null
      ? '—'
      : C.ENUMS[key]?.[value] || String(value);
}

function valueAt(object, path) {
  return path.split('.').reduce(
      (value, key) => value?.[key],
      object
  );
}

function printable(value) {
  return value == null ? '—' : String(value);
}

function formattedInteger(value) {
  if (value == null) return '—';

  try {
    return BigInt(value).toLocaleString('ru-RU');
  } catch {
    return printable(value);
  }
}

function urlFor(service, path) {
  return endpoints[service] + path;
}

function serviceLabel() {
  $('#connection-label').textContent =
      `Workers: ${endpoints.workers} · HR: ${endpoints.hr}`;
}

async function request(
    service,
    path,
    { method = 'GET', body, signal } = {}
) {
  const controller = new AbortController();
  const abort = () => controller.abort();

  signal?.addEventListener('abort', abort, { once: true });
  if (signal?.aborted) controller.abort();

  const timeout = setTimeout(abort, 20000);

  try {
    const response = await fetch(urlFor(service, path), {
      method,
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...(body !== undefined
            ? { 'Content-Type': 'application/json' }
            : {})
      },
      ...(body !== undefined
          ? { body: C.stringify(body) }
          : {})
    });

    const raw = await response.text();
    let data = null;

    if (raw) {
      try {
        data = C.parse(raw);
      } catch {
        data = raw;
      }
    }

    if (!response.ok) {
      const detail =
          typeof data === 'string'
              ? data
              : data?.message ||
              data?.detail ||
              (data ? JSON.stringify(data) : response.statusText);

      const error = new Error(
          `HTTP ${response.status}: ${C.errorMessage(response.status, detail)}`
      );

      error.status = response.status;
      throw error;
    }

    return { data, status: response.status };

  } catch (error) {
    if (signal?.aborted) throw error;

    if (error.name === 'AbortError') {
      throw new Error(
          'Сервер не ответил за 20 секунд. Проверьте подключение.'
      );
    }

    if (error instanceof TypeError) {
      throw new Error(
          'Нет соединения с API. Проверьте адрес сервиса, HTTPS-сертификат и настройки CORS.'
      );
    }

    throw error;

  } finally {
    clearTimeout(timeout);
    signal?.removeEventListener('abort', abort);
  }
}

// Фильтрация

function rangeFilter(title, from, to, type, min, max) {
  const group = element('fieldset', null, 'filter-group');
  group.append(element('legend', title));

  const row = element('div', null, 'range');

  for (const [name, text] of [
    [from, 'От'],
    [to, 'До']
  ]) {
    const label = element('label', text);
    const input = element('input');

    input.name = name;
    input.type = type;

    if (type === 'number') {
      input.step = name.startsWith('coordinatesY')
          ? 'any'
          : '1';

      if (!name.startsWith('coordinatesY')) {
        input.min = String(min);
        input.max = String(max);
      }
    }

    label.append(input);
    row.append(label);
  }

  group.append(row);
  return group;
}

function buildFilters() {
  const grid = $('#filter-grid');

  grid.append(
      rangeFilter(
          'Зарплата',
          'salaryMin',
          'salaryMax',
          'number',
          1,
          2147483647
      ),
      rangeFilter(
          'Дата создания',
          'creationDateFrom',
          'creationDateTo',
          'date'
      ),
      rangeFilter(
          'Координата X',
          'coordinatesXMin',
          'coordinatesXMax',
          'number',
          -2147483648,
          225
      ),
      rangeFilter(
          'Координата Y',
          'coordinatesYMin',
          'coordinatesYMax',
          'number',
          -2147483648,
          2147483647
      )
  );

  for (const [key, title, dictionary] of enumFilterDefinitions) {
    const group = element(
        'fieldset',
        null,
        'filter-group'
    );

    group.dataset.filter = key;
    group.append(element('legend', title));

    const mode = element('select');
    mode.name = key + 'Mode';
    mode.setAttribute('aria-label', title);

    mode.append(
        option('any', 'Любое значение'),
        option('values', 'Выбранные значения')
    );

    const choices = element('div', null, 'enum-options');
    choices.hidden = true;

    for (const [value, title] of Object.entries(C.ENUMS[dictionary])) {
      const label = element('label');
      const checkbox = element('input');

      checkbox.type = 'checkbox';
      checkbox.name = key;
      checkbox.value = value;

      label.append(
          checkbox,
          document.createTextNode(title)
      );

      choices.append(label);
    }

    mode.addEventListener('change', () => {
      choices.hidden = mode.value !== 'values';
    });

    group.append(mode, choices);
    grid.append(group);
  }

  const passport = element('label', 'Паспорт');
  const input = element('input');

  input.name = 'personPassportID';

  passport.append(input);
  grid.append(passport);
}

function readSearch() {
  const form = $('#search-form');
  const data = values(form);
  const filters = {};

  for (const [key] of enumFilterDefinitions) {
    filters[key] = {
      mode: data[key + 'Mode'],
      values: [
        ...form.querySelectorAll(
            `input[name="${key}"]:checked`
        )
      ].map(input => input.value)
    };
  }

  return C.searchPayload(
      data,
      filters,
      sort,
      1,
      $('#page-size').value
  );
}

// Сортировка

function renderSort() {
  $('#sort-rows').replaceChildren();

  $('#sort-count').textContent =
      sort.length ? `(${sort.length})` : '';

  sort.forEach((row, index) => {
    const wrapper = element('div', null, 'sort-row');

    const field = element('select');
    field.setAttribute(
        'aria-label',
        `Поле сортировки ${index + 1}`
    );

    for (const [key, title] of C.FIELDS) {
      const item = option(key, title);

      item.disabled = sort.some(
          (other, i) =>
              i !== index && other.field === key
      );

      field.append(item);
    }

    field.value = row.field;

    field.onchange = () => {
      row.field = field.value;
      renderSort();
    };

    const direction = element('select');

    direction.setAttribute(
        'aria-label',
        `Направление сортировки ${index + 1}`
    );

    direction.append(
        option('asc', 'По возрастанию'),
        option('desc', 'По убыванию')
    );

    direction.value = row.direction;

    direction.onchange = () => {
      row.direction = direction.value;
    };

    wrapper.append(field, direction);

    for (const [symbol, title, offset] of [
      ['↑', 'Выше приоритет', -1],
      ['↓', 'Ниже приоритет', 1],
      ['×', 'Удалить сортировку', 0]
    ]) {
      const button = element('button', symbol);

      button.type = 'button';
      button.title = title;

      button.setAttribute(
          'aria-label',
          `${title}: ${C.FIELDS.find(
              ([key]) => key === row.field
          )[1]}`
      );

      button.disabled =
          (offset < 0 && index === 0) ||
          (offset > 0 && index === sort.length - 1);

      button.onclick = () => {
        if (!offset) {
          sort.splice(index, 1);
        } else {
          [sort[index], sort[index + offset]] =
              [sort[index + offset], sort[index]];
        }

        renderSort();
      };

      wrapper.append(button);
    }

    $('#sort-rows').append(wrapper);
  });

  $('#sort-add').disabled =
      sort.length >= C.FIELDS.length;
}

// Список работников

function emptyRow(text) {
  const cell = element('td', text, 'empty');
  cell.colSpan = 7;

  const row = element('tr');
  row.append(cell);

  $('#workers-body').replaceChildren(row);
}

function renderWorkers(workers) {
  $('#workers-body').replaceChildren();

  if (!workers.length) {
    emptyRow('Работники не найдены');
    return;
  }

  for (const worker of workers) {
    const tr = element('tr');

    const identity = element('td');
    const identityContent = element('div', null, 'worker-cell');
    identityContent.append(
        element('span', String(worker.name || '?').trim().charAt(0).toUpperCase() || '?', 'worker-avatar')
    );
    const identityText = element('div');
    identityText.append(
        element('strong', printable(worker.name)),
        element('small', `ID ${printable(worker.id)}`)
    );
    identityContent.append(identityText);
    identity.append(identityContent);

    const coordinates = element('td');
    const coordinatesContent = element('div', null, 'cell-stack number');
    coordinatesContent.append(
        element('strong', `X: ${printable(worker.coordinates?.x)}`),
        element('small', `Y: ${printable(worker.coordinates?.y)}`)
    );
    coordinates.append(coordinatesContent);

    const created = element('td', printable(worker.creationDate));
    const salary = element(
        'td',
        formattedInteger(worker.salary),
        'salary'
    );

    const employment = element('td');
    const employmentContent = element('div', null, 'cell-stack');
    employmentContent.append(
        element('strong', enumLabel('position', worker.position))
    );
    if (worker.status) {
      employmentContent.append(
          element('span', enumLabel('status', worker.status), `badge ${worker.status}`)
      );
    } else {
      employmentContent.append(element('small', 'Статус не указан'));
    }
    employment.append(employmentContent);

    const person = element('td');
    const personContent = element('div', null, 'cell-stack');
    if (worker.person) {
      personContent.append(
          element('strong', printable(worker.person.passportID)),
          element(
              'small',
              `${enumLabel('eyeColor', worker.person.eyeColor)} · ${enumLabel('nationality', worker.person.nationality)}`
          )
      );
    } else {
      personContent.append(element('strong', 'Не указаны'));
    }
    person.append(personContent);

    tr.append(identity, coordinates, created, salary, employment, person);

    const cell = element('td');
    const actions = element('div', null, 'row-actions');

    const edit = element('button', 'Изменить');
    edit.type = 'button';
    edit.onclick = () => openEditor(worker.id);

    const remove = element(
        'button',
        'Удалить',
        'danger'
    );

    remove.type = 'button';
    remove.onclick = () => deleteWorker(worker);

    actions.append(edit, remove);
    cell.append(actions);
    tr.append(cell);

    $('#workers-body').append(tr);
  }
}


function setPaginationBusy(busy) {
  $('#previous').disabled =
      busy || currentPage <= 1;

  $('#next').disabled =
      busy || currentPage >= totalPages;

  for (const id of [
    'page-go',
    'page-size',
    'page-number',
    'refresh'
  ]) {
    $('#' + id).disabled = busy;
  }
}

async function loadWorkers(page = 1, announcement = '') {
  const sequence = ++listSequence;

  listController?.abort();
  listController = new AbortController();

  $('#list-section').setAttribute('aria-busy', 'true');
  setPaginationBusy(true);

  emptyRow('Загрузка работников…');

  message(
      '#list-message',
      announcement || 'Загрузка…',
      announcement ? 'success' : ''
  );

  try {
    const query = new URLSearchParams({
      search: C.stringify({
        ...appliedSearch,
        page,
        size: Number($('#page-size').value)
      }),
      page: String(page),
      size: $('#page-size').value
    });

    const path = organizationScope == null
        ? '/workers'
        : `/organizations/${organizationScope}/workers`;

    const { data } = await request(
        'workers',
        path + '?' + query,
        { signal: listController.signal }
    );

    if (sequence !== listSequence) return;

    if (
        !data ||
        !Array.isArray(data.content) ||
        !Number.isInteger(data.totalPages) ||
        data.totalPages < 0
    ) {
      throw new Error(
          'Некорректный ответ API: ожидается WorkerPageResponse.'
      );
    }

    totalPages = data.totalPages;

    if (page > Math.max(1, totalPages)) {
      return await loadWorkers(
          Math.max(1, totalPages),
          announcement
      );
    }

    currentPage = page;

    renderWorkers(data.content);

    $('#record-count').textContent =
        `Всего: ${printable(data.totalElements)} · ` +
        `Показано: ${data.content.length}` +
        (organizationScope == null
            ? ''
            : ' · Организация № ' + organizationScope);

    $('#page-info').textContent =
        `Страница ${currentPage} из ${Math.max(1, totalPages)}`;

    $('#page-number').value = currentPage;
    $('#page-number').max = Math.max(1, totalPages);

    message('#list-message', announcement, 'success');

  } catch (error) {
    if (sequence !== listSequence) return;

    totalPages = 0;

    emptyRow('Не удалось загрузить работников');

    $('#record-count').textContent =
        'Данные недоступны';

    message(
        '#list-message',
        [announcement, error.message]
            .filter(Boolean)
            .join('\n'),
        'error'
    );

  } finally {
    if (sequence === listSequence) {
      $('#list-section').setAttribute('aria-busy', 'false');
      setPaginationBusy(false);
    }
  }
}

// Редактор работника

function syncPersonEditor() {
  const active =
      $('#editor-form').elements.hasPerson.checked;

  $('#person-fields').disabled = !active;
  $('#person-fields').hidden = !active;

  $('#editor-form').elements.passportID.required = active;
}

function organizationOptions(includeNew = false) {
  const items = organizations.map(org =>
      option(
          String(org.id),
          `Организация № ${org.id} · ${org.workerIds.length} чел.`
      )
  );

  if (includeNew) {
    items.push(option('__new__', '+ Новая организация'));
  }

  return items;
}

function syncEditorOrganization() {
  const creating = editorId == null;
  const select = $('#editor-organization');
  const newLabel = $('#editor-new-organization');
  const newInput = $('#editor-form').elements.newOrganizationId;
  const creatingNew = creating && select.value === '__new__';

  $('#editor-organization-section').hidden = !creating;
  select.required = creating;
  newLabel.hidden = !creatingNew;
  newInput.required = creatingNew;
  if (!creatingNew) newInput.value = '';
}

function selectedOrganizationId(select, customInput, label = 'Организация') {
  const value = select.value === '__new__'
      ? customInput.value
      : select.value;

  return C.int64(value, label);
}

async function openEditor(id = null) {
  if (mutationBusy || editorBusy) return;

  const sequence = ++openSequence;
  const form = $('#editor-form');

  form.reset();
  editorId = id;

  $('#save-worker').disabled = false;
  $('#editor-fields').disabled = false;

  $('#editor-title').textContent =
      id == null
          ? 'Новый работник'
          : `Работник № ${id}`;

  message('#editor-message');
  syncPersonEditor();

  if (id == null) {
    if (!organizations.length) await loadOrganizations('1');

    $('#editor-organization').replaceChildren(
        ...organizationOptions(true)
    );

    if (organizations.some(org => String(org.id) === '1')) {
      $('#editor-organization').value = '1';
    }
  }

  syncEditorOrganization();

  $('#editor-dialog').showModal();

  if (id == null) return;

  editorBusy = true;

  $('#editor-fields').disabled = true;
  $('#save-worker').disabled = true;

  message('#editor-message', 'Загрузка…');

  try {
    const { data } = await request(
        'workers',
        `/workers/${encodeURIComponent(id)}`
    );

    if (
        sequence !== openSequence ||
        !$('#editor-dialog').open
    ) {
      return;
    }

    if (!data || data.id == null || !data.coordinates) {
      throw new Error(
          'Некорректный ответ API: ожидается Worker.'
      );
    }

    const fields = {
      ...data,
      x: data.coordinates.x,
      y: data.coordinates.y,
      ...data.person
    };

    for (const name of [
      'id',
      'creationDate',
      'name',
      'x',
      'y',
      'salary',
      'position',
      'status',
      'passportID',
      'eyeColor',
      'nationality'
    ]) {
      form.elements[name].value = fields[name] ?? '';
    }

    form.elements.hasPerson.checked =
        data.person != null;

    syncPersonEditor();

    message('#editor-message');
    $('#save-worker').disabled = false;

  } catch (error) {
    if (sequence === openSequence) {
      message(
          '#editor-message',
          error.message,
          'error'
      );
    }

  } finally {
    if (sequence === openSequence) {
      editorBusy = false;
      $('#editor-fields').disabled = false;
    }
  }
}

function confirmAction(text, accept, danger = false) {
  $('#confirm-text').textContent = text;
  $('#confirm-accept').textContent = accept;

  $('#confirm-accept').className =
      danger ? 'danger' : 'primary';

  const dialog = $('#confirm-dialog');

  dialog.returnValue = '';
  dialog.showModal();

  return new Promise(resolve => {
    dialog.addEventListener(
        'close',
        () => resolve(dialog.returnValue === 'confirm'),
        { once: true }
    );
  });
}

function invalidateStatistics() {
  statisticsRevision++;

  $('#average').textContent = '—';
  $('#max-position').textContent = '—';
  $('#below-result').textContent = '—';

  message('#statistics-message');
  message('#below-message');
}

async function deleteWorker(worker) {
  if (mutationBusy) return;

  mutationBusy = true;

  try {
    if (!await confirmAction(
        `Удалить работника «${worker.name}» (ID ${worker.id})?`,
        'Удалить',
        true
    )) {
      return;
    }

    message('#list-message', 'Удаление…');

    const result = await request(
        'workers',
        `/workers/${encodeURIComponent(worker.id)}`,
        { method: 'DELETE' }
    );

    invalidateStatistics();

    await loadWorkers(
        currentPage,
        `HTTP ${result.status}: работник удалён.`
    );

  } catch (error) {
    message('#list-message', error.message, 'error');

  } finally {
    mutationBusy = false;
  }
}

// Обработчики списка

$('#search-form').onsubmit = event => {
  event.preventDefault();

  try {
    const search = readSearch();
    const scope =
        $('#search-form').elements.organizationId.value;

    organizationScope = scope
        ? C.int64(scope, 'Организация')
        : null;

    appliedSearch = search;
    loadWorkers(1);

  } catch (error) {
    message('#list-message', error.message, 'error');
  }
};

$('#search-form').onreset = () => setTimeout(() => {
  sort = [{ field: 'id', direction: 'asc' }];
  renderSort();

  document
      .querySelectorAll('.enum-options')
      .forEach(node => {
        node.hidden = true;
      });

  organizationScope = null;
  appliedSearch = readSearch();
  loadWorkers(1);
}, 0);

$('#sort-add').onclick = () => {
  const next = C.FIELDS.find(
      ([field]) => !sort.some(row => row.field === field)
  );

  if (next) {
    sort.push({
      field: next[0],
      direction: 'asc'
    });

    renderSort();
  }
};

$('#refresh').onclick =
    () => loadWorkers(currentPage);

$('#previous').onclick =
    () => loadWorkers(currentPage - 1);

$('#next').onclick =
    () => loadWorkers(currentPage + 1);

$('#page-size').onchange =
    () => loadWorkers(1);

$('#page-go').onclick = () => {
  try {
    const page = C.integer(
        $('#page-number').value,
        'Страница',
        1,
        Math.max(1, totalPages)
    );

    loadWorkers(page);

  } catch (error) {
    message('#list-message', error.message, 'error');
  }
};

$('#page-number').onkeydown = event => {
  if (event.key === 'Enter') {
    event.preventDefault();
    $('#page-go').click();
  }
};

$('#create').onclick = () => openEditor();

$('#editor-form').elements.hasPerson.onchange =
    syncPersonEditor;

$('#editor-organization').onchange =
    syncEditorOrganization;

$('#editor-form').onsubmit = async event => {
  event.preventDefault();

  if (editorBusy || mutationBusy) return;

  let payload;
  let organizationId = null;
  const creating = editorId == null;

  try {
    payload = C.workerPayload(
        values(event.currentTarget)
    );

    if (creating) {
      organizationId = selectedOrganizationId(
          $('#editor-organization'),
          event.currentTarget.elements.newOrganizationId,
          'ID организации'
      );
    }
  } catch (error) {
    message('#editor-message', error.message, 'error');
    return;
  }

  editorBusy = true;
  mutationBusy = true;

  $('#editor-fields').disabled = true;
  $('#save-worker').disabled = true;

  message('#editor-message', 'Сохранение…');

  try {
    const result = await request(
        'workers',
        creating
            ? '/workers'
            : `/workers/${encodeURIComponent(editorId)}`,
        {
          method: creating ? 'POST' : 'PUT',
          body: payload
        }
    );

    if (creating && String(organizationId) !== '1') {
      const createdId = result.data?.id;

      if (createdId == null) {
        throw new Error(
            'Работник создан, но API не вернул его ID для назначения в организацию.'
        );
      }

      await request(
          'workers',
          `/organizations/${organizationId}/workers/${createdId}`,
          { method: 'PUT' }
      );
    }

    $('#editor-dialog').close();

    invalidateStatistics();

    if (creating) {
      await loadOrganizations(organizationId);
    }

    await loadWorkers(
        currentPage,
        `HTTP ${result.status}: работник сохранён` +
        (creating ? ` в организации № ${organizationId}.` : '.')
    );

  } catch (error) {
    message(
        '#editor-message',
        error.message,
        'error'
    );

  } finally {
    editorBusy = false;
    mutationBusy = false;

    $('#editor-fields').disabled = false;
    $('#save-worker').disabled = false;
  }
};

document
    .querySelectorAll('[data-close]')
    .forEach(button => {
      button.onclick = () => {
        if (
            button.dataset.close === 'editor-dialog' &&
            editorBusy
        ) {
          return;
        }

        $('#' + button.dataset.close).close();
      };
    });

$('#editor-dialog').addEventListener(
    'cancel',
    event => {
      if (editorBusy) event.preventDefault();
    }
);

// Статистика

$('#statistics-refresh').onclick = async () => {
  const revision = statisticsRevision;
  const button = $('#statistics-refresh');

  button.disabled = true;

  message('#statistics-message', 'Расчёт…');

  $('#average').textContent = '…';
  $('#max-position').textContent = '…';

  const results = await Promise.allSettled([
    request('workers', '/workers/salary/average'),
    request('workers', '/workers/position/max')
  ]);

  if (revision !== statisticsRevision) {
    button.disabled = false;
    return;
  }

  const errors = [];

  if (results[0].status === 'fulfilled') {
    $('#average').textContent =
        results[0].value.data == null
            ? 'Нет данных'
            : numberFormat.format(results[0].value.data);
  } else {
    $('#average').textContent = 'Недоступно';

    errors.push(
        'Средняя зарплата: ' +
        results[0].reason.message
    );
  }

  if (
      results[1].status === 'fulfilled' &&
      results[1].value.data
  ) {
    const worker = results[1].value.data;

    const button = element(
        'button',
        `${worker.name} · ${enumLabel(
            'position',
            worker.position
        )}`
    );

    button.type = 'button';
    button.onclick = () => openEditor(worker.id);

    $('#max-position').replaceChildren(button);

  } else if (
      results[1].status === 'rejected' &&
      results[1].reason.status !== 404
  ) {
    $('#max-position').textContent = 'Недоступно';

    errors.push(
        'Максимальная должность: ' +
        results[1].reason.message
    );

  } else {
    $('#max-position').textContent = 'Нет данных';
  }

  message(
      '#statistics-message',
      errors.join('\n'),
      errors.length ? 'error' : ''
  );

  button.disabled = false;
};

$('#below-form').onsubmit = async event => {
  const revision = statisticsRevision;

  event.preventDefault();

  const form = event.currentTarget;
  const button = form.querySelector('button');

  button.disabled = true;

  message('#below-message', 'Расчёт…');
  $('#below-result').textContent = '…';

  try {
    const salary = C.longInteger(
        form.elements.salary.value,
        'Зарплата',
        1n
    );

    const { data } = await request(
        'workers',
        `/workers/salary/below/${salary}/number`
    );

    if (revision !== statisticsRevision) return;

    $('#below-result').textContent =
        `${printable(data)} чел.`;

    message('#below-message');

  } catch (error) {
    $('#below-result').textContent = '—';

    message(
        '#below-message',
        error.message,
        'error'
    );

  } finally {
    button.disabled = false;
  }
};

// HR Service: индексация

function syncIndexScope() {
  const workerScope =
      $('#index-form').elements.scope.value === 'worker';

  $('#index-worker-target').hidden = !workerScope;
  $('#index-organization-target').hidden = workerScope;
  $('#index-form').elements.targetId.required = workerScope;
}

$('#index-form').onchange = event => {
  if (event.target.name === 'scope') syncIndexScope();
};

$('#index-form').onsubmit = async event => {
  event.preventDefault();

  if (mutationBusy) return;

  const form = event.currentTarget;
  const data = values(form);
  const fields = form.querySelector('fieldset');

  mutationBusy = true;

  try {
    const all = data.scope === 'organization';
    const rawId = all
        ? $('#index-organization-select').value
        : data.targetId;
    const id = C.int64(rawId, all ? 'ID организации' : 'ID работника');
    const coeff = Number(data.coeff);

    if (!Number.isFinite(coeff) || coeff <= 0) {
      throw new Error(
          'Коэффициент должен быть больше нуля.'
      );
    }

    if (!await confirmAction(
        `Умножить зарплату ${
            all
                ? 'всех работников организации'
                : 'работника'
        } № ${id} на ${coeff}?`,
        'Индексировать'
    )) {
      return;
    }

    fields.disabled = true;
    message('#index-message', 'Индексация…');

    const result = await request(
        'hr',
        `/index/${all ? 'all/' : ''}${id}/${encodeURIComponent(coeff)}`,
        { method: 'POST' }
    );

    const detail = result.status === 204
        ? 'Нет работников для индексации.'
        : all
            ? `Обновлено работников: ${printable(
                result.data?.updatedCount
            )}.`
            : `Новая зарплата: ${printable(
                result.data?.salary
            )}.`;

    message(
        '#index-message',
        `HTTP ${result.status}: ${detail}`,
        'success'
    );

    invalidateStatistics();
    await loadWorkers(currentPage);

  } catch (error) {
    message(
        '#index-message',
        error.message,
        'error'
    );

  } finally {
    mutationBusy = false;
    fields.disabled = false;
  }
};

// Вкладки

function selectTab(name) {
  for (const key of ['workers', 'index']) {
    const active = key === name;

    $('#' + key + '-panel').hidden = !active;

    $('#' + key + '-tab').setAttribute(
        'aria-selected',
        String(active)
    );

    $('#' + key + '-tab').tabIndex =
        active ? 0 : -1;
  }

  if (name === 'index') {
    loadOrganizations();
    loadWorkerPicker(workerPickerPage);
  }
}

for (const name of ['workers', 'index']) {
  const tab = $('#' + name + '-tab');

  tab.onclick = () => selectTab(name);

  tab.onkeydown = event => {
    if (![
      'ArrowLeft',
      'ArrowRight',
      'Home',
      'End'
    ].includes(event.key)) {
      return;
    }

    event.preventDefault();

    const next = event.key === 'Home'
        ? 'workers'
        : event.key === 'End'
            ? 'index'
            : name === 'workers'
                ? 'index'
                : 'workers';

    selectTab(next);
    $('#' + next + '-tab').focus();
  };
}

// Организации

function renderOrganization() {
  const selected = organizations.find(
      org =>
          String(org.id) ===
          $('#organization-select').value
  );

  $('#organization-members').textContent =
      selected
          ? `${selected.workerIds.length} чел.`
          : '—';

  $('#organization-workers').disabled = !selected;
}

async function loadOrganizations(
    selectedId = $('#organization-select').value
) {
  const sequence = ++organizationSequence;

  $('#organizations-refresh').disabled = true;
  $('#organization-workers').disabled = true;

  message('#organizations-message', 'Загрузка…');

  try {
    const { data } = await request(
        'workers',
        '/organizations'
    );

    if (sequence !== organizationSequence) return;

    if (
        !Array.isArray(data) ||
        data.some(
            org =>
                org.id == null ||
                !Array.isArray(org.workerIds)
        )
    ) {
      throw new Error(
          'Некорректный список организаций.'
      );
    }

    organizations = data;

    const selectedValue = data.some(
        org => String(org.id) === String(selectedId)
    ) ? String(selectedId) : String(data[0]?.id ?? '');

    for (const selector of [
      '#organization-select',
      '#index-organization-select'
    ]) {
      $(selector).replaceChildren(...organizationOptions());
      $(selector).value = selectedValue;
    }

    const membershipSelect = $('#membership-organization-select');
    const previousMembership = membershipSelect.value;
    membershipSelect.replaceChildren(...organizationOptions(true));
    membershipSelect.value = data.some(
        org => String(org.id) === previousMembership
    ) ? previousMembership : selectedValue;
    syncMembershipOrganization();

    if (
        data.some(
            org =>
                String(org.id) === String(selectedId)
        )
    ) {
      $('#organization-select').value = String(selectedId);
      $('#index-organization-select').value = String(selectedId);
    }

    renderOrganization();
    message('#organizations-message');

  } catch (error) {
    if (sequence !== organizationSequence) return;

    organizations = [];
    $('#organization-select').replaceChildren();

    renderOrganization();

    message(
        '#organizations-message',
        error.message,
        'error'
    );

  } finally {
    if (sequence === organizationSequence) {
      $('#organizations-refresh').disabled = false;
    }
  }
}

$('#organizations-refresh').onclick =
    () => loadOrganizations();

$('#organization-select').onchange =
    renderOrganization;

$('#organization-workers').onclick = () => {
  const id = $('#organization-select').value;

  if (!id) return;

  $('#search-form').reset();

  setTimeout(() => {
    $('#search-form').elements.organizationId.value = id;
    organizationScope = C.int64(id, 'Организация');

    selectTab('workers');
    loadWorkers(1);
  }, 0);
};

function syncMembershipOrganization() {
  const custom =
      $('#membership-organization-select').value === '__new__';
  const label = $('#membership-new-organization');
  const input = $('#membership-form').elements.organizationId;

  label.hidden = !custom;
  input.required = custom;
  if (!custom) input.value = '';
}

$('#membership-organization-select').onchange =
    syncMembershipOrganization;

function selectWorkerForTransfer(worker) {
  selectedWorker = worker;
  $('#membership-form').elements.workerId.value = worker.id;
  $('#selected-worker').querySelector('strong').textContent =
      `${worker.name} · ID ${worker.id}`;
  $('#membership-submit').disabled = false;

  document.querySelectorAll('.picker-row').forEach(row => {
    row.classList.toggle(
        'selected',
        row.dataset.workerId === String(worker.id)
    );
    const radio = row.querySelector('input');
    if (radio) radio.checked = row.dataset.workerId === String(worker.id);
  });
}

function renderWorkerPicker(workers) {
  const container = $('#worker-picker-results');
  container.replaceChildren();

  if (!workers.length) {
    container.append(
        element('div', 'Работники не найдены', 'picker-empty')
    );
    return;
  }

  for (const worker of workers) {
    const row = element('button', null, 'picker-row');
    row.type = 'button';
    row.dataset.workerId = String(worker.id);

    const radio = element('input');
    radio.type = 'radio';
    radio.name = 'worker-picker-choice';
    radio.tabIndex = -1;

    const text = element('span');
    text.append(
        element('strong', worker.name),
        element(
            'small',
            `ID ${worker.id} · ${enumLabel('position', worker.position)}`
        )
    );

    row.append(
        radio,
        text,
        element('span', formattedInteger(worker.salary) + ' ₽', 'picker-salary')
    );
    row.onclick = () => selectWorkerForTransfer(worker);
    container.append(row);
  }

  if (selectedWorker) selectWorkerForTransfer(selectedWorker);
}

async function loadWorkerPicker(page = 1) {
  const sequence = ++workerPickerSequence;
  const container = $('#worker-picker-results');

  container.replaceChildren(
      element('div', 'Загрузка…', 'picker-empty')
  );
  $('#worker-picker-prev').disabled = true;
  $('#worker-picker-next').disabled = true;

  try {
    const search = {
      page,
      size: 8,
      sort: ['name', 'id']
    };

    if (workerPickerQuery) {
      if (/^\d+$/.test(workerPickerQuery)) {
        search.id = C.int64(workerPickerQuery, 'ID работника');
      } else {
        search.name = workerPickerQuery;
      }
    }

    const query = new URLSearchParams({
      search: C.stringify(search),
      page: String(page),
      size: '8'
    });
    const { data } = await request(
        'workers',
        '/workers?' + query
    );

    if (sequence !== workerPickerSequence) return;
    if (!data || !Array.isArray(data.content)) {
      throw new Error('Некорректный список работников.');
    }

    workerPickerPage = page;
    workerPickerTotalPages = data.totalPages;
    renderWorkerPicker(data.content);

    $('#worker-picker-page').textContent =
        `Страница ${page} из ${Math.max(1, data.totalPages)}`;
    $('#worker-picker-prev').disabled = page <= 1;
    $('#worker-picker-next').disabled = page >= data.totalPages;

  } catch (error) {
    if (sequence !== workerPickerSequence) return;
    container.replaceChildren(
        element('div', error.message, 'picker-empty')
    );
    $('#worker-picker-page').textContent = 'Данные недоступны';
  }
}

$('#worker-picker-form').onsubmit = event => {
  event.preventDefault();
  workerPickerQuery = $('#worker-picker-search').value.trim();
  loadWorkerPicker(1);
};

$('#worker-picker-prev').onclick = () =>
  loadWorkerPicker(workerPickerPage - 1);

$('#worker-picker-next').onclick = () =>
  loadWorkerPicker(workerPickerPage + 1);

$('#membership-form').onsubmit = async event => {
  event.preventDefault();

  if (mutationBusy) return;

  const form = event.currentTarget;
  const data = values(form);
  const fields = form.querySelector('fieldset');

  mutationBusy = true;

  try {
    const workerId = C.int64(
        data.workerId,
        'ID работника'
    );

    const organizationId = selectedOrganizationId(
        $('#membership-organization-select'),
        form.elements.organizationId,
        'ID организации'
    );

    if (!await confirmAction(
        `Назначить «${selectedWorker?.name || 'работника'}» (ID ${workerId}) в организацию № ${organizationId}? Предыдущая принадлежность будет заменена.`,
        'Назначить'
    )) {
      return;
    }

    fields.disabled = true;

    await request(
        'workers',
        `/organizations/${organizationId}/workers/${workerId}`,
        { method: 'PUT' }
    );

    message(
        '#membership-message',
        `Работник № ${workerId} назначен в организацию № ${organizationId}.`,
        'success'
    );

    await loadOrganizations(organizationId);
    await loadWorkers(currentPage);
    await loadWorkerPicker(workerPickerPage);

  } catch (error) {
    message(
        '#membership-message',
        error.message,
        'error'
    );

  } finally {
    fields.disabled = false;
    mutationBusy = false;
  }
};

// Валидация ввода

function nameChars(text) {
  return text
      .replace(/[^\p{L}\p{M} '\u2019-]/gu, '')
      .slice(0, 30);
}

function passportChars(text) {
  return text
      .toUpperCase()
      .replace(/[^A-Z0-9]/g, '')
      .slice(0, 20);
}

function unsignedLongChars(text, previous = '') {
  const result = text
      .replace(/\D/g, '')
      .slice(0, 19);

  if (
      result &&
      BigInt(result) > 9223372036854775807n
  ) {
    return previous;
  }

  return result;
}


function signedLongChars(
    text,
    previous = '',
    max = 9223372036854775807n
) {
  let result = '';
  let digits = 0;

  for (const char of text) {
    if (char === '-' && result === '') {
      result = '-';
    } else if (
        char >= '0' &&
        char <= '9' &&
        digits < 19
    ) {
      result += char;
      digits++;
    }
  }

  // Удаляем ведущие нули
  result = result.replace(/^(-?)0+(?=\d)/, '$1');

  if (result !== '' && result !== '-') {
    const value = BigInt(result);

    if (
        value < -9223372036854775808n ||
        value > max
    ) {
      return previous;
    }
  }

  return result;
}


function floatChars(text) {
  let result = '';
  let intDigits = 0;
  let decimalDigits = 0;
  let decimalStarted = false;

  for (const char of text) {
    if (char === '-' && result === '') {
      result = '-';
    } else if (
        (char === ',' || char === '.') &&
        !decimalStarted
    ) {
      decimalStarted = true;
      result += '.';
    } else if (char >= '0' && char <= '9') {
      if (decimalStarted && decimalDigits < 6) {
        result += char;
        decimalDigits++;
      } else if (!decimalStarted && intDigits < 39) {
        result += char;
        intDigits++;
      }
    }
  }

  return result;
}

function sanitizeInput(
    input,
    sanitizer,
    inputMode,
    maxLength
) {
  input.type = 'text';
  input.inputMode = inputMode;
  input.maxLength = maxLength;

  let previous = input.value;

  const run = () => {
    const before = input.value;
    const cursor =
        input.selectionStart ?? before.length;

    const after = sanitizer(before, previous);

    if (before !== after) {
      const prefix = sanitizer(
          before.slice(0, cursor),
          previous
      );

      input.value = after;

      const position = after === previous
          ? Math.min(cursor, after.length)
          : Math.min(prefix.length, after.length);

      input.setSelectionRange(position, position);
    }

    previous = after;
  };

  input.addEventListener('focus', () => {
    previous = input.value;
  });

  input.addEventListener('input', event => {
    if (!event.isComposing) run();
  });

  input.addEventListener('compositionend', run);
}

// Инициализация

buildFilters();
renderSort();
serviceLabel();

const editor = $('#editor-form').elements;

sanitizeInput(editor.name, nameChars, 'text', 30);

sanitizeInput(
    editor.x,
    (text, previous) =>
        signedLongChars(text, previous, 225n),
    'numeric',
    20
);

sanitizeInput(editor.y, floatChars, 'decimal', 47);

sanitizeInput(
    editor.salary,
    unsignedLongChars,
    'numeric',
    19
);

sanitizeInput(
    editor.passportID,
    passportChars,
    'text',
    20
);

for (const name of ['salaryMin', 'salaryMax']) {
  sanitizeInput(
      $('#search-form').elements[name],
      unsignedLongChars,
      'numeric',
      19
  );
}

for (const name of [
  'coordinatesXMin',
  'coordinatesXMax'
]) {
  sanitizeInput(
      $('#search-form').elements[name],
      (text, previous) =>
          signedLongChars(text, previous, 225n),
      'numeric',
      20
  );
}

for (const name of [
  'coordinatesYMin',
  'coordinatesYMax'
]) {
  sanitizeInput(
      $('#search-form').elements[name],
      floatChars,
      'decimal',
      47
  );
}

sanitizeInput(
    $('#below-form').elements.salary,
    unsignedLongChars,
    'numeric',
    19
);

$('#search-form').addEventListener(
    'invalid',
    event => {
      const details = event.target.closest('details');
      if (details) details.open = true;
    },
    true
);

$('#editor-form').elements.passportID.required = false;

for (const title of [
  'Работник',
  'Координаты',
  'Создан',
  'Зарплата',
  'Занятость',
  'Персональные данны'
]) {
  const cell = element('th', title);
  cell.scope = 'col';
  $('#table-head').append(cell);
}

const actionHeading = element('th', 'Действия');
actionHeading.scope = 'col';
$('#table-head').append(actionHeading);

for (const [id, key] of [
  ['editor-position', 'position'],
  ['editor-status', 'status'],
  ['editor-eye-color', 'eyeColor'],
  ['editor-nationality', 'nationality']
]) {
  const select = $('#' + id);

  select.append(option('', 'Не заполнено'));

  for (const [value, title] of Object.entries(
      C.ENUMS[key]
  )) {
    select.append(option(value, title));
  }
}

document.querySelectorAll(
    'input[name="id"]:not([readonly]), ' +
    'input[name="organizationId"], ' +
    'input[name="targetId"]'
).forEach(input => {
  input.type = 'text';
  input.inputMode = 'numeric';
  input.pattern = '[0-9]+';

  input.removeAttribute('min');
  input.removeAttribute('max');
  input.removeAttribute('step');
});

syncIndexScope();
loadWorkers();
