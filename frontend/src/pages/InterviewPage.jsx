import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, uuid } from '../api.js';
import Notice from '../components/Notice.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import useSpeechRecognition, { sttSupported } from '../hooks/useSpeechRecognition.js';
import { cancelSpeech, speak, ttsSupported } from '../speech.js';

const draftKey = (questionId) => `draft:${questionId}`;

function micMessage(code) {
  switch (code) {
    case 'not-allowed':
    case 'service-not-allowed':
      return 'Microphone access is blocked. Click the lock icon in the address bar, allow the microphone, then press "Start answering" again. You can also type your answer below.';
    case 'audio-capture':
      return 'No working microphone was found. Check that it is plugged in and not used by another app, or type your answer below.';
    case 'network':
      return 'The speech service could not be reached. Check your connection and try again. What was captured so far is kept, and you can type the rest.';
    case 'unsupported':
      return 'Voice input is not supported in this browser. Use Chrome or Edge, or type your answer below.';
    default:
      return `Voice capture stopped unexpectedly (${code}). You can try again or type your answer below.`;
  }
}

export default function InterviewPage() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [session, setSession] = useState(null);
  const [fatal, setFatal] = useState('');
  const [phase, setPhase] = useState('loading');
  const [transcript, setTranscript] = useState('');
  const [notice, setNotice] = useState(null);

  const transcriptRef = useRef('');
  const currentIdRef = useRef(null);
  const keyByQuestion = useRef({});
  const startedAt = useRef(Date.now());
  const busy = useRef(false);

  const current = session ? session.questions[session.currentIndex] : null;
  currentIdRef.current = current?.id ?? null;

  const setText = useCallback((value, { persist = true } = {}) => {
    transcriptRef.current = value;
    setTranscript(value);
    if (persist && currentIdRef.current) {
      try {
        localStorage.setItem(draftKey(currentIdRef.current), value);
      } catch {
      }
    }
  }, []);

  const recognition = useSpeechRecognition({
    lang: 'en-US',
    onFinal: (text) => setText(`${transcriptRef.current} ${text}`.trim()),
    onError: (code) => {
      setPhase('ready');
      setNotice({ type: 'error', text: micMessage(code) });
    },
  });

  const load = useCallback(async () => {
    try {
      const s = await api.getSession(id);
      if (s.status === 'COMPLETED' || s.status === 'ENDED_EARLY') {
        navigate(`/report/${id}`, { replace: true });
        return;
      }
      setSession(s);
      setPhase('ready');
    } catch (e) {
      setFatal(e.message);
    }
  }, [id, navigate]);

  useEffect(() => {
    load();
    return () => cancelSpeech();
  }, [load]);

  function hearQuestion() {
    if (!current) return;
    if (!ttsSupported) {
      setNotice({ type: 'info', text: 'This browser cannot read questions aloud. Please read the question on screen.' });
      setPhase('ready');
      return;
    }
    setPhase('speaking');
    speak(current.text, {
      onEnd: () => setPhase((p) => (p === 'speaking' ? 'ready' : p)),
      onError: (err) => {
        setPhase((p) => (p === 'speaking' ? 'ready' : p));
        if (err !== 'interrupted' && err !== 'canceled') {
          setNotice({
            type: 'info',
            text: 'Audio could not play automatically. Press "Repeat question" to hear it.',
          });
        }
      },
    });
  }

  const currentId = current?.id;
  useEffect(() => {
    if (!currentId) return;
    let draft = '';
    try {
      draft = localStorage.getItem(draftKey(currentId)) || '';
    } catch {
    }
    setText(draft, { persist: false });
    startedAt.current = Date.now();
    hearQuestion();
  }, [currentId]);

  function startAnswering() {
    if (phase === 'processing' || phase === 'listening') return;
    cancelSpeech();
    setNotice(null);
    if (!sttSupported) {
      setPhase('ready');
      setNotice({ type: 'info', text: micMessage('unsupported') });
      return;
    }
    setPhase('listening');
    recognition.start();
  }

  async function stopAnswering() {
    await recognition.stop();
    setPhase((p) => (p === 'listening' ? 'ready' : p));
  }

  async function submit(skipped) {
    if (busy.current || !current) return;
    busy.current = true;
    cancelSpeech();
    setNotice(null);
    try {
      await recognition.stop();
      const text = transcriptRef.current.trim();
      if (!skipped && !text) {
        setPhase('ready');
        setNotice({ type: 'error', text: 'Your answer is empty. Record or type an answer, or skip this question.' });
        return;
      }

      setPhase('processing');
      let key = keyByQuestion.current[current.id];
      if (!key) {
        key = uuid();
        keyByQuestion.current[current.id] = key;
      }
      const updated = await api.submitAnswer(id, {
        questionId: current.id,
        transcript: skipped ? null : text,
        skipped,
        durationSec: Math.min(86400, Math.round((Date.now() - startedAt.current) / 1000)),
        idempotencyKey: key,
      });

      try {
        localStorage.removeItem(draftKey(current.id));
      } catch {
      }
      if (updated.status === 'COMPLETED' || updated.status === 'ENDED_EARLY') {
        navigate(`/report/${id}`);
      } else {
        setSession(updated);
        setPhase('ready');
      }
    } catch (e) {
      if (e.status === 409) {
        await load();
      } else {
        setPhase('ready');
        setNotice({
          type: 'error',
          text: `${e.message} Your answer is saved on this device. Press "Submit answer" to try again.`,
        });
      }
    } finally {
      busy.current = false;
    }
  }

  async function endInterview() {
    if (busy.current) return;
    if (!window.confirm('End the interview now? Questions you have not answered will not be scored.')) return;
    busy.current = true;
    setPhase('processing');
    try {
      await recognition.stop();
      cancelSpeech();
      await api.endSession(id);
      navigate(`/report/${id}`);
    } catch (e) {
      setPhase('ready');
      setNotice({ type: 'error', text: `${e.message} The interview was not ended. Please try again.` });
    } finally {
      busy.current = false;
    }
  }

  if (fatal) {
    return (
      <section className="card">
        <h1>Could not open this interview</h1>
        <Notice type="error">{fatal}</Notice>
        <div className="actions">
          <button className="btn" onClick={() => window.location.reload()}>
            Try again
          </button>
          <Link className="btn btn-primary" to="/">
            Back to setup
          </Link>
        </div>
      </section>
    );
  }

  if (!session || !current) {
    return (
      <section className="card">
        <p role="status">Loading your interview...</p>
      </section>
    );
  }

  const total = session.questionCount;
  const index = session.currentIndex;
  const processing = phase === 'processing';
  const listening = phase === 'listening';
  const lastQuestion = index === total - 1;

  return (
    <section className="interview" aria-label="Mock interview">
      {session.notice && <Notice type="info">{session.notice}</Notice>}

      <div className="progress-row">
        <strong>
          Question {index + 1} of {total}
        </strong>
        <StatusBadge phase={phase} />
      </div>
      <div
        className="progress"
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={index}
        aria-label="Interview progress"
      >
        <div className="progress-bar" style={{ width: `${(index / total) * 100}%` }} />
      </div>

      <article className="card question-card">
        <div className="badges">
          <span className="badge">{current.category}</span>
          <span className="badge">{current.topic}</span>
          <span className={`badge badge-${current.difficulty?.toLowerCase()}`}>{current.difficulty}</span>
        </div>
        <h1 className="question-text">{current.text}</h1>
      </article>

      {notice && <Notice type={notice.type}>{notice.text}</Notice>}

      <div className="card">
        <label htmlFor="transcript" className="label">
          Your answer <span className="muted">(spoken text appears here. You can edit it before submitting)</span>
        </label>
        <textarea
          id="transcript"
          rows={6}
          value={transcript}
          disabled={processing}
          placeholder={
            sttSupported
              ? 'Press "Start answering" and speak, or type your answer here...'
              : 'Voice input is unavailable in this browser. Type your answer here...'
          }
          onChange={(e) => setText(e.target.value)}
        />
        {recognition.interim && (
          <p className="interim" aria-live="off">
            Hearing: {recognition.interim}
          </p>
        )}
      </div>

      <div className="controls">
        <button className="btn" onClick={hearQuestion} disabled={processing || listening}>
          Repeat question
        </button>
        {listening ? (
          <button className="btn btn-record" onClick={stopAnswering} disabled={processing}>
            Stop recording
          </button>
        ) : (
          <button className="btn" onClick={startAnswering} disabled={processing}>
            Start answering
          </button>
        )}
        <button
          className="btn btn-primary"
          onClick={() => submit(false)}
          disabled={processing || transcript.trim().length === 0}
        >
          {processing ? 'Saving...' : lastQuestion ? 'Submit and finish' : 'Submit answer'}
        </button>
        <button className="btn" onClick={() => submit(true)} disabled={processing}>
          Skip question
        </button>
        <button className="btn btn-danger" onClick={endInterview} disabled={processing}>
          End interview
        </button>
      </div>
    </section>
  );
}
