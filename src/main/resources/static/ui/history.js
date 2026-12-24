// Lich su va chi tiet giao dich (UC-09, UC-10), dung chung cho khach hang va nhan vien.
import { api } from './api.js';
import {
  accountNumber, dateTime, details, h, money, monthsSince, pageOf, pager, signedMoney, statusBadge,
} from './dom.js';
import { go, load, show } from './view.js';

const TYPE = { DEPOSIT: 'Nạp tiền', WITHDRAWAL: 'Rút tiền', TRANSFER: 'Chuyển tiền' };

const entryTitle = (item) => (item.type !== 'TRANSFER' ? TYPE[item.type] : item.amount > 0 ? 'Nhận chuyển khoản' : 'Chuyển tiền đi');

/** staff: { fetch(account), view(account, extra), back(account) } them phan chi danh cho nhan vien. */
export function historyScreen(accountId, query, staff) {
  const month = query.get('month') || '';
  const page = pageOf(query);
  const to = (m, p) => `#/accounts/${accountId}?${new URLSearchParams({ ...(m && { month: m }), page: p })}`;
  const fetchData = async () => {
    const [account, history] = await Promise.all([api.account(accountId), api.history(accountId, month, page)]);
    return { account, history, extra: staff && await staff.fetch(account) };
  };
  return load(staff ? 'Tài khoản' : 'Lịch sử giao dịch', fetchData, ({ account, history, extra }) => {
    const months = monthsSince(account.createdAt);
    if (month && !months.includes(month)) months.push(month);
    const picker = h('select', { id: 'month', onchange: (e) => go(to(e.target.value, 0)) },
      h('option', { value: '' }, 'Tất cả'),
      months.map((m) => h('option', { value: m, selected: m === month }, `Tháng ${m.slice(5)}/${m.slice(0, 4)}`)));
    show(staff ? 'Tài khoản' : 'Lịch sử giao dịch',
      h('section', { class: 'card summary' },
        h('div', {}, h('p', { class: 'num account-number' }, accountNumber(account.accountNumber)), statusBadge(account.status)),
        h('p', { class: 'account-balance num' }, money(account.balance))),
      ...(staff ? staff.view(account, extra) : []),
      h('div', { class: 'filter' }, h('label', { for: 'month' }, 'Thời gian'), picker),
      history.items.length === 0
        ? h('section', { class: 'card empty' }, h('h2', {}, 'Không có giao dịch'),
          h('p', {}, month ? 'Tháng này tài khoản không phát sinh giao dịch.' : 'Tài khoản chưa phát sinh giao dịch nào.'))
        : h('ul', { class: 'card entries' }, history.items.map((item) => h('li', {},
          h('a', { href: `#/transactions/${item.transactionId}` },
            h('span', { class: 'entry-main' }, h('strong', {}, entryTitle(item)),
              item.description && h('span', { class: 'entry-note' }, item.description),
              h('time', { datetime: item.createdAt }, dateTime(item.createdAt))),
            h('span', { class: 'entry-amount num' }, h('strong', { class: item.amount > 0 ? 'in' : 'out' }, signedMoney(item.amount)),
              h('span', {}, `Số dư ${money(item.balanceAfter)}`)))))),
      pager(page, history.totalPages, (p) => to(month, p), 'Mới hơn', 'Cũ hơn'),
      staff ? staff.back(account) : h('a', { class: 'back', href: '#/' }, 'Về danh sách tài khoản'));
  });
}

export function transactionScreen(transactionId) {
  return load('Chi tiết giao dịch', () => api.transaction(transactionId), (t) => {
    // Khach khong thay so du phia ben kia: API tra null
    const balance = (side) => side && side.balanceAfter !== null
      && [`Số dư ${accountNumber(side.accountNumber)} sau giao dịch`, money(side.balanceAfter), true];
    show('Chi tiết giao dịch', h('section', { class: 'card narrow' },
      h('p', { class: 'detail-type' }, TYPE[t.type]), h('p', { class: 'detail-amount num' }, money(t.amount)),
      details([
        ['Thời gian', dateTime(t.createdAt), true],
        t.from && ['Từ tài khoản', accountNumber(t.from.accountNumber), true],
        t.to && ['Đến tài khoản', accountNumber(t.to.accountNumber), true],
        t.description && ['Nội dung', t.description],
        balance(t.from), balance(t.to),
        ['Mã giao dịch', String(t.transactionId), true],
      ])),
    h('button', { class: 'back', type: 'button', onclick: () => history.back() }, 'Quay lại'));
  });
}
