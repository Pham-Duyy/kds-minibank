// Man hinh cua CUSTOMER: tai khoan cua toi (UC-19) va chuyen tien (UC-08).
import { api } from './api.js';
import {
  accountNumber, alertBox, AMOUNT_ERROR, amountField, field, form, h, invalid, money, parseAmount, statusBadge,
} from './dom.js';
import { historyScreen, transactionScreen } from './history.js';
import { messageOf } from './messages.js';
import { confirmOrder, hasUncertainOrder, uncertainNotice, uncertainScreen } from './money-order.js';
import { load, show } from './view.js';

export function customerScreen(path, query) {
  const match = path.match(/^\/(accounts|transactions)\/(\d+)$/);
  if (match) return match[1] === 'accounts' ? historyScreen(match[2], query) : transactionScreen(match[2]);
  if (/^\/(transfer|order)$/.test(path) && hasUncertainOrder()) return uncertainScreen();
  if (path === '/transfer') {
    return load('Chuyển tiền', api.myAccounts, (accounts) => transferForm(accounts.filter((a) => a.status === 'ACTIVE'),
      { fromAccountId: Number(query.get('from')) }));
  }
  return accountsScreen();
}

function accountsScreen() {
  return load('Tài khoản của tôi', api.myAccounts, (accounts) => {
    if (accounts.length === 0) {
      show('Tài khoản của tôi', h('section', { class: 'card empty' }, h('h2', {}, 'Bạn chưa có tài khoản nào'),
        h('p', {}, 'Hãy đến quầy MiniBank để mở tài khoản thanh toán.')));
      return;
    }
    const total = accounts.reduce((sum, account) => sum + account.balance, 0);
    show('Tài khoản của tôi', uncertainNotice(),
      h('section', { class: 'total' }, h('p', {}, 'Tổng số dư'), h('p', { class: 'total-amount num' }, money(total))),
      h('ul', { class: 'accounts' }, accounts.map((account) => h('li', { class: 'card account' },
        h('div', { class: 'account-head' }, h('span', { class: 'num account-number' }, accountNumber(account.accountNumber)),
          statusBadge(account.status)),
        h('p', { class: 'account-balance num' }, money(account.balance)),
        h('div', { class: 'actions' },
          h('a', { class: 'btn', href: `#/accounts/${account.id}` }, 'Lịch sử'),
          account.status === 'ACTIVE' && h('a', { class: 'btn btn-primary', href: `#/transfer?from=${account.id}` }, 'Chuyển tiền'))))));
  });
}

function transferForm(accounts, draft, error) {
  if (accounts.length === 0) {
    show('Chuyển tiền', h('section', { class: 'card empty' }, h('h2', {}, 'Không có tài khoản nào chuyển được tiền'),
      h('p', {}, 'Bạn cần ít nhất một tài khoản đang hoạt động.')));
    return;
  }
  const from = h('select', { id: 'from' }, accounts.map((a) =>
    h('option', { value: a.id, selected: a.id === draft.fromAccountId }, `${accountNumber(a.accountNumber)} · ${money(a.balance)}`)));
  const to = h('input', { id: 'to', class: 'num', inputmode: 'numeric', autocomplete: 'off', value: draft.toAccountNumber || '' });
  const amount = amountField(draft.amount, 'Miễn phí. Tối đa 50.000.000 ₫ mỗi ngày từ một tài khoản.');
  const description = h('input', { id: 'description', maxlength: 255, autocomplete: 'off', value: draft.description || '' });
  show('Chuyển tiền', h('section', { class: 'card narrow' }, error && alertBox(error), form([
    field('Từ tài khoản', from),
    field('Số tài khoản nhận', to, '10 chữ số, tài khoản MiniBank.'),
    ...amount.nodes,
    field('Nội dung (không bắt buộc)', description),
  ], 'Tiếp tục', async () => {
    const source = accounts.find((a) => a.id === Number(from.value));
    const number = to.value.replace(/\s/g, '');
    const value = parseAmount(amount.input.value);
    if (!/^\d{10}$/.test(number)) throw invalid('Số tài khoản nhận phải có đúng 10 chữ số.');
    if (number === source.accountNumber) throw invalid(messageOf({ code: 'SAME_ACCOUNT_TRANSFER' }));
    if (!value) throw invalid(AMOUNT_ERROR);
    const body = {
      fromAccountId: source.id, toAccountNumber: number, amount: value, description: description.value.trim() || null,
    };
    confirmOrder({
      kind: 'transfer', path: '/transfers', body, amount: value, accountId: source.id, again: '#/transfer',
      back: { href: '#/', text: 'Về danh sách tài khoản' },
      rows: [
        ['Từ tài khoản', accountNumber(source.accountNumber), true],
        ['Đến tài khoản', accountNumber(number), true],
        body.description && ['Nội dung', body.description],
        ['Phí', 'Miễn phí'],
      ].filter(Boolean),
    }, 'MiniBank không hiện tên người nhận. Hãy kiểm tra kỹ số tài khoản, vì chuyển xong không tự hủy được.',
    (e) => transferForm(accounts, body, e));
  })));
}
