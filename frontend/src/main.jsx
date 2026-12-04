import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import 'bootstrap/dist/css/bootstrap.min.css';
import App from './App.jsx';
import './styles.css';
import { UiLanguageProvider } from './i18n/index.js';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    {/* BASE_URL = '/' en production Render ; '/<dépôt>/' pour la démo GitHub Pages. */}
    <BrowserRouter basename={import.meta.env.BASE_URL}>
      <UiLanguageProvider>
        <App />
      </UiLanguageProvider>
    </BrowserRouter>
  </React.StrictMode>
);
