import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import './assets/fonts/fonts.css';
import './styles.css';

const rootElement = document.getElementById('root');
if (rootElement === null) {
  throw new Error('The #root element is missing in index.html');
}

createRoot(rootElement).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
