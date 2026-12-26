// Lenh tien (nap, rut, chuyen): xac nhan, gui, va thu lai an toan khi mat ket noi (BR-08).
import { balanceText } from './account-card.js';
import { api, pendingOrder, savePendingOrder, session } from './api.js';
import { alertBox, confirmDialog, dateTime, details, form, h, money } from './dom.js';
import { messageOf } from './messages.js';
import { saveRecipientPanel } from './recipients.js';
import { currentScreen, go, show } from './view.js';

const KINDS = {
  transfer: { action: 'Chuyển tiền', again: 'Chuyển lệnh khác' },
  deposit: { action: 'Nạp tiền', again: 'Nạp tiếp' },
  withdrawal: { action: 'Rút tiền', again: 'Rút tiếp' },
};

const summary = (order) => [h('p', { class: 'detail-amount num' }, money(order.amount)), details(order.rows)];

/**
 * order: { kind, path, body, amount, rows, accountId, again, back: { href, text } }.
 * edit(loi) mo lai form voi du lieu da nhap.
 */
export function confirmOrder(draft, warning, edit) {
  const mine = currentScreen();
  const { action } = KINDS[draft.kind];
  // Moi lenh mot key. Gui lai cung lenh dung lai key nay nen khong bao gio bi tinh tien hai lan
  const order = { ...draft, username: session().username, key: crypto.randomUUID() };
  const back = h('button', { class: 'btn', type: 'button', onclick: () => edit() }, 'Sửa lại');
  show(`Xác nhận ${action.toLowerCase()}`, h('section', { class: 'card narrow' }, summary(order), alertBox(warning, 'warning'),
    form([], action, async () => {
      back.disabled = true;
      await send(order, mine, (e) => edit(messageOf(e)));
    }), back));
}

/** Loi nghiep vu nghia la chac chan chua thuc hien; mat mang, qua gio, loi 5xx thi chua biet. */
async function send(order, mine, rejected) {
  // Ghi truoc khi gui: tab bi tai lai giua chung van con key de thu lai
  savePendingOrder({ ...order, uncertain: true });
  try {
    const result = await api.order(order.path, order.key, order.body);
    savePendingOrder(null);
    if (mine === currentScreen()) successScreen(result, order);
  } catch (e) {
    if (!e.code) throw e;
    // 401 da dua ve man hinh dang nhap; lenh van duoc giu de thu lai sau khi dang nhap
    if (e.uncertain) {
      if (mine === currentScreen() && session()) uncertainScreen();
      return;
    }
    savePendingOrder(null);
    if (mine === currentScreen()) rejected(e);
  }
}

function successScreen(result, order) {
  show(`${KINDS[order.kind].action} thành công`, h('section', { class: 'card narrow' },
    h('p', { class: 'detail-amount num' }, money(result.amount)),
    details([...order.rows, ['Số dư sau giao dịch', balanceText(result.balanceAfter), true],
      ['Thời gian', dateTime(result.createdAt), true], ['Mã giao dịch', String(result.transactionId), true]]),
    order.kind === 'transfer' && saveRecipientPanel(order.body.toAccountNumber),
    h('div', { class: 'actions' }, h('a', { class: 'btn btn-primary', href: order.back.href }, order.back.text),
      h('button', { class: 'btn', type: 'button', onclick: () => go(order.again) }, KINDS[order.kind].again))));
}

/** Chua ro ket qua thi khong cho tao lenh moi, de khong tinh tien hai lan. */
export const hasUncertainOrder = () => Boolean(pendingOrder()?.uncertain);

export const uncertainNotice = () => hasUncertainOrder() && h('p', { class: 'alert alert-warning', role: 'status' },
  'Có một lệnh tiền chưa rõ kết quả. ', h('a', { href: '#/order' }, 'Kiểm tra lệnh này'));

export function uncertainScreen() {
  const mine = currentScreen();
  const order = pendingOrder();
  show('Chưa rõ kết quả', h('section', { class: 'card narrow' },
    alertBox(`Chưa nhận được trả lời từ MiniBank nên chưa biết lệnh ${KINDS[order.kind].action.toLowerCase()} này đã thực hiện hay chưa. Bấm Thử lại là an toàn: lệnh chỉ được tính một lần.`, 'warning'),
    summary(order),
    form([], 'Thử lại', () => send(order, mine, (e) => {
      show('Lệnh chưa được thực hiện', h('section', { class: 'card narrow' }, alertBox(messageOf(e)),
        h('p', {}, 'Số dư không thay đổi vì lệnh này.'),
        h('div', { class: 'actions' }, h('a', { class: 'btn', href: order.back.href }, order.back.text),
          h('button', { class: 'btn btn-primary', type: 'button', onclick: () => go(order.again) }, 'Tạo lệnh mới'))));
    })),
    h('div', { class: 'actions' },
      h('a', { class: 'btn', href: `#/accounts/${order.accountId}` }, 'Xem lịch sử tài khoản'),
      h('button', {
        class: 'btn btn-quiet', type: 'button', async onclick() {
          if (await confirmDialog('Bỏ lệnh này?', 'Chỉ bỏ khi bạn đã xem lịch sử và biết chắc lệnh đã thực hiện hay chưa.', 'Bỏ lệnh')) {
            savePendingOrder(null);
            go(order.back.href);
          }
        },
      }, 'Bỏ lệnh này'))));
}
