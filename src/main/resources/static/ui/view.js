// Khung trang, dieu huong va tai du lieu, dung chung cho moi vai tro.
import { pendingOrder, saveBalancesHidden, savePendingOrder, saveSession, session } from './api.js';
import { alertBox, confirmDialog, h } from './dom.js';
import { icon } from './icons.js';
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

/** Khung dang hien { user, main, links }: giu nguyen khi chuyen man hinh, chi thay noi dung. */
let shell = null;

function paint(title, content) {
  document.title = `${title} · MiniBank`;
  const heading = h('h1', { tabindex: '-1' }, title);
  const current = session();
  if (!current || current.mustChangePassword) {
    shell = null;
    root.replaceChildren(h('main', { class: 'gate' }, brand(),
      h('section', { class: 'card gate-card' }, heading, ...content.filter(Boolean))));
  } else {
    const user = `${current.role} ${current.username}`;
    if (shell?.user !== user) {
      shell = { user, main: h('main', { class: 'page' }), links: menuLinks(current) };
      root.replaceChildren(h('div', { class: 'shell' }, sidebar(current, shell.links), shell.main));
    }
    const path = location.hash.split('?')[0];
    for (const { link, active } of shell.links) {
      if (active.test(path)) link.setAttribute('aria-current', 'page');
      else link.removeAttribute('aria-current');
    }
    shell.main.replaceChildren(heading, ...content.filter(Boolean));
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
  CUSTOMER: [['#/', 'Tài khoản', 'wallet', /^#\/(accounts|transactions|$)|^$/], ['#/transfer', 'Chuyển tiền', 'transfer', /^#\/transfer/],
    ['#/recipients', 'Người nhận', 'contacts', /^#\/recipients/]],
  TELLER: [['#/', 'Khách hàng', 'users', /^#\/(customers|accounts|transactions|$)|^$/]],
  ADMIN: [['#/', 'Tổng quan', 'chart', /^#\/$|^$/], ['#/customers', 'Khách hàng', 'users', /^#\/(customers|accounts|transactions)/],
    ['#/staff', 'Giao dịch viên', 'badge', /^#\/staff/], ['#/logs', 'Nhật ký', 'log', /^#\/logs/]],
};

const ROLE = { CUSTOMER: 'Khách hàng', TELLER: 'Giao dịch viên', ADMIN: 'Quản trị viên' };

const menuLinks = (current) => [...MENU[current.role], ['#/password', 'Mật khẩu', 'key', /^#\/password/]]
  .map(([href, text, name, active]) => ({ active, link: h('a', { href }, icon(name), h('span', {}, text)) }));

/** Cot trai tren man hinh rong; tu 959px tro xuong CSS doi thanh thanh tren va thanh menu duoi. */
const sidebar = (current, links) => h('header', { class: 'sidebar' },
  h('a', { href: '#/', class: 'brand-link', 'aria-label': 'MiniBank, về trang chính' }, brand()),
  h('nav', { 'aria-label': 'Chức năng chính' }, links.map(({ link }) => link)),
  h('div', { class: 'user' },
    h('div', { class: 'user-text' }, h('span', { class: 'username', title: current.username }, current.username),
      h('span', { class: 'user-role' }, ROLE[current.role])),
    h('button', { class: 'btn btn-quiet', type: 'button', onclick: logout }, icon('logout'), 'Đăng xuất')));

export async function logout() {
  if (pendingOrder()?.uncertain && !await confirmDialog('Đăng xuất khi còn lệnh dở?',
    'Có một lệnh tiền chưa rõ kết quả. Đăng xuất thì không thử lại lệnh đó được nữa.', 'Vẫn đăng xuất')) {
    return;
  }
  savePendingOrder(null);
  saveBalancesHidden(false);
  saveSession(null);
  loginNotice = null;
  flash = null;
  go('#/');
}
