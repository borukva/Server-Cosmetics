import htmx from 'htmx.org';
import { dump, load } from 'js-yaml';
import './style.css';

const templates = {
  cosmetics: {
    filename: 'CosmeticsGUI.yml',
    source: `guiName: "&8Cosmetics"
guiRows: 6
replaceInventory: true
pageIndicatorEnabled: false
permissions:
  openGui: servercosmetics.gui.cosmetics
displaySlots: [19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43]
presetSlots: [8, 17, 26, 35, 44, 53]
gridSlots: [55, 56, 57, 58, 59, 60, 64, 65, 66, 67, 68, 69, 73, 74, 75, 76, 77, 78]
selectedSlotIndex: 54
removeButtonIndex: 72
unequipAllButtonIndex: 79
typeFilterButtonIndex: 71
availableFilterButtonIndex: 80
sortByButtonIndex: 81
previousPageSlot: 82
nextPageSlot: 87
equipmentSlots:
  head:
    position: [1, 3]
    type: HAT
    visible: true
    displayName: Hat
  body:
    position: [2, 2]
    type: BODY_COSMETIC
    visible: true
    displayName: Body Cosmetic
buttons:
  search:
    name: "&eSearch"
    item: minecraft:oak_sign
    slotIndex: 48
  next:
    name: Next
    item: minecraft:paper
    textureName: next
    slotIndex: 51
  previous:
    name: Back
    item: minecraft:paper
    textureName: previous
    slotIndex: 47
`
  },
  itemSkins: {
    filename: 'ItemSkinsGUI.yml',
    source: `guiName: "&8Item Skins"
guiRows: 6
replaceInventory: false
pageIndicatorEnabled: true
permissions:
  openGui: servercosmetics.gui.itemskins
slots:
  itemSlot: 4
displaySlots: [19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43]
buttons:
  selectItem:
    name: "<red>Select item"
    item: minecraft:barrier
    slotIndex: 4
  search:
    name: "&eSearch"
    item: minecraft:oak_sign
    slotIndex: 48
  previous:
    name: Back
    item: minecraft:paper
    textureName: previous
    slotIndex: 47
  removeSkin:
    name: Remove skin
    item: minecraft:paper
    textureName: remove
    slotIndex: 49
  next:
    name: Next
    item: minecraft:paper
    textureName: next
    slotIndex: 51
`
  }
};

const elements = {
  editor: document.querySelector('#yaml-editor'),
  lines: document.querySelector('#line-numbers'),
  validation: document.querySelector('#validation'),
  filename: document.querySelector('#filename'),
  previewName: document.querySelector('#preview-name'),
  slotCount: document.querySelector('#slot-count'),
  grid: document.querySelector('#slot-grid'),
  screen: document.querySelector('#minecraft-screen'),
  guiTexture: document.querySelector('#gui-texture'),
  sections: document.querySelector('#section-list'),
  guiName: document.querySelector('#gui-name'),
  guiRows: document.querySelector('#gui-rows'),
  permission: document.querySelector('#permission'),
  replaceInventory: document.querySelector('#replace-inventory'),
  pageIndicator: document.querySelector('#page-indicator'),
  fileInput: document.querySelector('#file-input'),
  configSource: document.querySelector('#config-source')
};

let currentTemplate = 'cosmetics';
let currentFilename = templates.cosmetics.filename;
let renderTimer;
let objectUrls = [];
let assetUrls = defaultAssetUrls();
let renderedEntries = [];
let draggedEntryId = null;

function defaultAssetUrls() {
  return {
    cosmetics: '/api/assets/textures/ui/cosmetics_menu.png',
    itemSkins: '/api/assets/textures/ui/item_skins_menu.png',
    next: '/api/assets/textures/ui/buttons/next_button.png',
    previous: '/api/assets/textures/ui/buttons/back_button.png',
    remove: '/api/assets/textures/ui/buttons/remove.png'
  };
}

function parseSource() {
  const config = load(elements.editor.value);
  if (!config || typeof config !== 'object' || Array.isArray(config)) throw new Error('The YAML root must be a mapping.');
  return config;
}

function slotEntries(config) {
  const entries = [];
  const add = (value, label, kind = 'control', details = {}) => {
    if (Number.isInteger(value) && value >= 0) entries.push({ index: value, label, kind, ...details });
  };
  const addList = (values, label, kind, path) => {
    if (Array.isArray(values)) values.forEach((value, itemIndex) => add(value, label, kind, { binding: { path: [...path, itemIndex] } }));
  };

  addList(config.displaySlots, 'Display', 'content', ['displaySlots']);
  addList(config.gridSlots, 'Catalog', 'content', ['gridSlots']);
  addList(config.presetSlots, 'Preset', 'control', ['presetSlots']);
  addList(config.slots?.color, 'Color', 'control', ['slots', 'color']);
  addList(config.slots?.colorGradient, 'Gradient', 'control', ['slots', 'colorGradient']);
  Object.entries(config.slots || {}).forEach(([key, value]) => {
    if (!Array.isArray(value)) add(value, key, 'control', { binding: { path: ['slots', key] } });
  });
  Object.entries(config).forEach(([key, value]) => {
    if (/(?:Index|Slot)$/.test(key)) add(value, key.replace(/(?:Index|Slot)$/, ''), 'control', { binding: { path: [key] } });
  });
  Object.entries(config.equipmentSlots || {}).forEach(([key, equipment]) => {
    const position = equipment?.position;
    if (equipment?.visible !== false && Array.isArray(position) && position.length > 1) {
      add(position[0] * 9 + position[1], equipment.displayName || key, 'equipment', {
        item: equipment.type,
        binding: { path: ['equipmentSlots', key, 'position'], position: true }
      });
    }
  });
  walkButtons(config.buttons || {}, ['buttons'], (path, button) => {
    add(button.slotIndex, path.slice(1).join('.'), 'control', {
      textureName: button.textureName,
      item: button.item,
      binding: { path: [...path, 'slotIndex'] }
    });
  });
  return entries.map((entry, id) => ({ ...entry, id }));
}

function walkButtons(value, path, callback) {
  Object.entries(value).forEach(([key, child]) => {
    if (!child || typeof child !== 'object' || Array.isArray(child)) return;
    if (Number.isInteger(child.slotIndex)) callback([...path, key], child);
    else walkButtons(child, [...path, key], callback);
  });
}

function updateForm(config) {
  elements.guiName.value = config.guiName ?? '';
  elements.guiRows.value = config.guiRows ?? 6;
  elements.permission.value = config.permissions?.openGui ?? '';
  elements.replaceInventory.checked = Boolean(config.replaceInventory);
  elements.pageIndicator.checked = Boolean(config.pageIndicatorEnabled);
}

function renderPreview(config) {
  const entries = slotEntries(config);
  renderedEntries = entries;
  const grouped = entries.reduce((result, entry) => {
    const occupants = result.get(entry.index) || [];
    occupants.push(entry);
    result.set(entry.index, occupants);
    return result;
  }, new Map());
  const configuredRows = Math.min(6, Math.max(1, Number(config.guiRows) || 6));
  const inventoryY = 32 + configuredRows * 18;
  const screenHeight = 114 + configuredRows * 18;

  elements.previewName.textContent = String(config.guiName || 'Untitled GUI').replace(/(?:&[0-9a-fk-or]|<[^>]+>)/gi, '');
  elements.slotCount.textContent = `${grouped.size} configured`;
  elements.screen.style.height = `${screenHeight * 2}px`;
  elements.guiTexture.src = assetUrls[currentTemplate] || '';
  elements.grid.innerHTML = Array.from({ length: configuredRows * 9 + 36 }, (_, index) => {
    const occupants = grouped.get(index) || [];
    const classes = occupants.length > 1 ? 'filled collision' : occupants[0] ? `filled ${occupants[0].kind}` : '';
    const title = occupants.map((entry) => entry.label).join(' + ');
    const position = minecraftSlotPosition(index, configuredRows, inventoryY);
    const icons = occupants.map((entry, occupantIndex) => `
      <div class="slot-item" draggable="true" data-entry-id="${entry.id}" style="--stack:${occupantIndex}" title="Drag ${escapeHtml(entry.label)}">
        ${slotIcon(entry)}
      </div>`).join('');
    return `<div class="slot ${classes}" data-slot-index="${index}" style="left:${position.x * 2}px;top:${position.y * 2}px" title="${escapeHtml(title || `Slot ${index}`)}"><span>${index}</span>${icons}</div>`;
  }).join('');
  wireDragAndDrop();

  const sectionNames = Object.entries(config)
    .filter(([, value]) => value && typeof value === 'object' && !Array.isArray(value))
    .map(([name, value]) => `<span>${escapeHtml(name)} <b>${Object.keys(value).length}</b></span>`);
  elements.sections.innerHTML = sectionNames.join('') || '<span>No nested sections</span>';
}

function minecraftSlotPosition(index, rows, inventoryY) {
  const containerSize = rows * 9;
  if (index < containerSize) return { x: 8 + (index % 9) * 18, y: 18 + Math.floor(index / 9) * 18 };
  const inventoryIndex = index - containerSize;
  if (inventoryIndex < 27) return { x: 8 + (inventoryIndex % 9) * 18, y: inventoryY + Math.floor(inventoryIndex / 9) * 18 };
  return { x: 8 + ((inventoryIndex - 27) % 9) * 18, y: inventoryY + 58 };
}

function slotIcon(entry) {
  const textureUrl = entry.textureName && assetUrls[entry.textureName];
  if (textureUrl) return `<img src="${escapeHtml(textureUrl)}" alt="" />`;
  const itemName = String(entry.item || entry.label).split(/[:._]/).pop();
  return `<b class="item-icon ${itemClass(itemName)}">${escapeHtml(shortLabel(itemName).slice(0, 2))}</b>`;
}

function itemClass(itemName) {
  if (/barrier|remove/.test(itemName)) return 'danger-item';
  if (/sign/.test(itemName)) return 'wood-item';
  if (/diamond|chestplate|helmet|leggings|boots|hat|body/i.test(itemName)) return 'armor-item';
  return 'paper-item';
}

function wireDragAndDrop() {
  elements.grid.querySelectorAll('.slot-item').forEach((item) => {
    item.addEventListener('dragstart', (event) => {
      draggedEntryId = Number(item.dataset.entryId);
      event.dataTransfer.effectAllowed = 'move';
      event.dataTransfer.setData('text/plain', item.dataset.entryId);
      requestAnimationFrame(() => item.classList.add('dragging'));
    });
    item.addEventListener('dragend', () => {
      draggedEntryId = null;
      item.classList.remove('dragging');
      elements.grid.querySelectorAll('.drop-target').forEach((slot) => slot.classList.remove('drop-target'));
    });
  });
  elements.grid.querySelectorAll('.slot').forEach((slot) => {
    slot.addEventListener('dragover', (event) => {
      event.preventDefault();
      event.dataTransfer.dropEffect = 'move';
      slot.classList.add('drop-target');
    });
    slot.addEventListener('dragleave', () => slot.classList.remove('drop-target'));
    slot.addEventListener('drop', (event) => {
      event.preventDefault();
      slot.classList.remove('drop-target');
      moveEntry(draggedEntryId ?? Number(event.dataTransfer.getData('text/plain')), Number(slot.dataset.slotIndex));
    });
  });
}

function moveEntry(entryId, destination) {
  const source = renderedEntries.find((entry) => entry.id === entryId);
  if (!source?.binding || source.index === destination) return;
  const config = parseSource();
  const target = renderedEntries.find((entry) => entry.index === destination && entry.id !== entryId && entry.binding);
  if (target) setBindingValue(config, target.binding, source.index);
  setBindingValue(config, source.binding, destination);
  setSource(dump(config, { lineWidth: 110, noRefs: true, quotingType: '"' }));
  elements.validation.innerHTML = `<span></span>Moved ${escapeHtml(source.label)} from slot ${source.index} to ${destination}${target ? `; swapped with ${escapeHtml(target.label)}` : ''}`;
}

function setBindingValue(config, binding, slotIndex) {
  let parent = config;
  for (const segment of binding.path.slice(0, -1)) parent = parent[segment];
  parent[binding.path.at(-1)] = binding.position ? [Math.floor(slotIndex / 9), slotIndex % 9] : slotIndex;
}

function render() {
  updateLines();
  try {
    const config = parseSource();
    elements.validation.className = 'validation ok';
    elements.validation.innerHTML = '<span></span>Valid YAML';
    updateForm(config);
    renderPreview(config);
  } catch (error) {
    elements.validation.className = 'validation error';
    elements.validation.innerHTML = `<span></span>${escapeHtml(error.reason || error.message)}`;
  }
}

function updateLines() {
  const count = elements.editor.value.split('\n').length;
  elements.lines.textContent = Array.from({ length: count }, (_, index) => index + 1).join('\n');
}

function shortLabel(label) {
  return label.replace(/Button|Index|Slot/gi, '').trim().slice(0, 9) || 'slot';
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"]/g, (character) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[character]);
}

function setSource(source) {
  elements.editor.value = source.trimEnd() + '\n';
  render();
}

window.uiEditor = {
  async selectPath() {
    if (!window.showDirectoryPicker) {
      elements.validation.className = 'validation error';
      elements.validation.innerHTML = '<span></span>Folder selection requires Chrome or Edge on localhost.';
      return;
    }
    try {
      const directory = await window.showDirectoryPicker({ mode: 'read' });
      const configs = await Promise.all([
        readTextFile(directory, 'CosmeticsGUI.yml'),
        readTextFile(directory, 'ItemSkinsGUI.yml')
      ]);
      templates.cosmetics.source = configs[0];
      templates.itemSkins.source = configs[1];
      assetUrls = await loadDirectoryAssets(directory);
      elements.configSource.textContent = directory.name;
      this.loadTemplate(currentTemplate, document.querySelector(`[data-template="${currentTemplate}"]`));
    } catch (error) {
      if (error.name !== 'AbortError') {
        elements.validation.className = 'validation error';
        elements.validation.innerHTML = `<span></span>${escapeHtml(error.message)}`;
      }
    }
  },
  async loadDefaults() {
    try {
      const response = await fetch('/api/configs');
      if (!response.ok) throw new Error('Default config path is unavailable');
      const result = await response.json();
      templates.cosmetics.source = result.configs['CosmeticsGUI.yml'];
      templates.itemSkins.source = result.configs['ItemSkinsGUI.yml'];
      elements.configSource.textContent = result.path;
      setSource(templates.cosmetics.source);
    } catch {
      elements.configSource.textContent = 'Built-in fallback';
    }
  },
  loadTemplate(name, button) {
    currentTemplate = name;
    currentFilename = templates[name].filename;
    elements.filename.textContent = currentFilename;
    document.querySelectorAll('.template').forEach((item) => item.classList.toggle('active', item === button));
    setSource(templates[name].source);
  },
  sourceChanged() {
    updateLines();
    clearTimeout(renderTimer);
    renderTimer = setTimeout(render, 180);
  },
  syncScroll() {
    elements.lines.scrollTop = elements.editor.scrollTop;
  },
  applySettings() {
    try {
      const config = parseSource();
      config.guiName = elements.guiName.value;
      config.guiRows = Number(elements.guiRows.value);
      config.replaceInventory = elements.replaceInventory.checked;
      config.pageIndicatorEnabled = elements.pageIndicator.checked;
      config.permissions ||= {};
      config.permissions.openGui = elements.permission.value;
      setSource(dump(config, { lineWidth: 110, noRefs: true, quotingType: '"' }));
    } catch {
      render();
    }
  },
  format() {
    try {
      setSource(dump(parseSource(), { lineWidth: 110, noRefs: true, quotingType: '"' }));
    } catch {
      render();
    }
  },
  reset() {
    setSource(templates[currentTemplate].source);
  },
  download() {
    try {
      parseSource();
      const blob = new Blob([elements.editor.value], { type: 'text/yaml;charset=utf-8' });
      const link = Object.assign(document.createElement('a'), { href: URL.createObjectURL(blob), download: currentFilename });
      link.click();
      URL.revokeObjectURL(link.href);
    } catch {
      render();
    }
  }
};

async function readTextFile(directory, name) {
  return (await (await directory.getFileHandle(name)).getFile()).text();
}

async function loadDirectoryAssets(directory) {
  objectUrls.forEach(URL.revokeObjectURL);
  objectUrls = [];
  const assets = await directory.getDirectoryHandle('Assets');
  const textures = await assets.getDirectoryHandle('textures');
  const ui = await textures.getDirectoryHandle('ui');
  const buttons = await ui.getDirectoryHandle('buttons');
  const createUrl = async (parent, name) => {
    try {
      const url = URL.createObjectURL(await (await parent.getFileHandle(name)).getFile());
      objectUrls.push(url);
      return url;
    } catch {
      return '';
    }
  };
  return {
    cosmetics: await createUrl(ui, 'cosmetics_menu.png'),
    itemSkins: await createUrl(ui, 'item_skins_menu.png'),
    next: await createUrl(buttons, 'next_button.png'),
    previous: await createUrl(buttons, 'back_button.png'),
    remove: await createUrl(buttons, 'remove.png')
  };
}

elements.fileInput.addEventListener('change', async () => {
  const [file] = elements.fileInput.files;
  if (!file) return;
  currentFilename = file.name;
  elements.filename.textContent = currentFilename;
  document.querySelectorAll('.template').forEach((item) => item.classList.remove('active'));
  setSource(await file.text());
  elements.fileInput.value = '';
});

window.htmx = htmx;
setSource(templates.cosmetics.source);
window.uiEditor.loadDefaults();
