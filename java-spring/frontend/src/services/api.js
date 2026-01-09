import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:4000';

const api = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

// API endpoints
export const apiService = {
  // Get files list
  getFiles: () => api.get('/api/files'),
  
  // Get file info
  getFileInfo: (fileId) => api.get(`/api/files?fileId=${fileId}`),
  
  // Get index data
  getIndexData: () => api.get('/api/'),
  
  // Get editor config
  getEditorConfig: (params) => api.get('/api/editor', { params }),
  
  // Get formats
  getFormats: () => api.get('/api/formats'),
  
  // Upload file
  uploadFile: (formData) => api.post('/api/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  }),
  
  // Convert file
  convertFile: (data) => api.post('/api/converter', data),
  
  // Delete file
  deleteFile: (data) => api.post('/api/delete', data),
  
  // Download file
  downloadFile: (fileName, userAddress) => {
    const params = new URLSearchParams({ fileName });
    if (userAddress) params.append('userAddress', userAddress);
    return `${API_BASE_URL}/api/download?${params.toString()}`;
  },
  
  // Track callback (used by DocumentServer)
  track: (fileName, userAddress, data) => 
    api.post(`/api/track?fileName=${encodeURIComponent(fileName)}&userAddress=${encodeURIComponent(userAddress)}`, data),
  
  // Save as
  saveAs: (data) => api.post('/api/saveas', data),
  
  // Rename
  rename: (data) => api.post('/api/rename', data),
  
  // Reference
  reference: (data) => api.post('/api/reference', data),
  
  // History
  getHistory: (fileName) => api.get(`/api/history?fileName=${encodeURIComponent(fileName)}`),
  
  // History data
  getHistoryData: (fileName, version) => 
    api.get(`/api/historydata?fileName=${encodeURIComponent(fileName)}&version=${version}`),
  
  // Restore
  restore: (data) => api.put('/api/restore', data),
  
  // Config refresh
  refreshConfig: (fileName, permissions) => 
    api.get(`/api/config?fileName=${encodeURIComponent(fileName)}&permissions=${encodeURIComponent(permissions)}`),
  
  // Create file
  createFile: (fileExt, sample) => {
    const params = new URLSearchParams({ fileExt });
    if (sample) params.append('sample', 'true');
    return api.get(`/api/create?${params.toString()}`).then(response => {
      // Handle the response - backend returns JSON with file/filename
      return response;
    });
  },
  
  // Force save
  forceSave: (fileName) => 
    api.post(`/api/forcesave?fileName=${encodeURIComponent(fileName)}`),
};

export default api;

