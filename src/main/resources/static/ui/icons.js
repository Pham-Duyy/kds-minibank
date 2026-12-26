// Icon SVG ve bang createElementNS: khong tai tu ngoai, khong can chuoi HTML.
const NS = 'http://www.w3.org/2000/svg';

const PATHS = {
  wallet: ['M4 7a2 2 0 0 1 2-2h11v4', 'M4 7v10a2 2 0 0 0 2 2h14V9H6a2 2 0 0 1-2-2z', 'M16 14h.01'],
  transfer: ['M4 9h15l-4-4', 'M20 15H5l4 4'],
  users: ['M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z', 'M2.5 20a6.5 6.5 0 0 1 13 0', 'M16 4.3a3.5 3.5 0 0 1 0 6.4', 'M18 14.2a6.5 6.5 0 0 1 3.5 5.8'],
  badge: ['M5 4h14v17H5z', 'M10 4V2h4v2', 'M12 13a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z', 'M8.5 17.5a3.5 3.5 0 0 1 7 0'],
  key: ['M8 19a4 4 0 1 0 0-8 4 4 0 0 0 0 8z', 'M11 12l8-8', 'M15 8l3 3'],
  logout: ['M10 4H5v16h5', 'M9 12h11', 'M16 8l4 4-4 4'],
  eye: ['M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z', 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z'],
  eyeOff: ['M4 4l16 16', 'M9.5 5.4A10 10 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-3.3 4.2', 'M6.3 6.8C3.5 8.7 2 12 2 12s3.5 7 10 7a10 10 0 0 0 4.5-1', 'M10 10a3 3 0 0 0 4 4'],
  contacts: ['M6 3h13v18H6z', 'M3.5 8H8', 'M3.5 12H8', 'M3.5 16H8', 'M13 11.5a2 2 0 1 0 0-4 2 2 0 0 0 0 4z', 'M10 16.5a3 3 0 0 1 6 0'],
  copy: ['M9 9h11v11H9z', 'M5 15H4V4h11v1'],
  check: ['M5 12.5l4.5 4.5L19 7.5'],
  moneyIn: ['M17 7L7 17', 'M7 9v8h8'],
  moneyOut: ['M7 17L17 7', 'M9 7h8v8'],
  lock: ['M5 11h14v10H5z', 'M8 11V8a4 4 0 0 1 8 0v3'],
  search: ['M10.5 17a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13z', 'M15.5 15.5L20 20'],
  userPlus: ['M10 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z', 'M3.5 20a6.5 6.5 0 0 1 11-4.7', 'M18 14v6', 'M15 17h6'],
  chart: ['M4 4v16h16', 'M9 16v-5', 'M13 16V8', 'M17 16v-3'],
  log: ['M6 3h9l4 4v14H6z', 'M9 11h7', 'M9 15h7', 'M9 7h3'],
  unlock: ['M5 11h14v10H5z', 'M8 11V8a4 4 0 0 1 7.5-2'],
  close: ['M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z', 'M9 9l6 6', 'M15 9l-6 6'],
  clock: ['M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z', 'M12 7v5l3 2'],
  arrowRight: ['M5 12h14', 'M13 6l6 6-6 6'],
  chip: ['M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z', 'M3 10h6v4H3', 'M21 10h-6v4h6', 'M9 5v5', 'M9 14v5', 'M15 5v5', 'M15 14v5'],
};

/** Icon chi de trang tri: trinh doc man hinh bo qua, nen nut chi co icon phai co aria-label. */
export function icon(name) {
  const svg = document.createElementNS(NS, 'svg');
  const attributes = {
    viewBox: '0 0 24 24', width: 20, height: 20, fill: 'none', stroke: 'currentColor', 'stroke-width': 1.8,
    'stroke-linecap': 'round', 'stroke-linejoin': 'round', 'aria-hidden': 'true', focusable: 'false', class: `icon icon-${name}`,
  };
  for (const [key, value] of Object.entries(attributes)) svg.setAttribute(key, value);
  svg.append(...PATHS[name].map((d) => {
    const path = document.createElementNS(NS, 'path');
    path.setAttribute('d', d);
    return path;
  }));
  return svg;
}
