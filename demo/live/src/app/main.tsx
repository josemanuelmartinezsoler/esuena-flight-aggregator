import { installSampleBackend } from './sampleBackend';

// The sample backend must replace fetch and EventSource before the dashboard makes its first call,
// so the real App is loaded only afterwards.
installSampleBackend();

async function mountDashboard(): Promise<void> {
  const [{ StrictMode, createElement }, { createRoot }, { App }] = await Promise.all([
    import('react'),
    import('react-dom/client'),
    import('../../../../frontend/src/App'),
    import('../../../../frontend/src/assets/fonts/fonts.css'),
    import('../../../../frontend/src/styles.css'),
  ]);
  const rootElement = document.getElementById('root');
  if (rootElement === null) {
    throw new Error('The #root element is missing in app.html');
  }
  createRoot(rootElement).render(createElement(StrictMode, null, createElement(App)));
}

void mountDashboard();
