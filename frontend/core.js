
(function (root) {
  'use strict';

  const origin = root.location && /^https?:$/.test(root.location.protocol)
      ? root.location.origin
      : 'https://localhost:8443';

  const DEFAULTS = {
    workers: origin + '/api/v1',
    hr: origin + '/hr'
  };

  const ENUMS = {
    position: {
      MANAGER: 'Менеджер',
      HEAD_OF_DIVISION: 'Руководитель подразделения',
      DEVELOPER: 'Разработчик',
      LEAD_DEVELOPER: 'Ведущий разработчик'
    },
    status: {
      FIRED: 'Уволен',
      RECOMMENDED_FOR_PROMOTION: 'Рекомендован к повышению',
      REGULAR: 'Штатный',
      PROBATION: 'Испытательный срок'
    },
    eyeColor: {
      RED: 'Красный',
      BLACK: 'Чёрный',
      YELLOW: 'Жёлтый',
      ORANGE: 'Оранжевый',
      WHITE: 'Белый'
    },
    nationality: {
      FRANCE: 'Франция',
      THAILAND: 'Таиланд',
      NORTH_KOREA: 'Северная Корея'
    }
  };

  const FIELDS = [
    ['id', 'ID'],
    ['name', 'Имя'],
    ['coordinates.x', 'X'],
    ['coordinates.y', 'Y'],
    ['creationDate', 'Дата создания'],
    ['salary', 'Зарплата'],
    ['position', 'Должность'],
    ['status', 'Статус'],
    ['person.passportID', 'Паспорт'],
    ['person.eyeColor', 'Цвет глаз'],
    ['person.nationality', 'Гражданство']
  ];

  const INT64_MIN = -9223372036854775808n;
  const INT64_MAX = 9223372036854775807n;
  const NAME_PATTERN = /^\p{L}+(?:[ '\u2019-]\p{L}+)*$/u;

  function integer(value, label, min = -2147483648, max = 2147483647) {
    const number = Number(value);
    if (
        String(value).trim() === '' ||
        !Number.isInteger(number) ||
        number < min ||
        number > max
    ) {
      throw new Error(
          `${label}: требуется целое число от ${min} до ${max}.`
      );
    }
    return number;
  }

  function required(value, label) {
    const result = String(value ?? '');
    if (!result.trim()) {
      throw new Error(`${label}: заполните поле.`);
    }
    return result;
  }

  function workerName(value) {
    const result = required(value, 'Имя').normalize('NFC');

    if (result.length > 30 || !NAME_PATTERN.test(result)) {
      throw new Error(
          'Имя: до 30 символов, только буквы, пробел, дефис и апостроф. Разделители допускаются только между буквами.'
      );
    }

    return result;
  }

  function decimal(value, label) {
    const text = String(value).trim().replace(',', '.');

    if (!/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?$/.test(text)) {
      throw new Error(`${label}: требуется вещественное число.`);
    }

    const number = Number(text);

    if (!Number.isFinite(number)) {
      throw new Error(`${label}: требуется конечное число Double.`);
    }

    return number;
  }

  function longInteger(
      value,
      label,
      min = INT64_MIN,
      max = INT64_MAX
  ) {
    const text = String(value).trim();

    if (!/^-?\d+$/.test(text)) {
      throw new Error(
          `${label}: требуется целое число без запятой и точки.`
      );
    }

    const number = BigInt(text);

    if (number < min || number > max) {
      throw new Error(
          `${label}: допустимый диапазон от ${min} до ${max}.`
      );
    }

    if (
        number >= BigInt(Number.MIN_SAFE_INTEGER) &&
        number <= BigInt(Number.MAX_SAFE_INTEGER)
    ) {
      return Number(number);
    }

    return number;
  }

  function int64(value, label) {
    return longInteger(value, label, 1n);
  }

  function passportID(value) {
    const result = String(value ?? '').trim().toUpperCase();

    if (!/^[A-Z0-9]{6,20}$/.test(result)) {
      throw new Error(
          'Паспорт: от 6 до 20 латинских букв A-Z и цифр, без пробелов и знаков.'
      );
    }

    return result;
  }

  function stringify(value) {
    if (typeof value === 'bigint') {
      return String(value);
    }

    if (Array.isArray(value)) {
      return '[' + value.map(stringify).join(',') + ']';
    }

    if (value !== null && typeof value === 'object') {
      return '{' + Object.entries(value)
          .map(([key, item]) =>
              JSON.stringify(key) + ':' + stringify(item)
          )
          .join(',') + '}';
    }

    return JSON.stringify(value);
  }

  function parse(text) {
    return JSON.parse(
        text.replace(
            /"(?:\\.|[^"\\])*"|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?/g,
            token =>
                /^-?\d+$/.test(token) &&
                !Number.isSafeInteger(Number(token))
                    ? JSON.stringify(token)
                    : token
        )
    );
  }

  function workerPayload(values) {
    const data = {
      name: workerName(values.name),

      coordinates: {
        x: longInteger(values.x, 'X', -2147483648n, 225n),
        y: decimal(values.y, 'Y')
      },

      salary: longInteger(values.salary, 'Зарплата', 1n, 2147483647n),

      position: values.position || null,
      status: values.status || null,
      person: null
    };

    if (values.hasPerson) {
      data.person = {
        passportID: passportID(values.passportID),
        eyeColor: values.eyeColor || null,
        nationality: values.nationality || null
      };
    }

    return data;
  }

  function searchPayload(values, enumFilters, sort, page, size) {
    const data = {
      page: integer(page, 'Страница', 1),
      size: integer(size, 'Размер страницы', 1, 100),
      sort: sort.map(row =>
          `${row.direction === 'desc' ? '-' : ''}${row.field}`
      )
    };

    const numeric = {
      salaryMin: [1n, 2147483647n],
      salaryMax: [1n, 2147483647n],
      coordinatesXMin: [-2147483648n, 225n],
      coordinatesXMax: [-2147483648n, 225n]
    };

    for (const [key, limits] of Object.entries(numeric)) {
      if (values[key] !== '' && values[key] != null) {
        data[key] = longInteger(values[key], key, ...limits);
      }
    }

    for (const key of ['coordinatesYMin', 'coordinatesYMax']) {
      if (values[key] !== '' && values[key] != null) {
        data[key] = decimal(values[key], key);
      }
    }

    if (values.id !== '' && values.id != null) {
      data.id = longInteger(values.id, 'ID', 1n, 2147483647n);
    }

    for (const key of [
      'name',
      'personPassportID',
      'creationDateFrom',
      'creationDateTo'
    ]) {
      if (values[key] !== '' && values[key] != null) {
        data[key] = values[key];
      }
    }

    for (const [from, to] of [
      ['salaryMin', 'salaryMax'],
      ['coordinatesXMin', 'coordinatesXMax'],
      ['coordinatesYMin', 'coordinatesYMax'],
      ['creationDateFrom', 'creationDateTo']
    ]) {
      if (
          data[from] != null &&
          data[to] != null &&
          data[from] > data[to]
      ) {
        throw new Error(
            'Начало диапазона не должно превышать конец.'
        );
      }
    }

    for (const [key, filter] of Object.entries(enumFilters)) {
      if (filter.mode === 'values') {
        data[key] = filter.values;
      }
    }

    if (new Set(sort.map(row => row.field)).size !== sort.length) {
      throw new Error(
          'Поле сортировки не должно повторяться.'
      );
    }

    return data;
  }

  function baseUrl(value) {
    const url = new URL(value);

    if (
        !['https:', 'http:'].includes(url.protocol) ||
        url.username ||
        url.password ||
        url.search ||
        url.hash
    ) {
      throw new Error(
          'Укажите HTTP(S)-адрес без логина, параметров и фрагмента.'
      );
    }

    return url.href.replace(/\/+$/, '');
  }

  function errorMessage(status, detail) {
    const messages = {
      'Worker not found': 'Работник не найден.',
      'Organization not found': 'Организация не найдена.',
      'Worker or organization not found':
          'Работник или организация не найдены.',
      'name must not be empty': 'Имя не должно быть пустым.',
      'Invalid coefficient': 'Некорректный коэффициент.',
      'Invalid identifier': 'Некорректный идентификатор.',
      'Indexed salary must be between 1 and 2147483647':
          'Новая зарплата должна быть от 1 до 2147483647.',
      'Origin is not allowed':
          'Адрес сайта не разрешён в настройках сервиса.',
      'HTTPS is required': 'Требуется HTTPS.',
      'Method Not Allowed':
          'Этот HTTP-метод не поддерживается.'
    };

    if (messages[detail]) {
      return messages[detail];
    }

    if (/[а-яё]/i.test(detail || '')) {
      return detail;
    }

    const match = /^(\S+) (must be an integer|must be a finite number|is out of range|must be a string|must be an array|must be an object)$/.exec(detail || '');

    if (match) {
      const labels = {
        salary: 'Зарплата',
        'coordinates.x': 'X',
        'coordinates.y': 'Y',
        id: 'ID',
        name: 'Имя'
      };

      const reasons = {
        'must be an integer': 'требуется целое число',
        'must be a finite number': 'требуется конечное число',
        'is out of range': 'значение вне допустимого диапазона',
        'must be a string': 'требуется строка',
        'must be an array': 'требуется массив',
        'must be an object': 'требуется объект'
      };

      return `${labels[match[1]] || match[1]}: ${reasons[match[2]]}.`;
    }

    return ({
      400: 'Некорректный запрос.',
      401: 'Доступ не разрешён.',
      403: 'Доступ запрещён.',
      404: 'Ресурс не найден.',
      405: 'Этот HTTP-метод не поддерживается.',
      409: 'Данные изменились другим запросом. Повторите операцию.',
      415: 'Неподдерживаемый формат данных.',
      422: 'Данные нарушают ограничения полей.',
      500: 'Внутренняя ошибка сервиса.',
      503: 'Сервис временно недоступен.'
    })[status] || 'Ошибка сервера.';
  }

  const api = {
    DEFAULTS,
    ENUMS,
    FIELDS,
    integer,
    decimal,
    longInteger,
    int64,
    stringify,
    parse,
    workerPayload,
    searchPayload,
    baseUrl,
    errorMessage
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  } else {
    root.WorkerCore = api;
  }

})(typeof globalThis !== 'undefined' ? globalThis : this);
