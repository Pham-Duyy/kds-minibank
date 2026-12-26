// Bieu do cot nap, rut, chuyen theo ngay (UC-20): ve SVG bang createElementNS, kem bang so lieu.
import { h, money, plainDate } from './dom.js';

const NS = 'http://www.w3.org/2000/svg';
const HEIGHT = 240;
const TOP = 12;
const BOTTOM = 28;
const AXIS = 64;
/** Mau gan voi loai giao dich; da kiem tra phan biet duoc khi mu mau. */
const SERIES = [['deposits', 'Nạp'], ['withdrawals', 'Rút'], ['transfers', 'Chuyển']];

function s(tag, attributes, ...children) {
  const node = document.createElementNS(NS, tag);
  for (const [name, value] of Object.entries(attributes)) node.setAttribute(name, value);
  node.append(...children);
  return node;
}

const shortDate = (date) => plainDate(date).slice(0, 5);

/** 1500000 thanh "1,5 tr". Chi dung cho truc; so chinh xac nam o chu giai va bang. */
function compact(value) {
  const [unit, name] = [[1e9, ' tỷ'], [1e6, ' tr'], [1e3, 'k']].find(([size]) => value >= size) || [1, ''];
  return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 }).format(value / unit) + name;
}

/** Cac moc tron 1, 2, 5 x 10^n, tu 0 toi it nhat max. */
function ticks(max) {
  const power = 10 ** Math.floor(Math.log10(max / 4));
  const step = Math.max(1, [1, 2, 5, 10].map((n) => n * power).find((n) => n * 4 >= max));
  return Array.from({ length: Math.ceil(max / step) + 1 }, (_, i) => i * step);
}

/** Cot vuong o chan, bo goc o dau. Giao dich nho van thay duoc: cao it nhat 2px. */
function column(x, width, height, series) {
  const base = HEIGHT - BOTTOM;
  const tall = Math.max(2, height);
  const r = Math.min(4, width / 2, tall);
  return s('path', {
    class: `series-${series}`,
    d: `M${x} ${base}v${r - tall}a${r} ${r} 0 0 1 ${r} ${-r}h${width - 2 * r}a${r} ${r} 0 0 1 ${r} ${r}v${tall - r}z`,
  });
}

function plot(daily, width, select) {
  const marks = ticks(Math.max(...daily.flatMap((day) => SERIES.map(([key]) => day[key].amount))));
  const y = (value) => HEIGHT - BOTTOM - (value / marks.at(-1)) * (HEIGHT - TOP - BOTTOM);
  const band = width / daily.length;
  const bar = Math.min(24, Math.floor((band * 0.72 - 4) / 3));
  const left = (band - bar * 3 - 4) / 2;
  const labelEvery = Math.ceil(46 / band);
  const axis = s('svg', { width: AXIS, height: HEIGHT, class: 'chart-axis' }, ...marks.map((mark) =>
    s('text', { x: AXIS - 8, y: y(mark) + 4, 'text-anchor': 'end' }, compact(mark))));
  const days = daily.map((day, i) => s('g', { class: 'chart-day' },
    s('rect', { class: 'chart-hit', x: i * band, y: 0, width: band, height: HEIGHT }),
    ...SERIES.flatMap(([key], n) => (day[key].amount === 0 ? []
      : [column(i * band + left + n * (bar + 2), bar, HEIGHT - BOTTOM - y(day[key].amount), n)])),
    ...((daily.length - 1 - i) % labelEvery === 0
      ? [s('text', { x: Math.min((i + 0.5) * band, width - 18), y: HEIGHT - 8, 'text-anchor': 'middle' }, shortDate(day.date))] : [])));
  days.forEach((day, i) => {
    day.addEventListener('pointerenter', () => select(i));
    day.addEventListener('click', () => select(i));
  });
  return {
    axis,
    days,
    body: s('svg', { width, height: HEIGHT, class: 'chart-body' },
      ...marks.map((mark) => s('line', { class: 'chart-grid', x1: 0, x2: width, y1: y(mark), y2: y(mark) })), ...days),
  };
}

const table = (daily) => h('div', { class: 'table-scroll' }, h('table', { class: 'num' },
  h('thead', {}, h('tr', {}, h('th', { scope: 'col' }, 'Ngày'),
    SERIES.map(([, name]) => h('th', { scope: 'col' }, `${name} (₫)`)))),
  h('tbody', {}, [...daily].reverse().map((day) => h('tr', {}, h('th', { scope: 'row' }, plainDate(day.date)),
    SERIES.map(([key]) => h('td', {}, new Intl.NumberFormat('vi-VN').format(day[key].amount),
      day[key].count > 0 && h('span', { class: 'hint' }, `${day[key].count} giao dịch`))))))));

/** Chu giai cung la noi doc so cua ngay dang chon: re chuot, cham, hoac phim mui ten; mac dinh hom nay. */
export function dailyChart(daily) {
  const numbers = h('details', { class: 'chart-table', open: daily.length <= 7 }, h('summary', {}, 'Bảng số liệu'), table(daily));
  if (daily.every((day) => SERIES.every(([key]) => day[key].count === 0))) {
    return [h('p', { class: 'chart-empty' }, `Không có giao dịch nào trong ${daily.length} ngày qua.`), numbers];
  }
  let selected = daily.length - 1;
  let days = [];
  const date = h('strong', { class: 'num' });
  const values = SERIES.map(() => h('strong', { class: 'num' }));
  const select = (i) => {
    days[selected]?.classList.remove('selected');
    selected = Math.min(daily.length - 1, Math.max(0, i));
    days[selected]?.classList.add('selected');
    date.textContent = plainDate(daily[selected].date);
    values.forEach((value, n) => { value.textContent = money(daily[selected][SERIES[n][0]].amount); });
  };
  const legend = h('div', { class: 'chart-legend', role: 'status' }, date, SERIES.map(([, name], n) =>
    h('span', { class: 'legend-item' }, h('span', { class: `swatch swatch-${n}` }), h('span', { class: 'muted' }, name), values[n])));
  const scroller = h('div', { class: 'chart-scroll' });
  const chart = h('div', {
    class: 'chart', tabindex: 0, role: 'group',
    'aria-label': 'Biểu đồ số tiền nạp, rút, chuyển theo ngày. Dùng phím mũi tên trái, phải để chọn ngày.',
    onkeydown(event) {
      const move = { ArrowLeft: -1, ArrowRight: 1 }[event.key];
      if (!move) return;
      event.preventDefault();
      select(selected + move);
      days[selected].scrollIntoView({ block: 'nearest', inline: 'nearest' });
    },
  });
  let drawn = 0;
  new ResizeObserver(() => {
    // Man hinh hep: 30 ngay cuon ngang, moi cot van du rong de nhin va cham
    const width = Math.max(chart.clientWidth - AXIS, daily.length * 26);
    if (chart.clientWidth === 0 || width === drawn) return;
    drawn = width;
    const next = plot(daily, width, select);
    days = next.days;
    scroller.replaceChildren(next.body);
    chart.replaceChildren(next.axis, scroller);
    scroller.scrollLeft = scroller.scrollWidth;
    select(selected);
  }).observe(chart);
  select(selected);
  return [legend, chart, numbers];
}
