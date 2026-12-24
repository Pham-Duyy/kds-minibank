// Khung trang, dieu huong va tai du lieu, dung chung cho moi vai tro.
import { pendingOrder, savePendingOrder, saveSession, session } from './api.js';
import { alertBox, confirmDialog, h } from './dom.js';
import { messageOf } from './messages.js';

const root = document.getElementById('app');

let renderer = () => {};
/** Tang moi lan chuyen man hinh, de ket qua den muon cua man hinh cu khong ghi de man hinh moi. */
let screen = 0;
let flash = null;
let loginNotice = null;

export const setRenderer = (callback) => { renderer = callback; };
export const currentScreen = () => screen;

export function render() {
  screen += 1;
  renderer();
}

export function go(hash) {
  if (location.hash === hash) render();
  else location.hash = hash;
}

/** Thong bao hien o dau man hinh ke tiep, sau khi du lieu da tai xong. */
export const setFlash = (text, kind = 'success') => { flash = { text, kind }; };

/** { text, username }: loi nhan cho man hinh dang nhap khi het phien. */
export const getLoginNotice = () => loginNotice;
export const setLoginNotice = (value) => { loginNotice = value; };

const brand = () => h('span', { class: 'brand' }, h('img', { src: '/ui/favicon.svg', alt: '', width: 32, height: 32 }), 'MiniBank');

function paint(title, content) {
  document.title = `${title} · MiniBank`;
  const heading = h('h1', { tabindex: '-1' }, title);
  const current = session();
  if (!current || current.mustChangePassword) {
    root.replaceChildren(h('main', { class: 'gate' }, brand(),
      h('section', { class: 'card gate-card' }, heading, ...content.filter(Boolean))));
  } else {
    root.replaceChildren(header(current), h('main', { class: 'page' }, heading, ...content.filter(Boolean)));
  }
  window.scrollTo(0, 0);
  heading.focus({ preventScroll: true });
}

export function show(title, ...content) {
  const message = flash && alertBox(flash.text, flash.kind);
  flash = null;
  paint(title, [message, ...content]);
}

/** Man hinh can tai du lieu: hien khung cho, roi noi dung hoac loi kem nut thu lai. */
export async function load(title, fetchData, view) {
  const mine = screen;
  paint(title, [h('p', { class: 'loading', role: 'status' }, 'Đang tải…')]);
  let data;
  try {
    data = await fetchData();
  } catch (e) {
    if (mine !== screen) return;
    if (!e.code) throw e;
    paint(title, [alertBox(messageOf(e)), h('div', { class: 'actions' },
      h('button', { class: 'btn btn-primary', type: 'button', onclick: render }, 'Thử lại'),
      h('a', { class: 'btn', href: '#/' }, 'Về trang chính'))]);
    return;
  }
  if (mine === screen) view(data);
}

const MENU = {
  CUSTOMER: [['#/', 'Tài khoản', /^#\/(accounts|transactions|$)|^$/], ['#/transfer', 'Chuyển tiền', /^#\/transfer/]],
  TELLER: [['#/', 'Khách hàng', /^#\/(customers|accounts|transactions|$)|^$/]],
  ADMIN: [['#/', 'Khách hàng', /^#\/(customers|accounts|transactions|$)|^$/], ['#/staff', 'Giao dịch viên', /^#\/staff/]],
};

function header(current) {
  const path = location.hash.split('?')[0];
  const items = [...MENU[current.role], ['#/password', 'Mật khẩu', /^#\/password/]];
  return h('header', { class: 'topbar' }, h('div', { class: 'topbar-inner' },
    h('a', { href: '#/', class: 'brand-link', 'aria-label': 'MiniBank, về trang chính' }, brand()),
    h('nav', { 'aria-label': 'Chức năng chính' }, items.map(([href, text, active]) =>
      h('a', { href, 'aria-current': active.test(path) ? 'page' : undefined }, text))),
    h('div', { class: 'user' }, h('span', { class: 'username', title: current.username }, current.username),
      h('button', { class: 'btn btn-quiet', type: 'button', onclick: logout }, 'Đăng xuất'))));
}

export async function logout() {
  if (pendingOrder()?.uncertain && !await confirmDialog('Đăng xuất khi còn lệnh dở?',
    'Có một lệnh tiền chưa rõ kết quả. Đăng xuất thì không thử lại lệnh đó được nữa.', 'Vẫn đăng xuất')) {
    return;
  }
  savePendingOrder(null);
  saveSession(null);
  loginNotice = null;
  flash = null;
  go('#/');
}
