import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import Notice from '../components/Notice.jsx';
import { ttsSupported } from '../speech.js';
import { sttSupported } from '../hooks/useSpeechRecognition.js';

const DIFFICULTIES = [
  { value: '', label: 'Any difficulty' },
  { value: 'EASY', label: 'Easy' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HARD', label: 'Hard' },
];
const COUNTS = [3, 5, 8, 10, 15];
const MINUTES_PER_QUESTION = 2;

function difficultyLabel(value) {
  return DIFFICULTIES.find((d) => d.value === (value || ''))?.label ?? 'Any difficulty';
}

export default function SetupPage() {
  const navigate = useNavigate();
  const [topics, setTopics] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [recent, setRecent] = useState([]);

  const [selected, setSelected] = useState([]);
  const [role, setRole] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [count, setCount] = useState(5);

  const [step, setStep] = useState('configure');
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    api.topics().then(setTopics).catch((e) => setLoadError(e.message));
    api.listSessions().then(setRecent).catch(() => { });
  }, []);

  const grouped = useMemo(() => {
    const groups = {};
    (topics || []).forEach((t) => {
      (groups[t.category] ||= []).push(t);
    });
    return groups;
  }, [topics]);

  const available = useMemo(() => {
    if (!topics) return 0;
    return topics
      .filter((t) => selected.includes(t.topic))
      .reduce((sum, t) => {
        const counts = t.counts || {};
        return sum + (difficulty ? counts[difficulty] || 0 : Object.values(counts).reduce((a, b) => a + b, 0));
      }, 0);
  }, [topics, selected, difficulty]);

  const effectiveCount = Math.min(count, available);

  function toggleTopic(topic) {
    setSelected((prev) => (prev.includes(topic) ? prev.filter((t) => t !== topic) : [...prev, topic]));
  }

  async function startInterview() {
    if (starting) return;
    setStarting(true);
    setError('');
    try {
      const session = await api.createSession({
        role: role.trim() || null,
        topics: selected,
        difficulty: difficulty || null,
        questionCount: count,
      });
      navigate(`/interview/${session.id}`);
    } catch (e) {
      setError(e.message);
      setStarting(false);
    }
  }

  if (loadError) {
    return (
      <section className="card">
        <h1>Could not load interview topics</h1>
        <Notice type="error">{loadError}</Notice>
        <p className="muted">Make sure the backend is running on port 8080, then refresh this page.</p>
        <button className="btn" onClick={() => window.location.reload()}>
          Reload
        </button>
      </section>
    );
  }

  if (step === 'review') {
    return (
      <section className="card" aria-labelledby="review-title">
        <h1 id="review-title">Review your interview</h1>
        <dl className="summary">
          <div>
            <dt>Target role</dt>
            <dd>{role.trim() || 'Not specified'}</dd>
          </div>
          <div>
            <dt>Topics</dt>
            <dd>{selected.join(', ')}</dd>
          </div>
          <div>
            <dt>Difficulty</dt>
            <dd>{difficultyLabel(difficulty)}</dd>
          </div>
          <div>
            <dt>Questions</dt>
            <dd>
              {effectiveCount} (about {effectiveCount * MINUTES_PER_QUESTION} minutes)
            </dd>
          </div>
        </dl>
        {count > available && (
          <Notice type="info">
            Only {available} question(s) match your selection, so this interview will have {available}.
          </Notice>
        )}
        <h2>Before you start</h2>
        <ul className="tips">
          <li>The interviewer reads each question aloud. Use "Repeat question" if you missed it.</li>
          <li>Press "Start answering", speak, then "Submit answer". You can edit the transcript before submitting.</li>
          <li>Your browser will ask for microphone access. If it is blocked you can type your answers instead.</li>
        </ul>
        {!sttSupported && (
          <Notice type="info">
            Voice input is not supported in this browser. Use Chrome or Edge for the full experience, or type your answers.
          </Notice>
        )}
        {!ttsSupported && <Notice type="info">This browser cannot read questions aloud. You will read them on screen.</Notice>}
        {error && <Notice type="error">{error}</Notice>}
        <div className="actions">
          <button className="btn" onClick={() => setStep('configure')} disabled={starting}>
            Back
          </button>
          <button className="btn btn-primary" onClick={startInterview} disabled={starting || effectiveCount === 0}>
            {starting ? 'Starting...' : 'Start interview'}
          </button>
        </div>
      </section>
    );
  }

  return (
    <>
      <section className="card" aria-labelledby="setup-title">
        <h1 id="setup-title">Set up your mock interview</h1>
        <p className="muted">
          Choose what you want to be asked. An AI interviewer will read each question aloud, listen to your spoken answer
          and give you a structured report at the end.
        </p>

        {!topics && <p role="status">Loading topics...</p>}

        {topics && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (selected.length > 0) setStep('review');
            }}
          >
            <fieldset>
              <legend>Topics (select one or more)</legend>
              {Object.entries(grouped).map(([category, items]) => (
                <div key={category} className="topic-group">
                  <h2>{category}</h2>
                  <div className="chips">
                    {items.map((t) => (
                      <label key={t.topic} className={`chip ${selected.includes(t.topic) ? 'chip-on' : ''}`}>
                        <input
                          type="checkbox"
                          checked={selected.includes(t.topic)}
                          onChange={() => toggleTopic(t.topic)}
                        />
                        {t.topic}
                      </label>
                    ))}
                  </div>
                </div>
              ))}
            </fieldset>

            <div className="grid-3">
              <label className="field">
                <span>Target role (optional)</span>
                <input
                  type="text"
                  value={role}
                  maxLength={120}
                  placeholder="e.g. Java Full Stack Developer"
                  onChange={(e) => setRole(e.target.value)}
                />
              </label>
              <label className="field">
                <span>Difficulty</span>
                <select value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
                  {DIFFICULTIES.map((d) => (
                    <option key={d.value} value={d.value}>
                      {d.label}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Number of questions</span>
                <select value={count} onChange={(e) => setCount(Number(e.target.value))}>
                  {COUNTS.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            {selected.length > 0 && available === 0 && (
              <Notice type="error">No questions match this topic and difficulty. Try another difficulty.</Notice>
            )}

            <div className="actions">
              <button type="submit" className="btn btn-primary" disabled={selected.length === 0 || available === 0}>
                Review interview
              </button>
            </div>
            {selected.length === 0 && <p className="muted small">Select at least one topic to continue.</p>}
          </form>
        )}
      </section>

      {recent.length > 0 && (
        <section className="card" aria-labelledby="recent-title">
          <h2 id="recent-title">Your recent interviews</h2>
          <ul className="recent">
            {recent.map((s) => {
              const finished = s.status === 'COMPLETED' || s.status === 'ENDED_EARLY';
              return (
                <li key={s.id}>
                  <div>
                    <strong>{s.topics.join(', ')}</strong>
                    <span className="muted small">
                      {' '}
                      · {new Date(s.createdAt).toLocaleString()} · {s.questionCount} questions
                    </span>
                  </div>
                  <div className="recent-actions">
                    {finished && s.overallScore != null && <span className="pill">{s.overallScore}/100</span>}
                    <Link to={finished ? `/report/${s.id}` : `/interview/${s.id}`}>
                      {finished ? 'View report' : 'Resume'}
                    </Link>
                  </div>
                </li>
              );
            })}
          </ul>
        </section>
      )}
    </>
  );
}
