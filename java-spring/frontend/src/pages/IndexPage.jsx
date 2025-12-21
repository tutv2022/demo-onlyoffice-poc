import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiService } from '../services/api';
import './IndexPage.css';

const IndexPage = () => {
  const navigate = useNavigate();
  const [files, setFiles] = useState([]);
  const [users, setUsers] = useState([]);
  const [languages, setLanguages] = useState({});
  const [selectedUser, setSelectedUser] = useState('1');
  const [selectedLang, setSelectedLang] = useState('en');
  const [withSample, setWithSample] = useState(false);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    try {
      const response = await apiService.getIndexData();
      const data = response.data;
      setFiles(data.files || []);
      setUsers(data.users || []);
      setLanguages(data.languages || {});
      if (data.users && data.users.length > 0) {
        setSelectedUser(String(data.users[0].id));
      }
    } catch (error) {
      console.error('Error loading data:', error);
    } finally {
      setLoading(false);
    }
  };

  const handleCreateFile = async (fileType) => {
    try {
      console.log('Creating file:', fileType, 'withSample:', withSample);
      const response = await apiService.createFile(fileType, withSample);
      console.log('Create file response:', response);
      if (response && response.data) {
        const fileName = response.data.file || response.data.filename;
        if (fileName) {
          console.log('Navigating to editor with file:', fileName);
          navigate(`/editor?fileName=${encodeURIComponent(fileName)}&action=edit`);
        } else if (response.data.error) {
          console.error('Error creating file:', response.data.error);
          alert('Error creating file: ' + response.data.error);
        } else {
          console.error('No file name in response:', response.data);
          alert('Error: No file name returned from server');
        }
      } else {
        console.error('Invalid response:', response);
        alert('Error: Invalid response from server');
      }
    } catch (error) {
      console.error('Error creating file:', error);
      alert('Error creating file: ' + (error.response?.data?.error || error.message));
    }
  };

  const handleFileClick = (fileName, editable) => {
    const action = editable ? 'edit' : 'view';
    navigate(`/editor?fileName=${encodeURIComponent(fileName)}&action=${action}`);
  };

  const handleUpload = async (event) => {
    const file = event.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append('file', file);

    try {
      const response = await apiService.uploadFile(formData);
      if (response.data && response.data.filename) {
        navigate(`/editor?fileName=${encodeURIComponent(response.data.filename)}&action=edit`);
      }
    } catch (error) {
      console.error('Error uploading file:', error);
    }
  };

  const handleDelete = async (fileName, event) => {
    event.stopPropagation();
    if (window.confirm(`Are you sure you want to delete ${fileName}?`)) {
      try {
        await apiService.deleteFile({ fileName });
        loadData();
      } catch (error) {
        console.error('Error deleting file:', error);
      }
    }
  };

  const handleDownload = (fileName, event) => {
    event.stopPropagation();
    const downloadUrl = apiService.downloadFile(fileName);
    window.open(downloadUrl, '_blank');
  };

  if (loading) {
    return <div className="loading">Loading...</div>;
  }

  return (
    <div className="index-page">
      <header>
        <div className="center main-nav">
          <a href="/">
            <img src="/css/img/logo.svg" alt="ONLYOFFICE" />
          </a>
        </div>
      </header>

      <div className="center main">
        <div className="left-panel section">
          <div className="help-block">
            <span>Create new</span>
            <div className="create-panel">
              <ul className="try-editor-list">
                <li>
                  <a className="try-editor word" onClick={() => handleCreateFile('docx')}>
                    Document
                  </a>
                </li>
                <li>
                  <a className="try-editor cell" onClick={() => handleCreateFile('xlsx')}>
                    Spreadsheet
                  </a>
                </li>
                <li>
                  <a className="try-editor slide" onClick={() => handleCreateFile('pptx')}>
                    Presentation
                  </a>
                </li>
                <li>
                  <a className="try-editor form" onClick={() => handleCreateFile('pdf')}>
                    PDF form
                  </a>
                </li>
              </ul>
              <label className="side-option">
                <input
                  type="checkbox"
                  checked={withSample}
                  onChange={(e) => setWithSample(e.target.checked)}
                />
                With sample content
              </label>
            </div>

            <div className="upload-panel">
              <label className="file-upload">
                Upload file
                <input
                  type="file"
                  onChange={handleUpload}
                  style={{ display: 'none' }}
                />
              </label>
            </div>

            <div className="user-block">
              <span>Username</span>
              <select
                value={selectedUser}
                onChange={(e) => setSelectedUser(e.target.value)}
              >
                {users.map((user) => (
                  <option key={user.id} value={user.id}>
                    {user.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="lang-block">
              <span>Language</span>
              <select
                value={selectedLang}
                onChange={(e) => setSelectedLang(e.target.value)}
              >
                {Object.entries(languages).map(([key, value]) => (
                  <option key={key} value={key}>
                    {value}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        <div className="right-panel section">
          <table className="table-main">
            <thead>
              <tr>
                <th>Name</th>
                <th>Type</th>
                <th>Version</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {files.map((file, index) => (
                <tr key={index} onClick={() => handleFileClick(file.name, file.editable)}>
                  <td>{file.name}</td>
                  <td>{file.type}</td>
                  <td>{file.version}</td>
                  <td>
                    <button onClick={(e) => handleDownload(file.name, e)}>Download</button>
                    <button onClick={(e) => handleDelete(file.name, e)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

export default IndexPage;

