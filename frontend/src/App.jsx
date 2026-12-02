import { useEffect, useState } from 'react';
import { Link, Route, Routes } from 'react-router-dom';
import Notice from './components/Notice.jsx';
import InterviewPage from './pages/InterviewPage.jsx';
import ReportPage from './pages/ReportPage.jsx';
import SetupPage from './pages/SetupPage.jsx';

function useOnline() {
  const [online, setOnline] = useState(typeof navigator === 'undefined' ? true : navigator.onLine);
  useEffect(() => {
    const up = () => setOnline(true);
    const down = () => setOnline(false);
    window.addEventListener('online', up);
    window.addEventListener('offline', down);
    return () => {
      window.removeEventListener('online', up);
      window.removeEventListener('offline', down);
    };
  }, []);
  return online;
}

export default function App() {
  const online = useOnline();
  return (
    <div className="app">
      <a className="skip-link" href="#main">
        Skip to main content
      </a>
      <header className="topbar">
        <Link to="/" className="brand">
          MockInterview<span>AI</span>
        </Link>
        <span className="tagline">Voice interview practice</span>
      </header>
      {!online && (
        <Notice type="error">
          You are offline. Your answers are kept on this device; reconnect to save and continue.
        </Notice>
      )}
      <main id="main">
        <Routes>
          <Route path="/" element={<SetupPage />} />
          <Route path="/interview/:id" element={<InterviewPage />} />
          <Route path="/report/:id" element={<ReportPage />} />
          <Route
            path="*"
            element={
              <section className="card">
                <h1>Page not found</h1>
                <Link to="/">Back to setup</Link>
              </section>
            }
          />
        </Routes>
      </main>
    </div>
  );
}
