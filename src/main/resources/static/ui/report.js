// Trang Tong quan (UC-20) va Nhat ky tai khoan (UC-21), chi danh cho ADMIN.
import { api } from './api.js';
import { dailyChart } from './chart.js';
import { accountNumber, alertBox, dateTime, h, money, monthsSince, pageOf, pager, plainDate, statusBadge } from './dom.js';
import { icon } from './icons.js';
import { messageOf } from './messages.js';
import { uncertainNotice } from './money-order.js';
import { go, load, show } from './view.js';

export const kpi = (name, label, value, note, kind = '') => h('div', { class: `card kpi ${kind}` },
  h('span', { class: 'kpi-icon' }, icon(name)),
  h('div', {}, h('p', { class: 'kpi-label' }, label), h('p', { class: 'kpi-value num' }, value), h('p', { class: 'hint' }, note)));

/** Phan trang tu tai du lieu: loi thi chi phan do bao loi, tai lai thi giu noi dung cu cho toi khi co moi. */
function panel(fetchData, view) {
  let turn = 0;
  const box = h('div', { class: 'panel' }, h('p', { class: 'loading', role: 'status' }, 'Đang tải…'));
  async function refresh() {
    turn += 1;
    const mine = turn;
    box.setAttribute('aria-busy', 'true');
    try {
      const data = await fetchData();
      if (mine === turn) box.replaceChildren(...view(data));
    } catch (e) {
      if (!e.code) throw e;
      if (mine === turn) {
        box.replaceChildren(alertBox(messageOf(e)), h('div', { class: 'actions' },
          h('button', { class: 'btn', type: 'button', onclick: refresh }, 'Thử lại')));
      }
    } finally {
      if (mine === turn) box.removeAttribute('aria-busy');
    }
  }
  refresh();
  return { box, refresh };
}

// ---------- Tong quan (UC-20) ----------

export function overviewScreen() {
  let days = 7;
  const overview = panel(() => api.overview(days), (data) => {
    const today = data.daily.at(-1);
    const total = (name, label, { count, amount }) =>
      kpi(name, label, money(amount), count === 0 ? 'Chưa có giao dịch' : `${count} giao dịch`, 'kpi-wide');
    const range = h('select', {
      id: 'days', async onchange(event) {
        days = Number(event.target.value);
        await overview.refresh();
        overview.box.querySelector('#days')?.focus();
      },
    }, [7, 30].map((n) => h('option', { value: n, selected: n === data.daily.length }, `${n} ngày qua`)));
    return [
      h('section', { class: 'kpis overview', 'aria-label': 'Toàn hệ thống' },
        kpi('wallet', 'Tổng số dư', money(data.totalBalance), 'Gồm cả tài khoản bị khóa', 'kpi-wide'),
        kpi('users', 'Khách hàng', String(data.customerCount), h('a', { href: '#/customers' }, 'Xem danh sách')),
        kpi('chip', 'Tài khoản hoạt động', String(data.accounts.active),
          `${data.accounts.locked} bị khóa · ${data.accounts.closed} đã đóng`)),
      h('h2', {}, `Hôm nay, ${plainDate(today.date)}`),
      h('section', { class: 'kpis overview', 'aria-label': 'Giao dịch hôm nay' },
        total('moneyIn', 'Nạp tiền', today.deposits), total('moneyOut', 'Rút tiền', today.withdrawals),
        total('transfer', 'Chuyển tiền', today.transfers)),
      h('section', { class: 'card stack' }, h('div', { class: 'toolbar' }, h('h2', {}, 'Giao dịch theo ngày'),
        h('div', { class: 'filter' }, h('label', { for: 'days' }, 'Thời gian'), range)), ...dailyChart(data.daily)),
    ];
  });
  const logs = panel(() => api.statusLogs('', 0, 5), (result) => [result.items.length === 0
    ? h('p', { class: 'hint' }, 'Chưa có lần khóa, mở khóa hay đóng tài khoản nào.')
    : h('ul', { class: 'entries' }, result.items.map(logRow))]);
  show('Tổng quan', uncertainNotice(), overview.box, h('section', { class: 'card stack recent' },
    h('div', { class: 'toolbar' }, h('h2', {}, 'Nhật ký tài khoản gần đây'), h('a', { href: '#/logs' }, 'Xem tất cả')), logs.box));
}

// ---------- Nhat ky tai khoan (UC-21) ----------

const CHANGE = {
  LOCKED: ['lock', 'Khóa tài khoản', 'log-locked'],
  ACTIVE: ['unlock', 'Mở khóa tài khoản', 'entry-in'],
  CLOSED: ['close', 'Đóng tài khoản', 'entry-out'],
};

function logRow(log) {
  const [name, title, kind] = CHANGE[log.newStatus];
  return h('li', {}, h('a', { href: `#/accounts/${log.accountId}` },
    h('span', { class: `entry-icon ${kind}` }, icon(name)),
    h('span', { class: 'entry-main' }, h('strong', { class: 'num' }, `${title} ${accountNumber(log.accountNumber)}`),
      h('span', {}, log.customerName), h('span', { class: 'entry-note muted' }, `Lý do: ${log.reason}`),
      h('span', { class: 'log-meta' }, h('time', { datetime: log.changedAt }, dateTime(log.changedAt)), ` · ${log.changedBy}`)),
    h('span', { class: 'log-status' }, statusBadge(log.oldStatus), icon('arrowRight'), statusBadge(log.newStatus))));
}

/** 12 thang gan nhat; nhat ky cu hon van xem duoc khi chon "Tat ca". */
function recentMonths() {
  const first = new Date();
  first.setDate(1);
  first.setMonth(first.getMonth() - 11);
  return monthsSince(first);
}

export function logsScreen(query) {
  const month = query.get('month') || '';
  const page = pageOf(query);
  const to = (m, p) => `#/logs?${new URLSearchParams({ ...(m && { month: m }), page: p })}`;
  return load('Nhật ký tài khoản', () => api.statusLogs(month, page), (result) => {
    const months = recentMonths();
    if (month && !months.includes(month)) months.push(month);
    show('Nhật ký tài khoản', h('p', { class: 'muted' }, 'Các lần khóa, mở khóa và đóng tài khoản của khách.'),
      h('div', { class: 'filter' }, h('label', { for: 'month' }, 'Thời gian'),
        h('select', { id: 'month', onchange: (e) => go(to(e.target.value, 0)) }, h('option', { value: '' }, 'Tất cả'),
          months.map((m) => h('option', { value: m, selected: m === month }, `Tháng ${m.slice(5)}/${m.slice(0, 4)}`)))),
      result.items.length === 0
        ? h('section', { class: 'card empty' }, h('h2', {}, 'Không có nhật ký'),
          h('p', {}, month ? 'Tháng này không có tài khoản nào đổi trạng thái.' : 'Chưa có tài khoản nào đổi trạng thái.'))
        : h('ul', { class: 'card entries' }, result.items.map(logRow)),
      pager(page, result.totalPages, (p) => to(month, p), 'Mới hơn', 'Cũ hơn'));
  });
}
