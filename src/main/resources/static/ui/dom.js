// Tao phan tu, dinh dang du lieu, form va hop thoai. Khong biet gi ve API hay man hinh.
import { messageOf } from './messages.js';

const ZONE = 'Asia/Ho_Chi_Minh';

/** Tao phan tu. Chuoi luon thanh text node, nen du lieu nguoi dung khong bao gio thanh HTML. */
export function h(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [name, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (name.startsWith('on')) node.addEventListener(name.slice(2), value);
    else node.setAttribute(name, value === true ? '' : value);
  }
  node.append(...children.flat().filter((child) => child !== null && child !== undefined && child !== false));
  return node;
}

// ---------- Dinh dang ----------

export const money = (value) => `${new Intl.NumberFormat('vi-VN').format(value)}\u00a0₫`;
export const signedMoney = (value) => (value > 0 ? '+' : '−') + money(Math.abs(value));
export const accountNumber = (value) => value.replace(/^(\d{4})(\d{3})(\d{3})$/, '$1\u00a0$2\u00a0$3');
export const dateTime = (value) => new Intl.DateTimeFormat('vi-VN', {
  timeZone: ZONE, day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
}).format(new Date(value));
/** "2000-01-31" thanh "31/01/2000". Khong qua Date de khong lech ngay theo mui gio. */
export const plainDate = (value) => value.split('-').reverse().join('/');

/** "2026-12" theo gio Viet Nam (BR-18). */
function monthOf(value) {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: ZONE, year: 'numeric', month: '2-digit' })
    .formatToParts(new Date(value));
  const part = (type) => parts.find((p) => p.type === type).value;
  return `${part('year')}-${part('month')}`;
}

/** Moi thang tu luc mo tai khoan toi nay, moi nhat truoc. */
export function monthsSince(createdAt) {
  const first = monthOf(createdAt);
  const months = [];
  let [year, month] = monthOf(Date.now()).split('-').map(Number);
  for (;;) {
    const current = `${year}-${String(month).padStart(2, '0')}`;
    if (current < first) return months;
    months.push(current);
    month -= 1;
    if (month === 0) {
      month = 12;
      year -= 1;
    }
  }
}

/**
 * Chi nhan "1500000" hoac "1.500.000". Khong tu bo dau cham: "1000.5" se thanh 10005 va chuyen nham tien.
 * Tra null neu khong hop le.
 */
export function parseAmount(text) {
  const value = text.trim();
  if (!/^(\d+|\d{1,3}(\.\d{3})+)$/.test(value)) return null;
  const amount = Number(value.replaceAll('.', ''));
  return amount > 0 && amount <= 1_000_000_000 ? amount : null;
}

export const AMOUNT_ERROR = 'Số tiền phải là số nguyên lớn hơn 0 và không quá 1.000.000.000 ₫, ví dụ 150000 hoặc 150.000.';

// ---------- Khoi dung chung ----------

export const alertBox = (text, kind = 'error') =>
  h('p', { class: `alert alert-${kind}`, role: kind === 'error' ? 'alert' : 'status' }, text);

const STATUS = {
  ACTIVE: 'Đang hoạt động', LOCKED: 'Đang bị khóa', CLOSED: 'Đã đóng', DISABLED: 'Đang bị khóa',
};
export const statusBadge = (status) => h('span', { class: `badge badge-${status.toLowerCase()}` }, STATUS[status]);

/** rows: [ten, gia tri, la so?]; phan tu false bi bo qua. */
export const details = (rows) => h('dl', { class: 'details' }, rows.filter(Boolean).map(([name, value, numeric]) =>
  h('div', {}, h('dt', {}, name), h('dd', { class: numeric ? 'num' : undefined }, value))));

/** link(page) tra hash cua trang do. */
export const pager = (page, totalPages, link, previous = 'Trang trước', next = 'Trang sau') => totalPages > 1
  && h('nav', { class: 'pager', 'aria-label': 'Phân trang' },
    page > 0 ? h('a', { class: 'btn', href: link(page - 1) }, previous) : h('span'),
    h('span', { class: 'num' }, `Trang ${page + 1} / ${totalPages}`),
    page + 1 < totalPages ? h('a', { class: 'btn', href: link(page + 1) }, next) : h('span'));

export const pageOf = (query) => Math.max(0, Number.parseInt(query.get('page'), 10) || 0);

// ---------- Form ----------

/** Vong tron 2 chu cai: chu dau va chu cuoi cua ho ten. Ten da nam ngay ben canh nen trinh doc man hinh bo qua. */
export function avatar(name, id) {
  const words = name.trim().split(/\s+/);
  const letters = [words[0], words.length > 1 && words.at(-1)].filter(Boolean).map((word) => [...word][0]).join('');
  return h('span', { class: `avatar avatar-${id % 6}`, 'aria-hidden': 'true' }, letters.toUpperCase());
}

export function field(label, input, hint) {
  const hintId = `${input.id}-hint`;
  if (hint) input.setAttribute('aria-describedby', hintId);
  return h('div', { class: 'field' }, h('label', { for: input.id }, label), input,
    hint && h('p', { class: 'hint', id: hintId }, hint));
}

const QUICK_AMOUNTS = [100_000, 500_000, 1_000_000, 5_000_000];
const plainAmount = (value) => new Intl.NumberFormat('vi-VN').format(value);

/** O nhap so tien, cac nut chon nhanh (thay so dang nhap, khong cong don) va dong xem truoc da dinh dang. */
export function amountField(value, hint) {
  const preview = h('output', { class: 'amount-preview num', for: 'amount' });
  const update = () => {
    const amount = parseAmount(input.value);
    preview.textContent = amount ? money(amount) : '';
    quick.forEach((button, i) => button.setAttribute('aria-pressed', String(QUICK_AMOUNTS[i] === amount)));
  };
  const quick = QUICK_AMOUNTS.map((amount) => h('button', {
    class: 'quick-amount num', type: 'button', onclick() {
      input.value = plainAmount(amount);
      update();
    },
  }, plainAmount(amount)));
  const input = h('input', { id: 'amount', class: 'num', inputmode: 'numeric', autocomplete: 'off', value: value || '', oninput: update });
  update();
  return { input, nodes: [field('Số tiền (₫)', input, hint),
    h('div', { class: 'quick-amounts', role: 'group', 'aria-label': 'Chọn nhanh số tiền' }, quick), preview] };
}

/** Loi kiem tra tren form, kem cau thong bao san. */
export const invalid = (text) => Object.assign(new Error(text), { text });

/** Form chan gui hai lan va hien loi ngay tren nut. submit nem ApiError hoac invalid(). */
export function form(fields, buttonText, submit) {
  const error = h('div', { class: 'form-error' });
  const button = h('button', { class: 'btn btn-primary', type: 'submit' }, buttonText);
  return h('form', {
    method: 'post',
    novalidate: true,
    async onsubmit(event) {
      event.preventDefault();
      if (button.disabled) return;
      button.disabled = true;
      button.textContent = 'Đang xử lý…';
      error.replaceChildren();
      try {
        await submit();
      } catch (e) {
        error.replaceChildren(alertBox(e.text || messageOf(e)));
      } finally {
        button.disabled = false;
        button.textContent = buttonText;
      }
    },
  }, fields, error, button);
}

// ---------- Hop thoai ----------

/** Tra true neu dong y; Esc hoac Huy tra false. */
export function confirmDialog(title, text, action) {
  return new Promise((resolve) => {
    // Khong cho su kien close: trinh duyet co the bao tre khi trang dang bi an
    const finish = (agreed) => {
      dialog.remove();
      resolve(agreed);
    };
    const dialog = h('dialog', { 'aria-labelledby': 'dialog-title', onclose: () => finish(false) },
    h('h2', { id: 'dialog-title' }, title), h('p', {}, text),
    h('div', { class: 'actions' },
      h('button', { class: 'btn', type: 'button', onclick: () => finish(false) }, 'Hủy'),
      h('button', { class: 'btn btn-primary', type: 'button', onclick: () => finish(true) }, action)));
    document.body.append(dialog);
    dialog.showModal();
  });
}

/**
 * Hien mat khau tam mot lan (UC-02, 14, 15, 18). Chi dong bang nut xac nhan; Esc hay chuyen man hinh deu
 * khong lam mat. Mat khau chi nam trong hop thoai nay, khong luu vao dau khac.
 */
export function passwordDialog(title, issued) {
  return new Promise((resolve) => {
    let saved = false;
    const keep = (event) => event.preventDefault();
    const password = h('code', { class: 'secret' }, issued.temporaryPassword);
    const copied = h('p', { class: 'hint', role: 'status' });
    const dialog = h('dialog', {
      'aria-labelledby': 'dialog-title',
      closedby: 'none',
      oncancel: keep,
      onclose() {
        // Mot so trinh duyet van dong o lan nhan Esc thu hai
        if (!saved) dialog.showModal();
      },
    },
    h('h2', { id: 'dialog-title' }, title),
    details([['Tên đăng nhập', issued.username], ['Hết hạn lúc', dateTime(issued.temporaryPasswordExpiresAt), true]]),
    h('div', { class: 'secret-box' }, password, h('button', {
      class: 'btn',
      type: 'button',
      async onclick() {
        try {
          await navigator.clipboard.writeText(issued.temporaryPassword);
          copied.textContent = 'Đã chép mật khẩu.';
        } catch {
          // Trinh duyet chan clipboard, vi du khi khong dung HTTPS
          window.getSelection().selectAllChildren(password);
          copied.textContent = 'Trình duyệt không cho chép tự động. Mật khẩu đã được bôi đen, hãy nhấn Ctrl+C.';
        }
      },
    }, 'Chép')), copied,
    alertBox('Mật khẩu này chỉ hiện một lần và có hạn 24 giờ. Người nhận phải đổi mật khẩu ngay khi đăng nhập.', 'warning'),
    h('div', { class: 'actions' }, h('button', {
      class: 'btn btn-primary', type: 'button', onclick() {
        saved = true;
        window.removeEventListener('beforeunload', keep);
        dialog.remove();
        resolve();
      },
    }, 'Tôi đã lưu mật khẩu')));
    window.addEventListener('beforeunload', keep);
    document.body.append(dialog);
    dialog.showModal();
  });
}
