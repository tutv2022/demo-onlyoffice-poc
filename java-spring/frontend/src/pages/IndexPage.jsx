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
  const [convertingFile, setConvertingFile] = useState(null); // { fileName: string, percent: number }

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
        // Backend expects "filename" (lowercase) as per Converter DTO @JsonProperty annotation
        await apiService.deleteFile({ filename: fileName });
        loadData();
      } catch (error) {
        console.error('Error deleting file:', error);
        alert('Error deleting file: ' + (error.response?.data?.error || error.message));
      }
    }
  };

  const handleDownload = (fileName, event) => {
    event.stopPropagation();
    const downloadUrl = apiService.downloadFile(fileName);
    window.open(downloadUrl, '_blank');
  };

  const handleViewEmbedded = (fileName, event) => {
    event.stopPropagation();
    navigate(`/editor?fileName=${encodeURIComponent(fileName)}&type=embedded&action=embedded`);
  };

  // Convert file function with polling (matching Thymeleaf logic)
  const convertFile = async (fileName, fileExt = 'pdf', filePass = null, maxAttempts = 60) => {
    let attempts = 0;
    let lastPercent = 0;
    let pollInterval = null;
    
    // Initialize conversion progress
    setConvertingFile({ fileName, percent: 0 });
    
    const pollConversion = async () => {
      if (attempts >= maxAttempts) {
        if (pollInterval) clearTimeout(pollInterval);
        alert('Conversion timeout. Please check the file list or try again.');
        setConvertingFile(null);
        loadData();
        return;
      }

      attempts++;
      
      try {
        const response = await apiService.convertFile({
          filename: fileName,
          fileExt: fileExt,
          filePass: filePass,
          keepOriginal: true
        });

        console.log(`[Attempt ${attempts}] Full response:`, response);

        // Parse response - backend may return JSON string or object
        let responseData = response.data;
        if (typeof responseData === 'string') {
          try {
            responseData = JSON.parse(responseData);
            console.log(`[Attempt ${attempts}] Parsed responseData:`, responseData);
          } catch (e) {
            console.error('Failed to parse response:', e, 'Raw data:', responseData);
            if (pollInterval) clearTimeout(pollInterval);
            alert('Error: Invalid response from server');
            setConvertingFile(null);
            return;
          }
        }

        // Check for errors first
        if (responseData.error && !responseData.filename && responseData.percent === undefined) {
          console.error('Conversion error:', responseData.error);
          if (pollInterval) clearTimeout(pollInterval);
          setConvertingFile({ fileName, percent: lastPercent, error: responseData.error });
          setTimeout(() => {
            alert(`Conversion error: ${responseData.error}`);
            setConvertingFile(null);
          }, 2000);
          return;
        }

        // Extract percent value - handle both string and number
        let percentValue = null;
        if (responseData.percent !== undefined && responseData.percent !== null) {
          percentValue = typeof responseData.percent === 'string' 
            ? parseInt(responseData.percent, 10) 
            : parseInt(responseData.percent, 10);
          
          // Update lastPercent for simulation fallback
          if (!isNaN(percentValue)) {
            lastPercent = percentValue;
          }
        }
        
        // Check if fileUrl exists (conversion complete)
        const hasFileUrl = !!(responseData.fileUrl || responseData.filename || responseData.file);
        
        console.log(`[Attempt ${attempts}] Percent: ${percentValue}, HasFileUrl: ${hasFileUrl}, Response:`, responseData);
        
        // If we have a percent value, update the UI immediately
        if (percentValue !== null && !isNaN(percentValue)) {
          console.log(`Updating progress to ${percentValue}% (attempt ${attempts})`);
          setConvertingFile(prev => ({
            ...prev,
            fileName,
            percent: percentValue,
            error: undefined
          }));
        } else if (attempts > 1 && lastPercent < 95) {
          // Fallback: simulate progress if backend doesn't return percent
          const simulatedPercent = Math.min(lastPercent + 5, 95);
          console.log(`Simulating progress: ${simulatedPercent}% (attempt ${attempts})`);
          lastPercent = simulatedPercent;
          setConvertingFile(prev => ({
            ...prev,
            fileName,
            percent: simulatedPercent,
            error: undefined
          }));
        }
        
        // Check if conversion is complete
        if (hasFileUrl || (percentValue !== null && percentValue >= 100)) {
          const convertedFileName = responseData.filename || responseData.file || responseData.fileUrl;
          console.log('Conversion successful, new file:', convertedFileName);
          
          if (pollInterval) clearTimeout(pollInterval);
          
          // Update progress to 100% briefly before clearing
          setConvertingFile({ fileName, percent: 100 });
          
          // Clear progress after a short delay
          setTimeout(() => {
            setConvertingFile(null);
          }, 1000);
          
          if (responseData.error === "FileTypeIsNotSupported") {
            alert(`Conversion completed but file type not fully supported. File: ${convertedFileName || 'unknown'}`);
          } else {
            alert(`File converted successfully! New file: ${convertedFileName || 'unknown'}`);
          }
          
          loadData();
          return;
        }
        
        // Continue polling if conversion is still in progress
        if (percentValue === null || percentValue < 100) {
          pollInterval = setTimeout(() => {
            pollConversion();
          }, 1000);
        }
      } catch (error) {
        console.error('Error during conversion polling:', error);
        if (pollInterval) clearTimeout(pollInterval);
        
        let errorMessage = 'Unknown error';
        
        if (error.response?.data) {
          try {
            const errorData = typeof error.response.data === 'string' 
              ? JSON.parse(error.response.data) 
              : error.response.data;
            errorMessage = errorData.error || errorData.message || JSON.stringify(errorData);
          } catch (e) {
            errorMessage = typeof error.response.data === 'string' 
              ? error.response.data 
              : JSON.stringify(error.response.data);
          }
        } else if (error.message) {
          errorMessage = error.message;
        }
        
        setConvertingFile({ fileName, percent: lastPercent, error: errorMessage });
        setTimeout(() => {
          alert(`Error converting file: ${errorMessage}`);
          setConvertingFile(null);
        }, 2000);
      }
    };

    // Start conversion with 1 second delay (matching Thymeleaf logic)
    pollInterval = setTimeout(() => {
      pollConversion();
    }, 1000);
  };

  // Get file type class based on extension
  const getFileTypeClass = (fileName) => {
    const ext = fileName.split('.').pop()?.toLowerCase();
    if (['doc', 'docx', 'odt', 'rtf', 'txt'].includes(ext)) return 'word';
    if (['xls', 'xlsx', 'ods', 'csv'].includes(ext)) return 'cell';
    if (['ppt', 'pptx', 'odp'].includes(ext)) return 'slide';
    if (ext === 'pdf') return 'pdf';
    return 'word'; // default
  };

  const handleConvertToPdf = async (fileName, event) => {
    event.stopPropagation();
    if (!window.confirm(`Convert "${fileName}" to PDF?`)) {
      return;
    }

    console.log('Starting conversion for file:', fileName);
    await convertFile(fileName, 'pdf', null);
  };

  if (loading) {
    return <div className="loading">Loading...</div>;
  }

  return (
    <div className="index-page">
      {/* Conversion Progress Modal - Thymeleaf Style */}
      {convertingFile && (
        <div className="conversion-progress-overlay">
          <div className="conversion-progress-modal">
            <div className="conversion-modal-header">
              <h3>Converting file</h3>
              <div className="dialog-close" onClick={() => setConvertingFile(null)}>×</div>
            </div>
            <div id="convertingSteps" className="converting-steps">
              <span className={`convertFileName ${getFileTypeClass(convertingFile.fileName)}`}>{convertingFile.fileName}</span>
              <span className="step done">1. Select a format file to convert</span>
              <span className="step-descr">The converting speed depends on file size and additional elements it contains.</span>
              <br />
              <span 
                className={`step ${convertingFile.percent === 100 ? 'done' : convertingFile.error ? 'error' : 'current'}`}
                id="convertStep2"
              >
                2. File conversion{convertingFile.percent === 100 ? ' to pdf' : ''}
              </span>
              {!convertingFile.error && (
                <span className="step-descr" id="convert-descr">
                  The file is converted <span className="convertPercent">{convertingFile.percent} %</span>
                </span>
              )}
              {convertingFile.error && (
                <span className="step-error" id="convert-error">
                  {convertingFile.error}
                </span>
              )}
              <div className="describeUpload">
                Note the speed of all operations depends on your connection quality and server location.
              </div>
            </div>
          </div>
        </div>
      )}

      <header>
        <div className="center main-nav">
          <a href="/">
            <img src="/css/img/logo.svg" alt="ONLYOFFICE" />
          </a>
        </div>
      </header>

      <div className="center main">
        <table className="table-main">
          <tbody>
            <tr>
              <td className="left-panel section">
                <div className="help-block">
                  <span>Create new</span>
                  <div className="clearFix">
                    <div className="create-panel clearFix">
                      <ul className="try-editor-list clearFix">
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
                          className="checkbox"
                          checked={withSample}
                          onChange={(e) => setWithSample(e.target.checked)}
                        />
                        With sample content
                      </label>
                    </div>

                    <div className="upload-panel clearFix">
                      <label className="file-upload">
                        Upload file
                        <input
                          type="file"
                          onChange={handleUpload}
                        />
                      </label>
                    </div>

                    <table className="user-block-table" cellSpacing="0" cellPadding="0">
                      <tbody>
                        <tr>
                          <td valign="middle">
                            <span className="select-user">Username</span>
                            <select className="select-user" value={selectedUser} onChange={(e) => setSelectedUser(e.target.value)}>
                              {users.map((user) => (
                                <option key={user.id} value={user.id}>
                                  {user.name}
                                </option>
                              ))}
                            </select>
                          </td>
                        </tr>
                        <tr>
                          <td valign="middle">
                            <span className="select-user">Language</span>
                            <select className="select-user" value={selectedLang} onChange={(e) => setSelectedLang(e.target.value)}>
                              {Object.entries(languages).map(([key, value]) => (
                                <option key={key} value={key}>
                                  {value}
                                </option>
                              ))}
                            </select>
                          </td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </div>
              </td>
              <td className="section">
                <div className="main-panel">
                  <menu className="links">
                    <li className="home-link active">
                      <a href="/">
                        <img src="/css/img/home.svg" alt="Home" />
                      </a>
                    </li>
                  </menu>
                  {files.length === 0 ? (
                    <div id="portal-info">
                      <span className="portal-name">ONLYOFFICE Document Editors – Welcome!</span>
                      <span className="portal-descr">
                        Get started with a demo-sample of ONLYOFFICE Document Editors, the first html5-based editors.
                        <br /> You may upload your own documents for testing using the "<b>Upload file</b>" button and <b>selecting</b> the necessary files on your PC.
                      </span>
                    </div>
                  ) : (
                    <div className="stored-list">
                      <div className="storedHeader">
                        <div className="storedHeaderText">
                          <span className="header-list">Your documents</span>
                        </div>
                      </div>
                      <table className="tableHeader" cellSpacing="0" cellPadding="0" width="100%">
                        <thead>
                          <tr>
                            <td className="tableHeaderCell tableHeaderCellFileName">Filename</td>
                            <td className="tableHeaderCell tableHeaderCellViewers">Viewers</td>
                            <td className="tableHeaderCell tableHeaderCellAction">Action</td>
                          </tr>
                        </thead>
                      </table>
                      <div className="scroll-table-body">
                        <table cellSpacing="0" cellPadding="0" width="100%">
                          <tbody>
                            {files.map((file, index) => {
                              const fileTypeClass = getFileTypeClass(file.name);
                              const fileName = file.name || '';
                              return (
                                <tr key={index} className="tableRow" title={fileName}>
                                  <td className="contentCells">
                                    <a 
                                      className={`stored-edit ${fileTypeClass}`}
                                      href={`/editor?fileName=${encodeURIComponent(fileName)}`}
                                      target="_blank"
                                      style={{ color: '#333333' }}
                                    >
                                      <span style={{ color: '#333333', fontSize: '12px', lineHeight: '16px' }}>{fileName}</span>
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon firstContentCellViewers">
                                    <a
                                      href={`/editor?fileName=${encodeURIComponent(file.name)}&type=desktop&action=view`}
                                      target="_blank"
                                      title="Open in viewer for full size screens"
                                    >
                                      <img 
                                        className="icon-action" 
                                        src="/css/img/desktop.svg" 
                                        alt="Desktop viewer"
                                        onError={(e) => {
                                          console.error('Failed to load desktop.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon">
                                    <a
                                      href={`/editor?fileName=${encodeURIComponent(file.name)}&type=mobile&action=view`}
                                      target="_blank"
                                      title="Open in viewer for mobile devices"
                                    >
                                      <img 
                                        className="icon-action" 
                                        src="/css/img/mobile.svg" 
                                        alt="Mobile viewer"
                                        onError={(e) => {
                                          console.error('Failed to load mobile.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon contentCells-shift">
                                    <a
                                      href={`/editor?fileName=${encodeURIComponent(file.name)}&type=embedded&action=embedded`}
                                      target="_blank"
                                      title="Open in embedded mode"
                                    >
                                      <img 
                                        className="icon-action" 
                                        src="/css/img/embeded.svg" 
                                        alt="Embedded"
                                        onError={(e) => {
                                          console.error('Failed to load embeded.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon">
                                    <a
                                      className="convert-file"
                                      onClick={(e) => {
                                        e.preventDefault();
                                        handleConvertToPdf(file.name, e);
                                      }}
                                      title="Convert"
                                    >
                                      <img 
                                        className="icon-action" 
                                        src="/css/img/convert.svg" 
                                        alt="Convert"
                                        onError={(e) => {
                                          console.error('Failed to load convert.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon downloadContentCellShift">
                                    <a
                                      href={`/download?fileName=${encodeURIComponent(file.name)}`}
                                      target="_blank"
                                      title="Download"
                                    >
                                      <img 
                                        className="icon-download" 
                                        src="/css/img/download.svg" 
                                        alt="Download"
                                        onError={(e) => {
                                          console.error('Failed to load download.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                  <td className="contentCells contentCells-icon contentCells-shift">
                                    <a
                                      className="delete-file"
                                      onClick={(e) => {
                                        e.preventDefault();
                                        handleDelete(file.name, e);
                                      }}
                                      title="Delete"
                                    >
                                      <img 
                                        className="icon-action" 
                                        src="/css/img/delete.svg" 
                                        alt="Delete"
                                        onError={(e) => {
                                          console.error('Failed to load delete.svg:', e.target.src);
                                          e.target.style.display = 'none';
                                        }}
                                      />
                                    </a>
                                  </td>
                                </tr>
                              );
                            })}
                          </tbody>
                        </table>
                      </div>
                    </div>
                  )}
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default IndexPage;


