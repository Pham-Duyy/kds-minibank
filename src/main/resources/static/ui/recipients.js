// Nguoi nhan cua CUSTOMER: tra ten theo so tai khoan (UC-22) va danh ba (UC-23).
import { api } from './api.js';
import { accountNumber, alertBox, avatar, confirmDialog, field, form, h, invalid, pageOf, pager } from './dom.js';
import { icon } from './icons.js';
import { messageOf } from './messages.js';
import { currentScreen, go, load, render, setFlash, show } from './view.js';

/**
 * O nhap so tai khoan nhan, tu tra ten khi du 10 chu so.
 * resolve() tra { number, maskedName } cua dung so dang nhap, hoac nem loi neu chua biet ten.
 */
export function recipientField(value, picker) {
  const status = h('p', { class: 'recipient-name', role: 'status' });
  const input = h('input', { id: 'to', class: 'num', inputmode: 'numeric', autocomplete: 'off', value: value || '', oninput: changed });
  const current = () => input.value.replace(/\s/g, '');
  let found = null;
  /** Tang moi lan so thay doi hoac tra lai: cau tra loi den muon cua so cu bi bo qua. */
  let turn = 0;

  function accept(recipient) {
    turn += 1;
    found = recipient;
    status.replaceChildren(icon('check'), h('strong', {}, recipient.maskedName));
  }

  async function resolve() {
    const number = current();
    if (!/^\d{10}$/.test(number)) throw invalid('Số tài khoản nhận phải có đúng 10 chữ số.');
    if (found?.number === number) return found;
    turn += 1;
    const mine = turn;
    status.replaceChildren('Đang tra tên người nhận…');
    try {
      const recipient = { number, maskedName: (await api.lookupRecipient(number)).maskedName };
      if (mine === turn) accept(recipient);
      return recipient;
    } catch (e) {
      if (mine === turn) status.replaceChildren(h('span', { class: 'bad' }, messageOf(e)));
      throw e;
    }
  }

  function changed() {
    turn += 1;
    found = null;
    status.replaceChildren();
    // Loi da hien trong status
    if (/^\d{10}$/.test(current())) resolve().catch(() => {});
  }

  const node = h('div', { class: 'recipient' }, field('Số tài khoản nhận', input, '10 chữ số, tài khoản MiniBank.'), status,
    picker && h('button', {
      class: 'btn', type: 'button', async onclick() {
        const chosen = await pickRecipient();
        if (!chosen) return;
        input.value = chosen.accountNumber;
        accept({ number: chosen.accountNumber, maskedName: chosen.maskedName });
      },
    }, icon('contacts'), 'Chọn từ danh bạ'));
  if (value) changed();
  return { node, resolve };
}

/** Tra nguoi nhan da chon; dong hop thoai thi tra null. */
function pickRecipient() {
  return new Promise((resolve) => {
    const finish = (recipient) => {
      dialog.remove();
      resolve(recipient);
    };
    const list = h('div', { class: 'picker' }, h('p', { class: 'loading', role: 'status' }, 'Đang tải…'));
    const dialog = h('dialog', { 'aria-labelledby': 'dialog-title', onclose: () => finish(null) },
      h('h2', { id: 'dialog-title' }, 'Chọn người nhận'), list,
      h('div', { class: 'actions' }, h('button', { class: 'btn', type: 'button', onclick: () => finish(null) }, 'Đóng')));
    document.body.append(dialog);
    dialog.showModal();
    api.allRecipients().then((recipients) => {
      list.replaceChildren(...(recipients.length === 0
        ? [h('p', { class: 'muted' }, 'Danh bạ đang trống. Bạn có thể lưu người nhận sau khi chuyển tiền xong.')]
        : recipients.map((r) => h('button', { class: 'picker-item', type: 'button', onclick: () => finish(r) },
          avatar(r.nickname, r.id), person(r)))));
    }).catch((e) => {
      // Het phien: man hinh dang nhap da hien, khong duoc de hop thoai che mat
      if (e.code === 'UNAUTHENTICATED') finish(null);
      else list.replaceChildren(alertBox(messageOf(e)));
    });
  });
}

const person = (r) => h('span', { class: 'entry-main' }, h('strong', { class: 'person' }, r.nickname),
  h('span', { class: 'muted num' }, `${r.maskedName} · ${accountNumber(r.accountNumber)}`));

const nicknameInput = () => h('input', { id: 'nickname', maxlength: 50, autocomplete: 'off' });

function nicknameOf(input) {
  const nickname = input.value.trim();
  if (!nickname) throw invalid('Hãy nhập tên gợi nhớ.');
  return nickname;
}

/** API nay khong co Idempotency-Key: chua ro ket qua thi khong tu gui lai, de khach xem danh ba. */
async function save(number, nickname) {
  try {
    await api.saveRecipient(number, nickname);
  } catch (e) {
    if (e.uncertain && e.code !== 'UNAUTHENTICATED') {
      throw invalid('Chưa rõ đã lưu được hay chưa. Hãy xem lại trang Người nhận trước khi lưu lại.');
    }
    throw e;
  }
}

export function recipientsScreen(query) {
  const page = pageOf(query);
  return load('Người nhận', () => api.recipients(page), (result) => {
    const to = recipientField('', false);
    const nickname = nicknameInput();
    show('Người nhận', h('div', { class: 'bento' },
      h('div', { class: 'stack' }, result.items.length === 0
        ? h('section', { class: 'card empty' }, h('h2', {}, 'Danh bạ đang trống'),
          h('p', {}, 'Lưu người bạn hay chuyển tiền để lần sau không phải nhập lại số tài khoản.'))
        : h('ul', { class: 'card people' }, result.items.map(recipientRow)),
      pager(page, result.totalPages, (p) => `#/recipients?page=${p}`)),
      h('section', { class: 'card stack' }, h('h2', {}, 'Thêm người nhận'),
        form([to.node, field('Tên gợi nhớ', nickname, 'Chỉ mình bạn thấy tên này.')], 'Lưu người nhận', async () => {
          const mine = currentScreen();
          const name = nicknameOf(nickname);
          const { number } = await to.resolve();
          await save(number, name);
          if (mine !== currentScreen()) return;
          setFlash(`Đã lưu ${name} vào danh bạ.`);
          render();
        }))));
  });
}

const recipientRow = (r) => h('li', {}, avatar(r.nickname, r.id), person(r), h('div', { class: 'actions' },
  h('a', { class: 'btn', href: `#/transfer?to=${r.accountNumber}` }, 'Chuyển tiền'),
  h('button', {
    class: 'btn btn-quiet', type: 'button', 'aria-label': `Xóa ${r.nickname}`, async onclick(event) {
      if (!await confirmDialog('Xóa người nhận này?', `${r.nickname} sẽ bị xóa khỏi danh bạ. Các giao dịch đã chuyển không bị ảnh hưởng.`, 'Xóa')) return;
      const mine = currentScreen();
      event.target.disabled = true;
      try {
        await api.deleteRecipient(r.id);
        if (mine === currentScreen()) setFlash(`Đã xóa ${r.nickname} khỏi danh bạ.`);
      } catch (e) {
        if (!e.code) throw e;
        if (mine === currentScreen()) setFlash(messageOf(e), 'error');
      }
      // Ve trang dau: trang dang xem co the vua het nguoi
      if (mine === currentScreen()) go('#/recipients');
    },
  }, 'Xóa')));

/** Nut luu nguoi nhan sau khi chuyen tien xong; de trong neu da co trong danh ba hoac khong tai duoc danh ba. */
export function saveRecipientPanel(number) {
  const panel = h('div', { class: 'save-recipient' });
  api.allRecipients().then((recipients) => {
    if (recipients.some((r) => r.accountNumber === number)) return;
    panel.replaceChildren(h('button', {
      class: 'btn', type: 'button', onclick() {
        const nickname = nicknameInput();
        panel.replaceChildren(form([field('Tên gợi nhớ', nickname, 'Chỉ mình bạn thấy tên này.')], 'Lưu vào danh bạ', async () => {
          const name = nicknameOf(nickname);
          await save(number, name);
          panel.replaceChildren(alertBox(`Đã lưu ${name} vào danh bạ.`, 'success'));
        }));
        nickname.focus();
      },
    }, icon('userPlus'), 'Lưu người nhận'));
  }).catch(() => {});
  return panel;
}
