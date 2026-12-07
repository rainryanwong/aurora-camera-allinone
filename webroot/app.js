'use strict';

const shellScript = '/data/adb/modules/camera68_aurora_allinone/webroot/diagnostics.sh';
const operations = new Set(['status', 'save-camera', 'export-diagnostics', 'check-photo', 'verify-photo', 'test-notification']);
const previewOperations = new Set(['status', 'start', 'stop', 'export', 'notification-settings']);
const scopeNames = {
  compat: '相机',
  'm3-save': 'M3 原片保存',
  'live-motion': '实况运镜',
  editor: '相册编辑主进程',
  'photo-editor': '相册编辑辅助进程',
};
const mountNames = {
  'fixed-hdr': '固定 HDR 底层库',
  'classic-provider': '新徕卡经典底层组件',
  palette: '调色盘预览插件',
  auth: 'AUTH 拍照滤镜库',
  'natural-graph': '原色预览管线',
  'natural-photo': '原色拍照后处理',
  night: 'ArcSoft 夜景检测',
  m3: 'M3 滤镜插件与配置',
  'com.qti.sensormodule.aurora_semco_LYT900_wide.bin': 'Open Gate 主摄读出档位',
  'com.qti.sensormodule.aurora_semco_imx858_ultra.bin': 'Open Gate 超广角读出档位',
  'com.qti.sensormodule.aurora_ofilm_imx858_tele3x.bin': 'Open Gate 3.2× 长焦读出档位',
  'com.qti.sensormodule.aurora_semco_imx858_tele5x.bin': 'Open Gate 5× 长焦读出档位',
  'com.qti.tuned.aurora_semco_LYT900_wide.bin': '原色主摄调校',
  'com.qti.tuned.aurora_semco_imx858_ultra.bin': '原色超广角调校',
  'com.qti.tuned.aurora_ofilm_imx858_tele3x.bin': '原色 3.2× 调校',
  'com.qti.tuned.aurora_semco_imx858_tele5x.bin': '原色 5× 调校',
};
const labels = {
  registered: ['已注册', 'pending'],
  ran: ['已触发', 'success'],
  ready: ['已就绪', 'success'],
  mounted: ['已挂载', 'success'],
  removed: ['已卸载', 'muted'],
  skipped: ['不适用', 'muted'],
  pending: ['待触发', 'pending'],
  waiting: ['待启动', 'pending'],
  'no-record': ['暂无记录', 'muted'],
  'waiting-record': ['进程已启动 · 待记录', 'pending'],
  'package-error': ['组件未安装', 'error'],
  'version-error': ['进程版本不符', 'error'],
  off: ['已关闭', 'muted'],
  'manual-off': ['已手动停用', 'muted'],
  resolving: ['解析中', 'pending'],
  resolved: ['待注册', 'pending'],
  installing: ['注册中', 'pending'],
  'register-error': ['注册失败', 'error'],
  'resolve-error': ['解析失败', 'error'],
  'install-error': ['安装失败', 'error'],
  'callback-error': ['执行异常', 'error'],
  'mount-error': ['挂载不符', 'error'],
  standby: ['处理已关闭 · 组件常驻', 'muted'],
  'start-error': ['启动失败', 'error'],
};
const scopeHints = {
  current: '',
  waiting: '等待本次进程记录',
  stale: '本次暂无记录 · 下方为上次进程',
  previous: '上次进程记录',
  stopped: '进程未启动',
  missing: '所需 APK 未安装',
  old: '进程仍在使用旧版 Hook',
};
const byId = id => document.getElementById(id);
const errorState = state => state.endsWith('-error');
let filter = 'all';
let snapshot;
let exporting = false;
let requestId = 0;

const mountSections = [
  ['基础成像', [
    ['hdr', '固定 HDR 底层库', '控制 HDR 兼容库。此项与拍照界面的 HDR 档位分别设置。'],
    ['natural', '原色', '控制原色预览、镜头调校及拍照处理。'],
    ['night', '夜景检测兼容', '允许时仍遵循原有的可选夜景适配设置。'],
  ]],
  ['传感器读出', [
    ['opengate', 'Open Gate', '控制四颗后摄的传感器读出配置；原色启动成功后才能挂载。'],
    ['dcg16', '主摄DCG16（实验性）', '允许时跟随实验室开关，首次默认关闭。'],
  ]],
  ['风格与滤镜', [
    ['classic', '新徕卡经典', '允许时跟随相机开关；停用 M3 后也会跳过新经典。'],
    ['palette', '调色盘预览', '控制预览插件和备用挂载。Root 管理器提供的库可能仍可见。'],
    ['auth', 'AUTH 拍照滤镜', '控制经典风格滤镜库的替换。停用调色盘预览时也会跳过此项。'],
    ['m3', 'M3 滤镜与配置', '控制 M3 底层滤镜和配套配置。'],
  ]],
];
const mountKeys = new Set(mountSections.flatMap(([, entries]) => entries.map(([key]) => key)));

function exec(operation, preview = false, mountKey) {
  const mount = mountKey !== undefined;
  if (mount ? !(operation === 'list' && mountKey === '' ||
      ['enable', 'disable'].includes(operation) && mountKeys.has(mountKey))
    : !(preview ? previewOperations : operations).has(operation)) throw new Error('未知操作');
  if (!window.ksu || typeof window.ksu.exec !== 'function') {
    throw new Error('请从 KernelSU 或兼容的模块 WebUI 查看器打开。');
  }
  return new Promise((resolve, reject) => {
    const callback = 'auroraResult' + ++requestId;
    const timer = setTimeout(() => {
      delete window[callback];
      reject(new Error('读取超时，请重试。'));
    }, 20000);
    window[callback] = (code, stdout, stderr) => {
      clearTimeout(timer);
      delete window[callback];
      if (code === 0) resolve(stdout.trimEnd());
      else reject(new Error(stderr.trim() || '操作失败（' + code + '）'));
    };
    try {
      const script = mount ? shellScript.replace('diagnostics.sh', 'mount-controls.sh') :
        preview ? shellScript.replace('diagnostics.sh', 'preview-diagnostics.sh') : shellScript;
      window.ksu.exec('/system/bin/sh ' + script + ' ' + operation + (mountKey ? ' ' + mountKey : ''), '{}', callback);
    } catch (error) {
      clearTimeout(timer);
      delete window[callback];
      reject(error);
    }
  });
}

function parse(text) {
  const result = {version: '', time: '', scopes: [], mounts: []};
  let current;
  for (const line of text.split('\n')) {
    const [type, a, b, c, d, e, f, g] = line.split('\t');
    switch (type) {
      case 'module':
        [result.version, result.time] = [a, b];
        break;
      case 'softlight':
        result.softlight = a === '1';
        break;
      case 'scope':
        current = {id: a, state: b, process: c, pid: d, version: e, groups: new Map(), points: new Map()};
        result.scopes.push(current);
        break;
      case 'group':
        current.groups.set(a, {state: b});
        break;
      case 'error':
        current.groups.set(a, {state: b, detail: c});
        break;
      case 'hook': {
        if (!c || !d || !e) break;
        const point = current.points.get(a) || {group: b, target: d, owner: e};
        if (c === 'registered') point.registered = true;
        if (c === 'ran') point.ran = true;
        if (c === 'removed') point.removed = true;
        if (errorState(c)) {
          point.error = c;
          point.detail = f || g || '';
        }
        point.state = point.error || (point.removed ? 'removed' : point.ran ? 'ran' : 'registered');
        current.points.set(a, point);
        break;
      }
      case 'mount':
        result.mounts.push({id: a, state: b, target: c, source: d, reason: e});
        break;
      case 'preview': {
        result.preview = line.slice('preview\t'.length);
        result.mounts.push({id: 'preview-native', state: a === 'native-error' ? 'start-error'
          : a === 'off' ? 'off' : c === 'waiting' ? 'no-record' : c,
          target: a === 'off' ? '从 WebUI 开始采集后触发' : previewStates[a]?.[0]});
        break;
      }
    }
  }
  if (!result.version || !result.scopes.length) throw new Error('模块未返回诊断状态。');
  return result;
}

function element(tag, text, className) {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (className) node.className = className;
  return node;
}

function badge(state) {
  const [label, color] = labels[state] || ['未知状态', 'muted'];
  return element('span', label, 'badge ' + color);
}

function notice(id, message, kind) {
  const node = byId(id);
  node.textContent = message;
  node.hidden = !message;
  node.className = 'notice' + (kind ? ' ' + kind : '');
}

function visible(state, points = []) {
  if (filter === 'error') return errorState(state) || points.some(point => errorState(point.state));
  if (filter === 'pending') return ['registered', 'pending', 'resolved', 'resolving', 'installing'].includes(state)
    || points.some(point => point.state === 'registered');
  return true;
}

function showFeature(title, help) {
  byId('feature-title').textContent = title;
  byId('feature-description').textContent = help[0];
  byId('feature-steps').textContent = help[1];
  byId('feature-dialog').showModal();
}

function row(title, state, detail, points, key, open, help) {
  const item = element('div', '', 'row');
  const disclosure = element('details');
  disclosure.dataset.key = key;
  disclosure.open = open;
  const summary = element('summary');
  summary.append(element('span', title, 'row-title'), badge(state));
  disclosure.append(summary);
  item.append(disclosure);
  if (help) {
    const button = element('button', '', 'info-button');
    button.type = 'button';
    button.setAttribute('aria-label', title + '的功能说明');
    button.setAttribute('aria-haspopup', 'dialog');
    const icon = element('span', 'i', 'info-icon');
    icon.setAttribute('aria-hidden', 'true');
    button.append(icon);
    button.addEventListener('click', () => showFeature(title, help));
    item.append(button);
  }
  const content = element('div', '', 'point-list');
  disclosure.append(content);
  if (detail) content.append(element('p', detail, 'detail' + (errorState(state) ? ' failure' : '')));
  for (const point of points) {
    const view = element('div', '', 'point');
    view.append(element('code', point.target), badge(point.state));
    if (point.detail) view.append(element('span', point.detail, 'detail failure'));
    content.append(view);
  }
  if (!detail && !points.length) {
    const message = state === 'ready' ? '本组初始化已完成。'
      : state === 'skipped' ? '本进程或当前版本不使用此功能。'
      : '等待对应功能提供运行记录。';
    content.append(element('p', message, 'detail'));
  }
  if (key === 'mount/classic-provider') {
    const actions = element('div', '', 'error-action');
    const result = element('p', '', 'detail');
    result.setAttribute('role', 'status');
    for (const [label, op] of [['检查刚拍的照片', 'check-photo'], ['核对最新原片', 'verify-photo']]) {
      const button = element('button', label, 'secondary');
      button.type = 'button';
      button.addEventListener('click', async () => {
        for (const sibling of actions.children) sibling.disabled = true;
        result.textContent = '正在检查…';
        try { result.textContent = await exec(op); }
        catch (error) { result.textContent = error.message; }
        finally { for (const sibling of actions.children) sibling.disabled = false; }
      });
      actions.append(button);
    }
    content.append(actions, result);
  }
  if (errorState(state)) {
    const action = element('div', '', 'error-action');
    const button = element('button', '导出诊断日志', 'secondary');
    button.type = 'button';
    button.addEventListener('click', () => save(button, 'export-diagnostics', 'export-message'));
    action.append(button);
    content.append(action);
  }
  return item;
}

function render() {
  if (!snapshot) return;
  const output = byId('results');
  const open = new Set(Array.from(output.querySelectorAll('details[open]'), item => item.dataset.key));
  output.replaceChildren();
  let registered = 0;
  let ran = 0;
  let errors = 0;
  for (const scope of snapshot.scopes) {
    const idle = ['stopped', 'waiting'].includes(scope.state) && !scope.groups.size && !scope.points.size;
    const section = element(idle ? 'details' : 'section', '', idle ? 'scope idle-scope' : 'scope');
    const heading = element(idle ? 'summary' : 'header', '', 'scope-heading');
    if (idle) {
      section.dataset.key = 'scope/' + scope.id;
      section.open = open.has(section.dataset.key);
    }
    const info = [scope.version && '组件 ' + scope.version, scopeHints[scope.state], scope.pid && 'PID ' + scope.pid];
    heading.append(element('h3', scopeNames[scope.id]), element('span', info.filter(Boolean).join(' · ')));
    section.append(heading);
    const panel = element('div', '', 'panel');
    section.append(panel);
    if (scope.state === 'missing' || scope.state === 'old') {
      errors++;
      const state = scope.state === 'missing' ? 'package-error' : 'version-error';
      const detail = scope.state === 'missing' ? '请核对整合包中的组件和相应应用是否已安装。'
        : '组件已更新。重新打开对应应用后再刷新，核对本次进程使用的版本。';
      if (visible(state)) panel.append(row('运行组件', state, detail, [], scope.id + '/identity', open.has(scope.id + '/identity')));
    }
    if (scope.id === 'photo-editor' && idle) {
      if (filter === 'all') {
        panel.append(element('p', '普通相册编辑使用主进程。外部图片编辑入口或原片处理服务需要时，才会启动此辅助进程。', 'empty'));
        output.append(section);
      }
      continue;
    }
    const names = {...(window.auroraGroups?.[scope.id === 'photo-editor' ? 'editor' : scope.id] || {})};
    if (scope.id === 'photo-editor') {
      delete names.EditorMpfSave;
      delete names.EditorLegendaryGallery;
    }
    for (const name of scope.groups.keys()) if (!(name in names)) names[name] = name || '模块加载';
    const groupPoints = new Map();
    for (const point of scope.points.values()) {
      if (!(point.group in names)) names[point.group] = point.owner;
      if (!groupPoints.has(point.group)) groupPoints.set(point.group, []);
      groupPoints.get(point.group).push(point);
      if (scope.state === 'current') {
        if (point.registered && !point.removed) registered++;
        if (point.ran) ran++;
      }
    }
    for (const [id, title] of Object.entries(names)) {
      if (id === 'SoftLight245Hooks' && !snapshot.softlight) continue;
      const info = scope.groups.get(id);
      const points = groupPoints.get(id) || [];
      const failed = points.find(point => point.error);
      const state = info?.state && errorState(info.state) ? info.state
        : failed ? failed.error
        : points.some(point => point.state === 'ran') ? 'ran'
        : points.some(point => point.state === 'registered') ? 'registered'
        : points.length ? 'removed'
        : info?.state === 'registered' ? 'ready'
        : info?.state || (scope.state === 'stopped' ? 'waiting' : scope.state === 'waiting' ? 'waiting-record' : 'no-record');
      if (scope.state === 'current') {
        errors += points.filter(point => point.error).length;
        if (errorState(state) && !failed) errors++;
      }
      if (visible(state, points)) {
        const key = scope.id + '/' + id;
        panel.append(row(title, state, info?.detail, points, key, open.has(key), window.auroraHelp[id]));
      }
    }
    if (panel.childElementCount) output.append(section);
  }
  const native = element('section', '', 'scope');
  const heading = element('header', '', 'scope-heading');
  heading.append(element('h3', '底层相机组件'), element('span', '相机服务进程可见性'));
  native.append(heading);
  const panel = element('div', '', 'panel');
  for (const mount of snapshot.mounts) {
    if (errorState(mount.state)) errors++;
    if (visible(mount.state)) {
      const key = 'mount/' + mount.id;
      const detail = [mount.reason, mount.target, mount.source].filter(Boolean).join('\n');
      panel.append(row(mountNames[mount.id] || mount.id, mount.state, detail, [], key, open.has(key), window.auroraHelp[mount.id]));
    }
  }
  if (panel.childElementCount) {
    native.append(panel);
    output.append(native);
  }
  if (!output.childElementCount) output.append(element('p', '没有符合筛选条件的项目。', 'empty'));
  byId('registered').textContent = registered;
  byId('ran').textContent = ran;
  byId('errors').textContent = errors;
}

async function refresh() {
  const button = byId('refresh');
  button.disabled = true;
  notice('status-message', '');
  try {
    snapshot = parse(await exec('status'));
    byId('module-version').textContent = 'Xiaomi 14 Ultra · ' + snapshot.version;
    byId('last-refresh').textContent = '刷新于 ' + snapshot.time;
    render();
    if (snapshot.preview && !onPreviewPage()) summarizePreview(snapshot.preview);
  } catch (error) {
    notice('status-message', error.message, 'error');
  } finally {
    button.disabled = false;
  }
}

async function save(button, operation, messageId, preview = false) {
  if (exporting) return;
  exporting = true;
  button.disabled = true;
  notice(messageId, '正在保存…');
  if (operation === 'export-diagnostics' && button.id !== 'export') {
    byId('export-message').scrollIntoView({block: 'center'});
  }
  try {
    const path = await exec(operation, preview);
    if (!path.startsWith('/storage/emulated/0/Download/')) throw new Error('模块未返回已保存的文件路径。');
    notice(messageId, '已保存到 Download/' + path.split('/').pop(), 'success');
  } catch (error) {
    notice(messageId, '保存失败 · ' + error.message, 'error');
  } finally {
    button.disabled = false;
    exporting = false;
  }
}

const previewStates = {
  off: ['已关闭', ''],
  starting: ['正在启动', ''],
  recording: ['采集中', 'success'],
  marked: ['异常已标记，正在保留后续记录', 'success'],
  saved: ['采集完成，可以导出', 'success'],
  stopped: ['已手动停止，可以导出', 'success'],
  incomplete: ['采集已结束，数据不完整，可以导出', 'error'],
  empty: ['采集已结束，本次没有记录到数据', ''],
  interrupted: ['采集意外中断', 'error'],
  'notification-error': ['通知未启用，请允许「6.8Cam原包适配」发送通知后重试', 'error'],
  'compat-error': ['当前 Compat 版本不支持这个采集方式，请使用整合包内的版本', 'error'],
  'native-error': ['底层采集启动失败，请导出模块诊断日志', 'error'],
  'capture-error': ['采集中断，请导出模块诊断日志', 'error'],
};
mountNames['preview-native'] = '预览逐帧底层调校采集';
let previewPhase = 'off';
let previewTimer;
const onPreviewPage = () => location.hash === '#preview';
function summarizePreview(text) {
  const phase = text.split('\t', 1)[0];
  byId('preview-summary').textContent = phase === 'off' ? '' : (previewStates[phase]?.[0] || '状态未知');
}
function renderPreview(text) {
  const [phase, app, native, finish, appCount, nativeCount] = text.split('\t');
  let [label, color] = previewStates[phase] || ['采集状态未知', 'error'];
  previewPhase = phase;
  const collecting = ['starting', 'recording', 'marked'].includes(phase);
  const hasData = Number(appCount) > 0 || Number(nativeCount) > 0;
  if (phase === 'incomplete' && finish === 'manual') label = '已手动停止，部分记录可导出';
  if (phase === 'empty' && finish === 'manual') label = '已手动停止，本次没有记录到数据';
  if (phase === 'interrupted') label += hasData ? '，可导出已记录的数据' : '，请导出模块诊断日志';
  if (finish === 'manual') color = phase === 'empty' ? '' : 'success';
  const detail = collecting ? ' · 相机' + (app === 'ran' ? '已记录' : '待取景')
    + ' · 底层' + (native === 'ran' ? '已记录' : native === 'registered' ? '已挂载' : '待挂载')
    : appCount === undefined ? '' : ' · 相机 ' + appCount + ' 帧 · 底层 ' + nativeCount + ' 条';
  notice('preview-state', label + detail, color);
  byId('preview-toggle').textContent = collecting ? '停止采集' : '开始采集';
  byId('preview-toggle').disabled = phase === 'starting' || phase === 'marked' || !previewStates[phase];
  byId('preview-export').disabled = !hasData || !['saved', 'stopped', 'incomplete', 'interrupted'].includes(phase);
  byId('preview-permission').hidden = phase !== 'notification-error';
  clearTimeout(previewTimer);
  summarizePreview(text);
  if (collecting && onPreviewPage() && !document.hidden) previewTimer = setTimeout(() => updatePreview('status'), 2000);
}

let previewRequest = 0;
async function updatePreview(operation) {
  clearTimeout(previewTimer);
  const request = ++previewRequest;
  try {
    const state = await exec(operation, true);
    if (request === previewRequest) {
      byId('preview-retry').hidden = true;
      notice('preview-message', '');
      renderPreview(state);
    }
  } catch (error) {
    if (request !== previewRequest) return;
    notice('preview-message', error.message, 'error');
    byId('preview-toggle').disabled = true;
    byId('preview-retry').hidden = false;
  }
}

byId('preview-retry').addEventListener('click', () => {
  byId('preview-retry').hidden = true;
  notice('preview-message', '');
  updatePreview('status');
});
byId('preview-toggle').addEventListener('click', event => {
  notice('preview-message', '');
  event.currentTarget.disabled = true;
  updatePreview(previewPhase === 'recording' ? 'stop' : 'start');
});
byId('preview-export').addEventListener('click', event => save(event.currentTarget, 'export', 'preview-message', true));
byId('preview-permission').addEventListener('click', async () => {
  try { await exec('notification-settings', true); }
  catch (error) { notice('preview-message', error.message, 'error'); }
});
document.addEventListener('visibilitychange', () => {
  if (document.hidden) clearTimeout(previewTimer);
  else if (onPreviewPage()) updatePreview('status');
});
let enteredFromHome = false;
byId('open-preview').addEventListener('click', () => { enteredFromHome = true; });
byId('preview-back').addEventListener('click', event => {
  event.preventDefault();
  if (enteredFromHome) history.back();
  else {
    history.replaceState(null, '', location.pathname + location.search);
    route();
  }
});
let mountBusy = false;
async function updateMounts(operation = 'list', key = '') {
  if (mountBusy) return;
  mountBusy = true;
  const output = byId('mount-list');
  const reload = byId('mount-refresh');
  reload.disabled = true;
  for (const button of output.querySelectorAll('button')) button.disabled = true;
  notice('mount-message', '');
  try {
    if (operation !== 'list') await exec(operation, false, key);
    const rows = new Map((await exec('list', false, '')).split('\n').map(line => {
      const [name, next, current] = line.trimEnd().split('\t');
      if (!mountKeys.has(name) || !['allow','block'].includes(next) || !['allow','block','unknown'].includes(current))
        throw new Error('挂载设置返回了无法识别的状态，请重新读取。');
      return [name, {next, current}];
    }));
    for (const key of mountKeys) {
      if (key !== 'dcg16' && !rows.has(key)) throw new Error('挂载设置不完整，请重新读取。');
    }
    const view = document.createDocumentFragment();
    const dependencies = {opengate: ['natural', '原色'], classic: ['m3', 'M3'], auth: ['palette', '调色盘预览']};
    for (const [title, entries] of mountSections) {
      const section = element('section', '', 'mount-section');
      section.append(element('h2', title));
      const panel = element('div', '', 'panel');
      for (const [name, label, description] of entries) {
        if (!rows.has(name)) continue;
        const {next, current} = rows.get(name);
        const allow = next === 'allow';
        const row = element('div', '', 'mount-row');
        const policy = allow ? '允许' : '停用';
        let status = current === 'unknown' ? '本次启动策略未知 · 下次启动' + policy :
          current === next ? '本次启动策略：' + policy : '重启后' + policy + ' · 本次仍' + (current === 'allow' ? '允许' : '停用');
        const dependency = dependencies[name];
        const titleNode = element('h3', label);
        if (dependency) {
          const [parentKey, parentName] = dependency;
          const parent = rows.get(parentKey);
          const nowBlocked = current === 'allow' && parent.current === 'block';
          const nextBlocked = allow && parent.next === 'block';
          if (nowBlocked || nextBlocked) {
            titleNode.append(element('span', nowBlocked ? '已联动停用' : '重启后联动停用', 'mount-linked'));
            const now = current === 'unknown' || parent.current === 'unknown' ? '本次启动策略未知' :
              nowBlocked ? '本次随' + parentName + '跳过' : current === 'block' ? '本次已手动停用' : '本次策略仍允许';
            const later = nextBlocked ? '重启后随' + parentName + '跳过' : allow ? '重启后恢复允许' : '重启后按手动设置停用';
            status = now + ' · ' + later;
          }
        }
        const button = element('button', policy, 'mount-switch');
        button.id = 'mount-switch-' + name;
        button.type = 'button';
        button.setAttribute('role', 'switch');
        button.setAttribute('aria-label', '允许' + label);
        button.setAttribute('aria-checked', String(allow));
        button.addEventListener('click', () => updateMounts(allow ? 'disable' : 'enable', name));
        row.append(titleNode, element('p', description, 'mount-detail'), element('p', status, 'mount-status'), button);
        panel.append(row);
      }
      section.append(panel);
      view.append(section);
    }
    output.replaceChildren(view);
    if (operation !== 'list') {
      notice('mount-message', '已保存。下次重启手机时采用新设置。', 'success');
      if (location.hash === '#mounts') byId('mount-switch-' + key).focus({preventScroll:true});
    }
  } catch (error) {
    output.replaceChildren();
    notice('mount-message', error.message, 'error');
  } finally {
    mountBusy = false;
    reload.disabled = false;
  }
}
byId('mount-refresh').addEventListener('click', () => updateMounts());
let returningHome = false;
function route() {
  returningHome = false;
  const preview = onPreviewPage();
  const mounts = location.hash === '#mounts';
  byId('home-page').hidden = preview || mounts;
  byId('mount-page').hidden = !mounts;
  byId('preview-page').hidden = !preview;
  byId('page-nav').hidden = preview;
  byId('nav-home').setAttribute('aria-current', mounts ? 'false' : 'page');
  byId('nav-mount').setAttribute('aria-current', mounts ? 'page' : 'false');
  document.title = mounts ? '挂载管理 · 相机模块' : preview ? '预览逐帧诊断 · 相机模块' : '相机模块';
  clearTimeout(previewTimer);
  if (preview) {
    byId('preview-title').focus();
    updatePreview('status');
  } else if (mounts) {
    byId('mount-title').focus();
    updateMounts();
  } else {
    if (enteredFromHome) byId('open-preview').focus({preventScroll:true});
    enteredFromHome = false;
    if (!snapshot && !byId('refresh').disabled) refresh();
  }
}
// Keep one diagnostic entry beneath the mount page, including a direct mount link.
const homeUrl = location.pathname + location.search;
function enterMounts() {
  history.pushState({mountPage: true}, '', '#mounts');
  route();
}
if (location.hash === '#mounts' && !history.state?.mountPage) {
  history.replaceState(null, '', homeUrl);
  history.pushState({mountPage: true}, '', '#mounts');
}
byId('nav-mount').addEventListener('click', event => {
  event.preventDefault();
  if (location.hash !== '#mounts') enterMounts();
});
byId('nav-home').addEventListener('click', event => {
  event.preventDefault();
  if (location.hash === '#mounts' && !returningHome) {
    returningHome = true;
    history.back();
  }
});

const faqLink = byId('open-faq');
const faqVisibility = new IntersectionObserver(([entry]) => {
  faqLink.classList.toggle('is-visible', entry.isIntersecting && !document.hidden);
});
function observeFaq() {
  faqVisibility.disconnect();
  faqLink.classList.remove('is-visible');
  if (!document.hidden) faqVisibility.observe(faqLink);
}
window.addEventListener('pageshow', observeFaq);
document.addEventListener('visibilitychange', observeFaq);
window.addEventListener('hashchange', route);
byId('test-notification').addEventListener('click', async event => {
  const button = event.currentTarget;
  button.disabled = true;
  byId('fault-permission').hidden = true;
  try {
    const result = await exec('test-notification');
    const [state, message] = result.split('\t');
    notice('fault-message', message || '通知组件返回了未知结果', state === 'posted' ? 'success' : 'error');
    byId('fault-permission').hidden = state !== 'permission';
  } catch (error) { notice('fault-message', error.message, 'error'); }
  finally { button.disabled = false; }
});
byId('fault-permission').addEventListener('click', async () => {
  try { await exec('notification-settings', true); }
  catch (error) { notice('fault-message', error.message, 'error'); }
});
byId('refresh').addEventListener('click', refresh);
byId('open-faq').addEventListener('click', () => byId('faq-dialog').showModal());
byId('close-feature').addEventListener('click', () => byId('feature-dialog').close());
byId('save-camera').addEventListener('click', event => save(event.currentTarget, 'save-camera', 'camera-message'));
byId('export').addEventListener('click', event => save(event.currentTarget, 'export-diagnostics', 'export-message'));
for (const button of document.querySelectorAll('[data-filter]')) {
  button.addEventListener('click', () => {
    filter = button.dataset.filter;
    for (const item of document.querySelectorAll('[data-filter]')) {
      item.setAttribute('aria-pressed', String(item === button));
    }
    render();
  });
}
route();
