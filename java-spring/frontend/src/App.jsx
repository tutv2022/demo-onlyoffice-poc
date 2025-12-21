import React from 'react';
import { Routes, Route } from 'react-router-dom';
import IndexPage from './pages/IndexPage';
import EditorPage from './pages/EditorPage';
import ErrorPage from './pages/ErrorPage';

function App() {
  return (
    <Routes>
      <Route path="/" element={<IndexPage />} />
      <Route path="/editor" element={<EditorPage />} />
      <Route path="/error" element={<ErrorPage />} />
    </Routes>
  );
}

export default App;

