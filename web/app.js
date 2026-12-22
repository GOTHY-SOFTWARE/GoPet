// Web de solo mirar: muestra un día de la misión y se actualiza sola. El código del enlace es /v/<código>.
const API = ['localhost', '127.0.0.1'].includes(location.hostname) ? 'http://127.0.0.1:8810/gopet' : 'https://api.prana-om.com/gopet';
const EVERY = 10_000;
const code = location.pathname.match(/^\/v\/([\w-]+)\/?$/)?.[1];
const $ = (id) => document.getElementById(id);

const PAW = 'M12 11.2C9.3 11.2 6.4 14.2 6.4 16.9C6.4 18.8 7.8 19.8 9.4 19.8C10.4 19.8 11.1 19.4 12 19.4C12.9 19.4 13.6 19.8 14.6 19.8C16.2 19.8 17.6 18.8 17.6 16.9C17.6 14.2 14.7 11.2 12 11.2ZM9.2 4.2A1.9 2.6 0 1 0 9.2 9.4A1.9 2.6 0 1 0 9.2 4.2ZM14.8 4.2A1.9 2.6 0 1 0 14.8 9.4A1.9 2.6 0 1 0 14.8 4.2ZM5 8.6A1.7 2.3 0 1 0 5 13.2A1.7 2.3 0 1 0 5 8.6ZM19 8.6A1.7 2.3 0 1 0 19 13.2A1.7 2.3 0 1 0 19 8.6Z';
const PAW_BOX = '0 -.275 24 24';
const KINDS = {
  walk: 'M11.5 7.5A4 4 0 1 1 3.5 7.5A4 4 0 1 1 11.5 7.5ZM10.3 10.3C14 14 10 18 14 19.5C17 20.5 18 18 18 15.5M20.3 13.2A2.3 2.3 0 1 1 15.7 13.2A2.3 2.3 0 1 1 20.3 13.2Z',
  food: 'M3.5 12H20.5L18.5 19H5.5ZM6.5 11.8C8 6 16 6 17.5 11.8',
  water: 'M12 3.5C16 8.5 18.5 11.5 18.5 14.5C18.5 22.5 5.5 22.5 5.5 14.5C5.5 11.5 8 8.5 12 3.5Z',
  medicine: 'M8.8 3.2 20.8 15.2A4 4 0 0 1 15.2 20.8L3.2 8.8A4 4 0 0 1 8.8 3.2ZM14.8 9.2 9.2 14.8',
  other: 'M12 4 14.4 9.2 20.1 9.9 15.8 13.7 17 19.4 12 16.5 7 19.4 8.2 13.7 3.9 9.9 9.6 9.2Z',
};
const MOMENTS = { morning: 'A la mañana', afternoon: 'A la tarde', evening: 'A la noche', any: 'En cualquier momento' };
const TAGS = ['#8CCBF2', '#FFA48F', '#FFD25E', '#C9B3F7', '#8FDDB8', '#E9C79B'];

let wanted = 'today';
let shown = null; // último día dibujado
let last = '';
let asked = 0;
let updated = 0; // última vez que se pudo leer
let timer;

/** Crea un elemento. El texto va siempre como texto, nunca como HTML. */
function el(tag, { className, text, ...props } = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  node.append(...children.filter(Boolean));
  return node;
}
function svg(d, box = '0 0 24 24', className = '') {
  const node = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  node.setAttribute('viewBox', box);
  node.setAttribute('aria-hidden', 'true');
  if (className) node.setAttribute('class', className);
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  path.setAttribute('d', d);
  node.append(path);
  return node;
}

const addDays = (day, n) => new Date(Date.parse(`${day}T00:00:00Z`) + n * 864e5).toISOString().slice(0, 10);
function dayName(day, today) {
  if (day === today) return 'Hoy';
  if (day === addDays(today, -1)) return 'Ayer';
  const text = new Intl.DateTimeFormat('es-AR', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' }).format(new Date(`${day}T00:00:00Z`)).replace(',', '');
  return text[0].toUpperCase() + text.slice(1);
}
const hour = (at) => new Intl.DateTimeFormat('es-AR', { hour: 'numeric', minute: '2-digit', hourCycle: 'h23' }).format(new Date(at));

// ------------------------------------------------------------ dibujo

function files(list) {
  return el('div', { className: 'files' }, ...list.map((file) => {
    const what = `${file.type === 'video' ? 'Video' : 'Foto'}${file.name ? ` de ${file.name}` : ''}`;
    return el('button', { type: 'button', ariaLabel: `Ver ${what}`, onclick: () => view(file, what) },
      file.thumb && el('img', { src: file.thumb, alt: '', loading: 'lazy' }),
      file.type === 'video' && el('span', { className: 'play' }, svg('M9 6.5 17.5 12 9 17.5Z')));
  }));
}

function task(item, fresh) {
  const done = item.done ? `${item.done.name || 'Hecha'} a las ${hour(item.done.at)}` : item.optional ? 'Si se puede' : '';
  const stamp = el('div', { className: `stamp${item.done ? ' done' : ''}${fresh ? ' new' : ''}`, role: 'img', ariaLabel: item.done ? 'Hecha' : 'Sin hacer' }, item.done && svg(PAW, PAW_BOX));
  return el('li', { className: 'task' },
    svg(KINDS[item.kind] ?? KINDS.other, undefined, 'kind'),
    el('div', {}, el('strong', { text: item.title }), el('span', { text: item.who }), done && el('span', { text: done }), item.note && el('span', { className: 'note', text: item.note })),
    stamp,
    item.media.length > 0 && files(item.media));
}

function draw(data) {
  const { done, total } = data.progress;
  const before = shown?.day === data.day ? shown.items : null;
  $('name').textContent = data.name;
  $('pets').replaceChildren(...data.pets.map((pet, i) => {
    const letter = [...pet.name.replace(/^(el|la|los|las|don|doña)\s+/i, '')][0]?.toUpperCase() ?? '?';
    const tag = el('span', { className: 'tag', text: letter, ariaHidden: 'true' });
    tag.style.setProperty('--tag', TAGS[i % TAGS.length]);
    return el('li', {}, tag, el('span', { text: pet.name }));
  }));
  $('day').textContent = dayName(data.day, data.today);
  $('prev').disabled = data.day <= data.startDay;
  $('next').disabled = data.day >= data.today;
  $('trail').replaceChildren(...Array.from({ length: total }, (_, i) => svg(PAW, PAW_BOX, i < done ? 'done' : '')));
  const text = total === 0 ? 'No hay tareas para este día.' : done === total ? 'Está todo hecho' : `${done} de ${total} hechas`;
  if ($('progress').textContent !== text) $('progress').textContent = text;
  document.title = total ? `${done}/${total} · ${data.name}` : data.name;

  const groups = new Map();
  data.items.forEach((item, i) => {
    const fresh = Boolean(item.done && before?.[i] && !before[i].done && before[i].title === item.title);
    groups.set(item.moment, [...(groups.get(item.moment) ?? []), task(item, fresh)]);
  });
  const sections = [...groups].map(([moment, tasks]) => el('section', {}, el('h3', { text: MOMENTS[moment] ?? '' }), el('ul', {}, ...tasks)));
  if (data.media.length) sections.push(el('section', {}, el('h3', { text: 'Fotos y videos del día' }), files(data.media)));
  $('list').replaceChildren(...sections);
  shown = data;
  $('message').hidden = true;
  $('page').hidden = false;
}

function view(file, what) {
  const media = file.type === 'video' ? el('video', { src: file.url, controls: true, autoplay: true, playsInline: true }) : el('img', { src: file.url, alt: what });
  $('file').replaceChildren(media);
  $('caption').textContent = what;
  $('viewer').showModal();
}
$('viewer').addEventListener('close', () => $('file').replaceChildren()); // corta el video
$('viewer').addEventListener('click', (event) => { if (event.target === $('viewer')) $('viewer').close(); });
$('close').onclick = () => $('viewer').close();

function message(title, text, retry = false) {
  $('page').hidden = true;
  $('message').hidden = false;
  $('messageTitle').textContent = title;
  $('messageText').textContent = text;
  $('retry').hidden = !retry;
  document.title = 'GoPet';
}

// ------------------------------------------------------------ datos

async function load() {
  clearTimeout(timer);
  const turn = ++asked;
  try {
    const response = await fetch(`${API}/public/${code}/days/${wanted}`, { cache: 'no-store', signal: AbortSignal.timeout(15_000) });
    const text = await response.text();
    if (turn !== asked) return; // ya se pidió otro día
    if (response.status === 404) {
      shown = null;
      last = '';
      message('Este enlace ya no sirve', 'Pedile uno nuevo a quien te lo mandó.');
      return;
    }
    if (!response.ok) throw new Error(String(response.status));
    if (text !== last) {
      draw(JSON.parse(text));
      last = text;
    }
    $('state').textContent = 'Se actualiza sola.';
  } catch {
    if (turn !== asked) return;
    if (shown) $('state').textContent = `No pude actualizar. Lo que ves es de las ${hour(updated)}. Sigo probando.`;
    else message('No pude cargar las tareas', 'Fijate si tenés internet y probá de nuevo.', true);
    timer = setTimeout(load, EVERY * 2);
    return;
  }
  updated = Date.now();
  timer = setTimeout(load, EVERY);
}

function go(days) {
  const day = addDays(shown.day, days);
  wanted = day >= shown.today ? 'today' : day;
  load();
}
$('prev').onclick = () => go(-1);
$('next').onclick = () => go(1);
$('retry').onclick = load;
// Con la pestaña tapada no se pide nada; al volver se actualiza en el momento.
document.addEventListener('visibilitychange', () => {
  if (!code || (!shown && !$('retry').hidden)) return;
  if (document.hidden) clearTimeout(timer);
  else load();
});

if (code) load();
else message('Hola, soy GoPet', 'Para ver cómo van tus mascotas, abrí el enlace que te mandaron.');
