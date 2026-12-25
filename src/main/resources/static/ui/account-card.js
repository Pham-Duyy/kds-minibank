// The tai khoan, an/hien so du va sao chep so tai khoan. Dung chung cho moi vai tro.
import { balancesHidden, saveBalancesHidden } from './api.js';
import { accountNumber, h, money, statusBadge } from './dom.js';
import { icon } from './icons.js';

const MASK = '••••••';

/** Phan tu co so du -> ham ve lai, de an/hien ma khong ve lai man hinh va mat du lieu dang nhap. */
const painters = new WeakMap();

/** text(so du) tra chuoi can hien; so du da duoc che neu khach dang an. */
export function withBalance(node, value, text = (shown) => shown) {
  const paint = (hidden) => { node.textContent = text(hidden ? MASK : money(value)); };
  node.setAttribute('data-balance', '');
  painters.set(node, paint);
  paint(balancesHidden());
  return node;
}

export const balanceText = (value) => withBalance(h('span'), value);

function eyeButton(what, onToggle) {
  const button = h('button', { class: 'icon-btn', type: 'button', onclick: () => onToggle(!hidden) });
  let hidden;
  const paint = (value) => {
    hidden = value;
    button.replaceChildren(icon(hidden ? 'eyeOff' : 'eye'));
    button.setAttribute('aria-label', `${hidden ? 'Hiện' : 'Ẩn'} ${what}`);
  };
  button.setAttribute('data-balance', '');
  painters.set(button, paint);
  paint(balancesHidden());
  return { button, paint };
}

/** An/hien moi so du cua khach; nho trong tab nay. */
export const allBalancesButton = () => eyeButton('mọi số dư', (hidden) => {
  saveBalancesHidden(hidden);
  for (const node of document.querySelectorAll('[data-balance]')) painters.get(node)?.(hidden);
}).button;

/** So tai khoan kem nut sao chep. */
export function copyableNumber(number) {
  const text = h('span', { class: 'num account-number' }, accountNumber(number));
  const status = h('span', { class: 'copy-status', role: 'status' });
  let timer;
  const button = h('button', {
    class: 'icon-btn',
    type: 'button',
    'aria-label': `Sao chép số tài khoản ${accountNumber(number)}`,
    async onclick() {
      clearTimeout(timer);
      try {
        await navigator.clipboard.writeText(number);
        button.replaceChildren(icon('check'));
        status.textContent = 'Đã sao chép';
      } catch {
        // Trinh duyet chan clipboard, vi du khi khong dung HTTPS
        window.getSelection().selectAllChildren(text);
        status.textContent = 'Nhấn Ctrl+C để chép';
      }
      timer = setTimeout(() => {
        button.replaceChildren(icon('copy'));
        status.textContent = '';
      }, 2500);
    },
  }, icon('copy'));
  return h('span', { class: 'copyable' }, text, button, status);
}

/** hideable: co nut an so du rieng cho the nay (chi khach hang; nhan vien can so du de phuc vu). */
export function accountCard(account, { tag = 'li', hideable = false, actions } = {}) {
  const balance = balanceText(account.balance);
  const eye = hideable && eyeButton('số dư của thẻ này', (hidden) => {
    painters.get(balance)(hidden);
    eye.paint(hidden);
  });
  return h(tag, { class: `account-card account-${account.status.toLowerCase()}` },
    h('div', { class: 'account-head' }, icon(account.status === 'LOCKED' ? 'lock' : 'chip'), statusBadge(account.status)),
    h('div', { class: 'account-money' }, h('p', { class: 'account-label' }, 'Số dư'),
      h('p', { class: 'account-balance num' }, balance, eye && eye.button)),
    copyableNumber(account.accountNumber),
    actions && h('div', { class: 'actions' }, actions));
}
