// Man hinh cua CUSTOMER: tai khoan cua toi (UC-19) va chuyen tien (UC-08). Danh ba nam o recipients.js.
import { accountCard, allBalancesButton, balanceText, withBalance } from './account-card.js';
import { api } from './api.js';
import {
  accountNumber, alertBox, AMOUNT_ERROR, amountField, field, form, h, invalid, parseAmount,
} from './dom.js';
import { entryRow, historyScreen, transactionScreen } from './history.js';
import { messageOf } from './messages.js';
import { confirmOrder, hasUncertainOrder, uncertainNotice, uncertainScreen } from './money-order.js';
import { recipientField, recipientsScreen } from './recipients.js';
import { currentScreen, load, show } from './view.js';

const RECENT = 5;
const activeOnly = (accounts) => accounts.filter((a) => a.status === 'ACTIVE');

export function customerScreen(path, query) {
  const match = path.match(/^\/(accounts|transactions)\/(\d+)$/);
  if (match) return match[1] === 'accounts' ? historyScreen(match[2], query) : transactionScreen(match[2]);
  if (/^\/(transfer|order)$/.test(path) && hasUncertainOrder()) return uncertainScreen();
  if (path === '/transfer') {
    return load('Chuyển tiền', api.myAccounts, (accounts) => transferForm(activeOnly(accounts),
      { fromAccountId: Number(query.get('from')), toAccountNumber: query.get('to') }));
  }
  if (path === '/recipients') return recipientsScreen(query);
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
      h('section', { class: 'card total' }, h('p', { class: 'muted' }, 'Tổng số dư'),
        h('p', { class: 'total-amount num' }, balanceText(total), allBalancesButton())),
      h('ul', { class: 'accounts' }, accounts.map((account) => accountCard(account, {
        hideable: true,
        actions: [h('a', { class: 'btn', href: `#/accounts/${account.id}` }, 'Lịch sử'),
          account.status === 'ACTIVE' && h('a', { class: 'btn', href: `#/transfer?from=${account.id}` }, 'Chuyển tiền')],
      }))),
      h('div', { class: 'bento' }, quickTransfer(activeOnly(accounts)), recentPanel(accounts.filter((a) => a.status !== 'CLOSED'))));
  });
}

function quickTransfer(accounts) {
  const heading = h('h2', {}, 'Chuyển tiền nhanh');
  if (hasUncertainOrder()) {
    return h('section', { class: 'card stack' }, heading, h('p', { class: 'muted' },
      'Hãy kiểm tra lệnh chưa rõ kết quả trước khi tạo lệnh mới.'),
    h('div', { class: 'actions' }, h('a', { class: 'btn btn-primary', href: '#/order' }, 'Kiểm tra lệnh này')));
  }
  if (accounts.length === 0) {
    return h('section', { class: 'card stack' }, heading, h('p', { class: 'muted' }, 'Bạn cần ít nhất một tài khoản đang hoạt động.'));
  }
  return h('section', { class: 'card stack' }, heading, transferFields(accounts, {}));
}

/** API chi co lich su cua tung tai khoan, nen tron cac giao dich moi nhat cua moi tai khoan chua dong (toi da 3). */
function recentPanel(accounts) {
  const body = h('div', { class: 'recent' });
  const fill = async () => {
    body.replaceChildren(h('p', { class: 'loading', role: 'status' }, 'Đang tải…'));
    try {
      const histories = await Promise.all(accounts.map(async (account) =>
        (await api.recent(account.id, RECENT)).items.map((item) => ({ item, account }))));
      const latest = histories.flat().sort((a, b) => b.item.transactionId - a.item.transactionId).slice(0, RECENT);
      body.replaceChildren(latest.length === 0
        ? h('p', { class: 'muted' }, 'Chưa có giao dịch nào.')
        : h('ul', { class: 'entries' }, latest.map(({ item, account }) => entryRow(item, account))));
    } catch (e) {
      if (!e.code) throw e;
      body.replaceChildren(alertBox(messageOf(e)),
        h('div', { class: 'actions' }, h('button', { class: 'btn', type: 'button', onclick: fill }, 'Thử lại')));
    }
  };
  fill();
  return h('section', { class: 'card stack' }, h('h2', {}, 'Giao dịch gần đây'), body);
}

function transferForm(accounts, draft, error) {
  if (accounts.length === 0) {
    show('Chuyển tiền', h('section', { class: 'card empty' }, h('h2', {}, 'Không có tài khoản nào chuyển được tiền'),
      h('p', {}, 'Bạn cần ít nhất một tài khoản đang hoạt động.')));
    return;
  }
  show('Chuyển tiền', h('section', { class: 'card narrow' }, error && alertBox(error), transferFields(accounts, draft)));
}

function transferFields(accounts, draft) {
  const from = h('select', { id: 'from' }, accounts.map((a) => withBalance(
    h('option', { value: a.id, selected: a.id === draft.fromAccountId }), a.balance,
    (balance) => `${accountNumber(a.accountNumber)} · ${balance}`)));
  const to = recipientField(draft.toAccountNumber, true);
  const amount = amountField(draft.amount, 'Miễn phí. Tối đa 50.000.000 ₫ mỗi ngày từ một tài khoản.');
  const description = h('input', { id: 'description', maxlength: 255, autocomplete: 'off', value: draft.description || '' });
  return form([
    field('Từ tài khoản', from),
    to.node,
    ...amount.nodes,
    field('Nội dung (không bắt buộc)', description),
  ], 'Tiếp tục', async () => {
    const source = accounts.find((a) => a.id === Number(from.value));
    const text = description.value.trim() || null;
    const mine = currentScreen();
    const value = parseAmount(amount.input.value);
    const { number, maskedName } = await to.resolve();
    // Khach da sang man hinh khac trong luc tra ten
    if (mine !== currentScreen()) return;
    if (number === source.accountNumber) throw invalid(messageOf({ code: 'SAME_ACCOUNT_TRANSFER' }));
    if (!value) throw invalid(AMOUNT_ERROR);
    const body = {
      fromAccountId: source.id, toAccountNumber: number, amount: value, description: text,
    };
    // Tu trang chinh thi doi dia chi, de link ve "#/" sau khi xong van chuyen duoc man hinh
    if (!location.hash.startsWith('#/transfer')) window.history.pushState(null, '', '#/transfer');
    confirmOrder({
      kind: 'transfer', path: '/transfers', body, amount: value, accountId: source.id, again: '#/transfer',
      back: { href: '#/', text: 'Về danh sách tài khoản' },
      rows: [
        ['Từ tài khoản', accountNumber(source.accountNumber), true],
        ['Người nhận', maskedName],
        ['Đến tài khoản', accountNumber(number), true],
        body.description && ['Nội dung', body.description],
        ['Phí', 'Miễn phí'],
      ].filter(Boolean),
    }, 'Hãy kiểm tra tên và số tài khoản người nhận, vì chuyển xong không tự hủy được.',
    (e) => transferForm(accounts, body, e));
  });
}
