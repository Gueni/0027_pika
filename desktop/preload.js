const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('pika', {
  list: () => ipcRenderer.invoke('lib:list'),
  albums: () => ipcRenderer.invoke('lib:albums'),
  status: () => ipcRenderer.invoke('lib:status'),
  rescan: () => ipcRenderer.invoke('lib:rescan'),
  address: (lat, lng) => ipcRenderer.invoke('lib:address', lat, lng),
  favorite: (paths, value) => ipcRenderer.invoke('lib:favorite', paths, value),
  addRoot: () => ipcRenderer.invoke('lib:addRoot'),
  removeRoot: (r) => ipcRenderer.invoke('lib:removeRoot', r),
  showInFolder: (p) => ipcRenderer.invoke('fs:showInFolder', p),
  openDefault: (p) => ipcRenderer.invoke('fs:openDefault', p),
  trash: (paths) => ipcRenderer.invoke('fs:trash', paths),
  moveCopy: (paths, dir, copy) => ipcRenderer.invoke('fs:moveCopy', paths, dir, copy),
  rename: (p, base) => ipcRenderer.invoke('fs:rename', p, base),
  pickFolder: () => ipcRenderer.invoke('fs:pickFolder'),
  saveEdited: (p, dataUrl, overwrite) => ipcRenderer.invoke('fs:saveEdited', p, dataUrl, overwrite),
  setTheme: (mode) => ipcRenderer.invoke('app:theme', mode),
  onChanged: (cb) => ipcRenderer.on('lib:changed', () => cb()),
  onStatus: (cb) => ipcRenderer.on('lib:status', (_, s) => cb(s)),
});
