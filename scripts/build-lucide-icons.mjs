/**
 * 从 lucide（与 lucide-react 同源 v1.16）生成静态图标 HTML，供 Vue CDN 应用使用。
 */
import { writeFileSync, mkdirSync } from 'fs';
import { dirname, join } from 'path';
import { fileURLToPath } from 'url';
import * as Lucide from 'lucide';

const __dirname = dirname(fileURLToPath(import.meta.url));
const OUT = join(__dirname, '../src/main/resources/static/lucide-icons.js');

const ICON_COLOR = '#6B8E6B';
const ICON_SIZE = 20;

function renderNode([tag, attrs = {}, children]) {
  const attrStr = Object.entries(attrs)
    .map(([k, v]) => `${k}="${String(v).replace(/"/g, '&quot;')}"`)
    .join(' ');
  const inner = children?.map(renderNode).join('') ?? '';
  return `<${tag}${attrStr ? ` ${attrStr}` : ''}>${inner}</${tag}>`;
}

function lucideIconHtml(iconNode, { fill = false, wrapClass = '' } = {}) {
  const svgAttrs = {
    xmlns: 'http://www.w3.org/2000/svg',
    width: String(ICON_SIZE),
    height: String(ICON_SIZE),
    viewBox: '0 0 24 24',
    fill: fill ? ICON_COLOR : 'none',
    stroke: fill ? 'none' : ICON_COLOR,
    'stroke-width': '2',
    'stroke-linecap': 'round',
    'stroke-linejoin': 'round',
  };
  const attrStr = Object.entries(svgAttrs)
    .map(([k, v]) => `${k}="${v}"`)
    .join(' ');
  const inner = iconNode.map(renderNode).join('');
  const svg = `<svg class="lucide-icon${fill ? ' lucide-filled' : ''}" ${attrStr}>${inner}</svg>`;
  const wrap = wrapClass ? ` lucide-icon-wrap--${wrapClass}` : '';
  return `<span class="lucide-icon-wrap${wrap}">${svg}</span>`;
}

const map = {
  home: Lucide.Home,
  brain: Lucide.Brain,
  fileText: Lucide.FileText,
  bookOpen: Lucide.BookOpen,
  chartBar: Lucide.ChartColumn,
  settings: Lucide.Settings,
  user: Lucide.User,
  logOut: Lucide.LogOut,
  zap: Lucide.Zap,
  rocket: Lucide.Rocket,
  clipboard: Lucide.Clipboard,
  target: Lucide.Target,
  pen: Lucide.PenLine,
  camera: Lucide.Camera,
  mic: Lucide.Mic,
  clock: Lucide.Clock,
  file: Lucide.File,
  warning: Lucide.TriangleAlert,
  refresh: Lucide.RefreshCw,
  message: Lucide.MessageSquare,
  download: Lucide.Download,
  key: Lucide.Key,
  inbox: Lucide.Inbox,
  calendar: Lucide.Calendar,
  paperclip: Lucide.Paperclip,
  palette: Lucide.Palette,
  info: Lucide.Info,
  lock: Lucide.Lock,
  bell: Lucide.Bell,
  trendUp: Lucide.TrendingUp,
  atom: Lucide.Atom,
  flask: Lucide.FlaskConical,
  x: Lucide.X,
  hamburger: Lucide.Menu,
  gradCap: Lucide.GraduationCap,
  check: Lucide.CircleCheck,
  alert: Lucide.TriangleAlert,
  photo: Lucide.Image,
  math: Lucide.Sigma,
  play: Lucide.Play,
  stop: Lucide.Square,
  copy: Lucide.Copy,
  listOrdered: Lucide.ListOrdered,
  dot: Lucide.Circle,
};

const entries = Object.entries(map).map(([key, node]) => {
  const fill = key === 'dot';
  const html = lucideIconHtml(node, { fill });
  return `  ${key}: ${JSON.stringify(html)}`;
});

const output = `/* Auto-generated from lucide (same icons as lucide-react v1.16). Run: npm run build:icons */
window.LucideIcons = {
${entries.join(',\n')}
};
`;

mkdirSync(dirname(OUT), { recursive: true });
writeFileSync(OUT, output, 'utf8');
console.log('Wrote', OUT);
