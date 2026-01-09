import React, { useEffect, useRef, useState } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { apiService } from '../services/api';
import './EditorPage.css';

const EditorPage = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const editorRef = useRef(null);
  const [config, setConfig] = useState(null);
  const [docserviceApiUrl, setDocserviceApiUrl] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [saveStatus, setSaveStatus] = useState(null);

  const fileName = searchParams.get('fileName');
  const action = searchParams.get('action') || 'edit';
  const type = searchParams.get('type') || 'desktop';
  const actionLink = searchParams.get('actionLink');

  useEffect(() => {
    if (!fileName) {
      setError('File name is required');
      setLoading(false);
      return;
    }

    // Load both config and API URL
    const loadData = async () => {
      try {
        // Load editor config first (it contains docserviceApiUrl)
        const params = {
          fileName,
          action,
          type,
          ...(actionLink && { actionLink }),
        };
        const editorResponse = await apiService.getEditorConfig(params);
        console.log('Editor config response:', editorResponse.data);
        
        // Extract model from response
        if (editorResponse.data.model) {
          setConfig(editorResponse.data.model);
        } else {
          setConfig(editorResponse.data);
        }
        
        // Get docserviceApiUrl from editor response (more reliable)
        const apiUrl = editorResponse.data.docserviceApiUrl || '';
        if (!apiUrl) {
          // Fallback to index endpoint
          const indexResponse = await apiService.getIndexData();
          const fallbackUrl = indexResponse.data.docserviceApiUrl || '';
          setDocserviceApiUrl(fallbackUrl);
          if (!fallbackUrl) {
            setError('DocumentServer API URL is not configured. Please check your DocumentServer is running and configured in application.properties');
            setLoading(false);
            return;
          }
        } else {
          setDocserviceApiUrl(apiUrl);
        }
        
        setLoading(false);
      } catch (err) {
        console.error('Error loading editor data:', err);
        setError('Failed to load editor configuration: ' + (err.response?.data?.message || err.message));
        setLoading(false);
      }
    };

    loadData();

    return () => {
      if (window.docEditor) {
        window.docEditor.destroyEditor();
      }
    };
  }, [fileName, action, type, actionLink]);

  // Event handlers - defined before initializeEditor
  const onAppReady = () => {
    console.log('Document editor ready');
  };

  const onDocumentStateChange = (event) => {
    const title = document.title.replace(/^\*/g, '');
    document.title = (event.data ? '*' : '') + title;
    
    // If document state changed to saved (no unsaved changes) and we were saving
    if (!event.data && saveStatus === 'saving') {
      setSaveStatus('saved');
      setTimeout(() => setSaveStatus(null), 2000);
    }
  };

  const onRequestEditRights = () => {
    navigate(`/editor?fileName=${encodeURIComponent(fileName)}&action=edit`);
  };

  const onError = (event) => {
    if (event) console.error('Editor error:', event.data);
  };

  const onOutdatedVersion = () => {
    window.location.reload();
  };

  const onMakeActionLink = (event) => {
    const actionData = event.data;
    const linkParam = JSON.stringify(actionData);
    const currentUrl = new URL(window.location.href);
    currentUrl.searchParams.set('actionLink', linkParam);
    if (window.docEditor) {
      window.docEditor.setActionLink(currentUrl.toString());
    }
  };

  const onRequestClose = () => {
    if (window.docEditor) {
      window.docEditor.destroyEditor();
    }
    navigate('/');
  };

  const onUserActionRequired = () => {
    console.log('User action required');
  };

  const onMetaChange = (event) => {
    if (event.data.favorite !== undefined) {
      const favorite = !!event.data.favorite;
      const title = document.title.replace(/^\☆/g, '');
      document.title = (favorite ? '☆' : '') + title;
      if (window.docEditor) {
        window.docEditor.setFavorite(favorite);
      }
    }
    console.log('onMetaChange:', event.data);
  };

  const onRequestInsertImage = async (event) => {
    try {
      const response = await apiService.getEditorConfig({ fileName, action, type });
      const dataInsertImage = response.data.dataInsertImage;
      const temp = Object.assign({}, { c: event.data.c }, dataInsertImage);
      if (window.docEditor) {
        window.docEditor.insertImage(temp);
      }
    } catch (err) {
      console.error('Error inserting image:', err);
    }
  };

  const onRequestSelectDocument = async (event) => {
    try {
      const response = await apiService.getEditorConfig({ fileName, action, type });
      const dataDocument = JSON.parse(response.data.dataDocument);
      const temp = Object.assign({}, { c: event.data.c }, dataDocument);
      if (window.docEditor) {
        window.docEditor.setRequestedDocument(temp);
      }
    } catch (err) {
      console.error('Error selecting document:', err);
    }
  };

  const onRequestSelectSpreadsheet = async (event) => {
    try {
      const response = await apiService.getEditorConfig({ fileName, action, type });
      const dataSpreadsheet = JSON.parse(response.data.dataSpreadsheet);
      const temp = Object.assign({}, { c: event.data.c }, dataSpreadsheet);
      if (window.docEditor) {
        window.docEditor.setRequestedSpreadsheet(temp);
      }
    } catch (err) {
      console.error('Error selecting spreadsheet:', err);
    }
  };

  const onRequestSaveAs = async (event) => {
    try {
      const data = {
        title: event.data.title,
        url: event.data.url,
      };
      const response = await apiService.saveAs(data);
      console.log('Save as response:', response.data);
      if (window.docEditor && response.data.file) {
        window.docEditor.showMessage(response.data.file);
      }
    } catch (err) {
      console.error('Error saving as:', err);
    }
  };

  const onRequestRename = async (event) => {
    try {
      const data = {
        fileName: event.data,
        fileKey: config?.document?.key,
        fileType: config?.document?.fileType,
      };
      await apiService.rename(data);
    } catch (err) {
      console.error('Error renaming:', err);
    }
  };

  const onRequestOpen = async (event) => {
    try {
      const response = await apiService.reference(event.data);
      if (response.data.error) {
        if (window.docEditor) {
          window.docEditor.showMessage(response.data.error);
        }
        return;
      }
      window.open(response.data.link, event.data.windowName);
    } catch (err) {
      console.error('Error opening file:', err);
    }
  };

  const onRequestRefreshFile = async () => {
    try {
      const permissions = JSON.stringify(config?.document?.permissions || {});
      const response = await apiService.refreshConfig(fileName, permissions);
      if (window.docEditor && response.data) {
        window.docEditor.refreshFile(response.data);
      }
    } catch (err) {
      console.error('Error refreshing file:', err);
    }
  };

  const onRequestUsers = async (event) => {
    try {
      const response = await apiService.getEditorConfig({ fileName, action, type });
      const users = response.data.usersForMentions || [];
      if (window.docEditor) {
        window.docEditor.setUsers({
          c: event.data.c,
          users: users,
        });
      }
    } catch (err) {
      console.error('Error getting users:', err);
    }
  };

  const onRequestSendNotify = (event) => {
    console.log('onRequestSendNotify:', event.data);
  };

  const onRequestReferenceData = async (event) => {
    try {
      const response = await apiService.reference(event.data);
      if (window.docEditor) {
        window.docEditor.setReferenceData(response.data);
      }
    } catch (err) {
      console.error('Error getting reference data:', err);
    }
  };

  const onRequestReferenceSource = async () => {
    try {
      const response = await apiService.getFiles();
      const fileList = response.data;
      const firstXlsx = fileList.find((file) => file.title?.endsWith('.xlsx'));
      if (firstXlsx) {
        const refResponse = await apiService.reference({ path: firstXlsx.title });
        if (window.docEditor) {
          window.docEditor.setReferenceSource(refResponse.data);
        }
      }
    } catch (err) {
      console.error('Error getting reference source:', err);
    }
  };

  const onRequestHistory = async () => {
    try {
      const response = await apiService.getHistory(fileName);
      if (window.docEditor) {
        window.docEditor.refreshHistory(response.data);
      }
    } catch (err) {
      console.error('Error getting history:', err);
    }
  };

  const onRequestHistoryData = async (event) => {
    try {
      const version = event.data;
      const response = await apiService.getHistoryData(fileName, version);
      if (window.docEditor) {
        window.docEditor.setHistoryData(response.data);
      }
    } catch (err) {
      console.error('Error getting history data:', err);
    }
  };

  const onRequestHistoryClose = () => {
    window.location.reload();
  };

  const onRequestRestore = async (event) => {
    try {
      const payload = {
        fileName: fileName,
        version: event.data.version,
        url: event.data.url,
      };
      const response = await apiService.restore(payload);
      if (window.docEditor) {
        if (response.data.success && !response.data.error) {
          const historyResponse = await apiService.getHistory(fileName);
          window.docEditor.refreshHistory(historyResponse.data);
        } else {
          window.docEditor.showMessage(response.data.error);
        }
      }
    } catch (err) {
      console.error('Error restoring:', err);
    }
  };

  const handleSave = async (e) => {
    e.preventDefault();
    e.stopPropagation();
    
    if (!fileName) {
      console.error('File name not available');
      setSaveStatus('error');
      setTimeout(() => setSaveStatus(null), 3000);
      return;
    }

    try {
      setSaveStatus('saving');
      
      // Call backend API to send FORCESAVE command to DocumentServer
      const response = await apiService.forceSave(fileName);
      
      if (response.data.error) {
        console.error('Force save error:', response.data.error);
        setSaveStatus('error');
        setTimeout(() => setSaveStatus(null), 3000);
        return;
      }
      
      console.log('Force save command sent successfully:', response.data);
      
      // The save will be processed by DocumentServer and callback will be received
      // We'll detect completion via onDocumentStateChange when event.data becomes false
      // Set a timeout as fallback in case the event doesn't fire
      setTimeout(() => {
        if (saveStatus === 'saving') {
          // Assume save completed if still in saving state after 3 seconds
          setSaveStatus('saved');
          setTimeout(() => setSaveStatus(null), 2000);
        }
      }, 3000);
      
    } catch (err) {
      console.error('Error saving document:', err);
      setSaveStatus('error');
      setTimeout(() => setSaveStatus(null), 3000);
    }
  };

  const initializeEditor = () => {
    if (!window.DocsAPI || !config) {
      console.error('Missing DocsAPI or config:', { 
        DocsAPI: !!window.DocsAPI, 
        config: !!config,
        editorRef: !!editorRef.current 
      });
      return;
    }

    if (!editorRef.current) {
      console.error('Editor ref is not available');
      setError('Editor container element is not available');
      return;
    }

    try {
      // Deep clone the config to avoid mutating the original
      const editorConfig = JSON.parse(JSON.stringify(config));
      
      // Handle Anonymous user name
      if (editorConfig.editorConfig?.user?.name === "Anonymous") {
        editorConfig.editorConfig.user.name = "";
      }
      
      // Ensure document URL is accessible
      if (!editorConfig.document?.url) {
        console.error('Document URL is missing in config:', editorConfig);
        setError('Document URL is missing in configuration');
        return;
      }
      
      // Set up event handlers
      editorConfig.events = {
        onAppReady: onAppReady,
        onDocumentStateChange: onDocumentStateChange,
        onUserActionRequired: onUserActionRequired,
        onError: onError,
        onOutdatedVersion: onOutdatedVersion,
        onMakeActionLink: onMakeActionLink,
        onMetaChange: onMetaChange,
        onRequestInsertImage: onRequestInsertImage,
        onRequestSelectDocument: onRequestSelectDocument,
        onRequestSelectSpreadsheet: onRequestSelectSpreadsheet,
      };

      // Add additional events for non-anonymous users
      const userId = editorConfig.editorConfig?.user?.id;
      if (userId && userId !== "4" && userId !== 4) {
        editorConfig.events.onRequestRefreshFile = onRequestRefreshFile;
        editorConfig.events.onRequestClose = onRequestClose;
        editorConfig.events.onRequestUsers = onRequestUsers;
        editorConfig.events.onRequestSaveAs = onRequestSaveAs;
        editorConfig.events.onRequestSendNotify = onRequestSendNotify;
        editorConfig.events.onRequestRename = onRequestRename;
        editorConfig.events.onRequestReferenceData = onRequestReferenceData;
        editorConfig.events.onRequestEditRights = onRequestEditRights;
        editorConfig.events.onRequestOpen = onRequestOpen;
        editorConfig.events.onRequestHistory = onRequestHistory;
        editorConfig.events.onRequestHistoryData = onRequestHistoryData;
        editorConfig.events.onRequestReferenceSource = onRequestReferenceSource;
        
        if (userId !== "3" && userId !== 3) {
          editorConfig.events.onRequestHistoryClose = onRequestHistoryClose;
          editorConfig.events.onRequestRestore = onRequestRestore;
        }
      }

      // Set width and height at root level
      editorConfig.width = '100%';
      editorConfig.height = '100%';

      console.log('Initializing editor with config:', JSON.stringify(editorConfig, null, 2));
      console.log('Editor container element:', editorRef.current);
      console.log('DocsAPI available:', !!window.DocsAPI);
      console.log('DocsAPI.DocEditor available:', !!window.DocsAPI?.DocEditor);
      
      // Use the element ID string (OnlyOffice DocEditor accepts string ID)
      const editorId = editorRef.current?.id || 'iframeEditor';
      
      // Initialize the editor - use ID string like the original template
      window.docEditor = new window.DocsAPI.DocEditor(editorId, editorConfig);
      
      console.log('Editor initialized successfully, docEditor:', window.docEditor);
    } catch (err) {
      console.error('Error initializing editor:', err);
      console.error('Error stack:', err.stack);
      setError('Failed to initialize editor: ' + err.message);
    }
  };

  useEffect(() => {
    if (!config || !docserviceApiUrl || !editorRef.current) {
      console.log('Waiting for dependencies:', { 
        config: !!config, 
        docserviceApiUrl: !!docserviceApiUrl, 
        editorRef: !!editorRef.current 
      });
      return;
    }

    // Check if script is already loaded
    if (window.DocsAPI) {
      console.log('DocsAPI already available, initializing editor');
      initializeEditor();
      return;
    }

    // Check if script already exists in DOM
    const existingScript = document.querySelector(`script[src="${docserviceApiUrl}"]`);
    if (existingScript) {
      console.log('Script already in DOM, waiting for load');
      if (window.DocsAPI) {
        initializeEditor();
      } else {
        existingScript.addEventListener('load', () => {
          console.log('Existing script loaded');
          initializeEditor();
        });
      }
      return;
    }

    // Load OnlyOffice DocumentServer API script
    console.log('Loading OnlyOffice API script from:', docserviceApiUrl);
    const script = document.createElement('script');
    script.src = docserviceApiUrl;
    script.async = true;
    script.onload = () => {
      console.log('OnlyOffice API script loaded successfully');
      // Small delay to ensure DocsAPI is fully available
      setTimeout(() => {
        if (window.DocsAPI) {
          initializeEditor();
        } else {
          console.error('DocsAPI not available after script load');
          setError('OnlyOffice DocumentServer API failed to initialize');
        }
      }, 100);
    };
    script.onerror = (err) => {
      console.error('Failed to load OnlyOffice DocumentServer API from:', docserviceApiUrl, err);
      setError(`Failed to load OnlyOffice DocumentServer API from ${docserviceApiUrl}. 
        Please check:
        1. DocumentServer is running on ${docserviceApiUrl.replace('/web-apps/apps/api/documents/api.js', '')}
        2. DocumentServer URL is correctly configured in application.properties (docservice.url)
        3. No CORS or network issues are blocking the request`);
    };
    
    document.head.appendChild(script);

    return () => {
      // Don't remove script on cleanup as it might be needed for other editor instances
    };
  }, [config, docserviceApiUrl]);

  const handleSaveClick = async (e) => {
    e.preventDefault();
    e.stopPropagation();
    
    console.log('Save button clicked!', { fileName, docEditor: !!window.docEditor });
    
    if (!fileName) {
      console.error('File name not available');
      setSaveStatus('error');
      setTimeout(() => setSaveStatus(null), 3000);
      return;
    }

    try {
      setSaveStatus('saving');
      
      // Call backend API to send FORCESAVE command to DocumentServer
      const response = await apiService.forceSave(fileName);
      
      if (response.data.error) {
        console.error('Force save error:', response.data.error);
        
        // Check if it's the "no changes" error - this is expected if document hasn't been modified
        const errorMsg = response.data.error.toLowerCase();
        if (errorMsg.includes('no changes') || errorMsg.includes('no changes were applied')) {
          // Document hasn't been modified, show as saved since there's nothing to save
          console.log('No changes to save - document is already up to date');
          setSaveStatus('saved');
          setTimeout(() => setSaveStatus(null), 2000);
          return;
        }
        
        // Other errors - show as error
        setSaveStatus('error');
        setTimeout(() => setSaveStatus(null), 3000);
        return;
      }
      
      console.log('Force save command sent successfully:', response.data);
      
      // The save will be processed by DocumentServer and callback will be received
      // We'll detect completion via onDocumentStateChange when event.data becomes false
      // Set a timeout as fallback in case the event doesn't fire
      setTimeout(() => {
        setSaveStatus((currentStatus) => {
          if (currentStatus === 'saving') {
            // Assume save completed if still in saving state after 3 seconds
            setTimeout(() => setSaveStatus(null), 2000);
            return 'saved';
          }
          return currentStatus;
        });
      }, 3000);
      
    } catch (err) {
      console.error('Error saving document:', err);
      setSaveStatus('error');
      setTimeout(() => setSaveStatus(null), 3000);
    }
  };

  if (loading) {
    return (
      <div className="editor-loading">
        <div>Loading editor...</div>
        <div style={{ fontSize: '12px', marginTop: '10px', color: '#666' }}>
          {!docserviceApiUrl && 'Loading DocumentServer API URL...'}
          {docserviceApiUrl && !config && 'Loading editor configuration...'}
          {config && docserviceApiUrl && 'Initializing editor...'}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="editor-error">
        <div>Error: {error}</div>
        <button 
          onClick={() => window.location.reload()} 
          style={{ marginTop: '10px', padding: '8px 16px', cursor: 'pointer' }}
        >
          Retry
        </button>
      </div>
    );
  }

  if (!config) {
    return <div className="editor-error">No configuration available</div>;
  }

  return (
    <div className="editor-page" style={{ 
      width: '100%', 
      height: '100vh', 
      display: 'flex', 
      flexDirection: 'column',
      overflow: 'hidden',
      position: 'relative'
    }}>
      {/* Save Button Header */}
      <div 
        className="editor-save-header"
        style={{
          padding: '10px',
          backgroundColor: '#f5f5f5',
          borderBottom: '1px solid #ddd',
          display: 'flex',
          alignItems: 'center',
          gap: '10px',
          flexShrink: 0,
          minHeight: '50px',
          width: '100%',
          boxSizing: 'border-box'
        }}
      >
        {saveStatus && (
          <span style={{
            fontSize: '12px',
            color: saveStatus === 'saved' ? '#4CAF50' : saveStatus === 'saving' ? '#2196F3' : '#f44336',
            fontWeight: '500',
            backgroundColor: 'white',
            padding: '4px 8px',
            borderRadius: '4px',
            boxShadow: '0 2px 4px rgba(0,0,0,0.2)',
            pointerEvents: 'none'
          }}>
            {saveStatus === 'saved' && '✓ Saved'}
            {saveStatus === 'saving' && 'Saving...'}
            {saveStatus === 'error' && 'Save failed'}
          </span>
        )}
        <button
          onClick={handleSaveClick}
          onMouseDown={(e) => {
            e.preventDefault();
            e.stopPropagation();
            console.log('Button mousedown event');
          }}
          disabled={saveStatus === 'saving'}
          style={{
            padding: '8px 16px',
            backgroundColor: saveStatus === 'saved' ? '#4CAF50' : '#2196F3',
            color: 'white',
            border: 'none',
            borderRadius: '4px',
            cursor: saveStatus === 'saving' ? 'not-allowed' : 'pointer',
            opacity: saveStatus === 'saving' ? 0.6 : 1,
            fontSize: '14px',
            fontWeight: '500',
            transition: 'background-color 0.3s ease',
            boxShadow: '0 2px 4px rgba(0,0,0,0.2)',
            pointerEvents: 'auto',
            position: 'relative',
            zIndex: 10001,
            userSelect: 'none',
            visibility: 'visible',
            display: 'inline-block'
          }}
        >
          {saveStatus === 'saving' ? 'Saving...' : saveStatus === 'saved' ? 'Saved' : 'Save'}
        </button>
      </div>

      {/* OnlyOffice Editor Iframe */}
      <div 
        id="iframeEditor" 
        ref={editorRef} 
        className="editor-iframe-container"
        style={{ 
          flex: 1,
          width: '100%', 
          height: '100%',
          overflow: 'hidden',
          position: 'relative',
          zIndex: 1,
          minHeight: 0 // Important for flex children
        }}
      ></div>
    </div>
  );
};

export default EditorPage;

