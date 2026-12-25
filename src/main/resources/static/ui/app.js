// Diem khoi dong: phien dang nhap, mat khau va chon man hinh theo vai tro.
import { api, pendingOrder, saveBalancesHidden, savePendingOrder, saveSession, session, whenSessionExpires } from './api.js';
import { customerScreen } from './customer.js';
import { alertBox, field, form, h, invalid } from './dom.js';
import { staffScreen } from './staff.js';
import { getLoginNotice, go, logout, render, setLoginNotice, setRenderer, show } from './view.js';

const sameUser = (a, b) => a.toLowerCase() === b.toLowerCase();

whenSessionExpires(() => {
  if (!session()) return;
  setLoginNotice({
    username: session().username, text: 'Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục.',
  });
  saveSession(null);
  render();
});

function loginScreen() {
  const notice = getLoginNotice();
  const username = h('input', { id: 'username', name: 'username', autocomplete: 'username', autocapitalize: 'none', spellcheck: 'false', value: notice?.username });
  const password = h('input', { id: 'password', name: 'password', type: 'password', autocomplete: 'current-password' });
  show('Đăng nhập', h('p', { class: 'lead' }, 'Khách hàng dùng email đã đăng ký tại quầy. Nhân viên dùng tên đăng nhập được cấp.'),
    notice && alertBox(notice.text, 'info'),
    form([field('Tên đăng nhập', username), field('Mật khẩu', password)], 'Đăng nhập', async () => {
      const name = username.value.trim();
      if (!name || !password.value) throw invalid('Hãy nhập tên đăng nhập và mật khẩu.');
      const result = await api.login(name, password.value);
      setLoginNotice(null);
      // Lenh tien dang do chi thuoc ve nguoi da tao no
      if (pendingOrder() && !sameUser(pendingOrder().username, name)) savePendingOrder(null);
      // Lua chon an so du chi giu khi chinh nguoi do dang nhap lai sau khi het phien
      if (!notice || !sameUser(notice.username || '', name)) saveBalancesHidden(false);
      saveSession({ username: name, token: result.accessToken, role: result.role, mustChangePassword: result.mustChangePassword });
      // Cung nguoi dang nhap lai sau khi het phien thi quay ve dung man hinh cu
      if (notice && sameUser(notice.username, name)) render();
      else go('#/');
    }));
  (notice ? password : username).focus();
}

function passwordScreen() {
  const forced = session().mustChangePassword;
  const input = (id, autocomplete) => h('input', { id, name: id, type: 'password', autocomplete });
  const current = input('current', 'current-password');
  const next = input('next', 'new-password');
  const again = input('again', 'new-password');
  const passwordForm = form([
    field(forced ? 'Mật khẩu tạm' : 'Mật khẩu hiện tại', current),
    field('Mật khẩu mới', next, 'Ít nhất 8 ký tự, có cả chữ và số.'),
    field('Nhập lại mật khẩu mới', again),
  ], 'Đổi mật khẩu', async () => {
    if (!current.value || !next.value) throw invalid('Hãy nhập đủ các ô mật khẩu.');
    if (next.value !== again.value) throw invalid('Hai lần nhập mật khẩu mới không giống nhau.');
    const result = await api.changePassword(current.value, next.value);
    saveSession({ ...session(), token: result.accessToken, mustChangePassword: false });
    if (forced) return go('#/');
    show('Đổi mật khẩu', alertBox('Đã đổi mật khẩu. Lần sau hãy đăng nhập bằng mật khẩu mới.', 'success'),
      h('div', { class: 'actions' }, h('a', { class: 'btn btn-primary', href: '#/' }, 'Về trang chính')));
  });
  if (forced) {
    show('Đặt mật khẩu mới', h('p', { class: 'lead' }, 'Bạn đang dùng mật khẩu tạm. Hãy đặt mật khẩu của riêng bạn để tiếp tục.'),
      passwordForm, h('button', { class: 'btn btn-quiet', type: 'button', onclick: logout }, 'Đăng xuất'));
  } else {
    show('Đổi mật khẩu', h('section', { class: 'card narrow' }, passwordForm));
  }
}

setRenderer(() => {
  const current = session();
  if (!current) return loginScreen();
  if (current.mustChangePassword) return passwordScreen();
  const [path, search] = location.hash.replace(/^#/, '').split('?');
  if (path === '/password') return passwordScreen();
  const query = new URLSearchParams(search);
  return current.role === 'CUSTOMER' ? customerScreen(path, query) : staffScreen(path, query);
});

window.addEventListener('hashchange', render);
render();
