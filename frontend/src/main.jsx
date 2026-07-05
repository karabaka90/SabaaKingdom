import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import 'bootstrap/dist/css/bootstrap.min.css';
import App from './App.jsx';
import './styles.css';
import { UiLanguageProvider } from './i18n/index.js';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <UiLanguageProvider>
        <App />
      </UiLanguageProvider>
    </BrowserRouter>
  </React.StrictMode>
);
