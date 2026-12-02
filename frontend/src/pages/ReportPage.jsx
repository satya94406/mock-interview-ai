import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import Notice from '../components/Notice.jsx';

function scoreClass(value, max) {
  const ratio = value / max;
  if (ratio >= 0.7) return 'good';
  if (ratio >= 0.5) return 'ok';
  return 'low';
}

function Bar({ label, value, max }) {
  return (
    <div className="bar-row">
      <span className="bar-label">{label}</span>
      <div className="bar" role="img" aria-label={`${label}: ${value} out of ${max}`}>
        <div className={`bar-fill bar-${scoreClass(value, max)}`} style={{ width: `${(value / max) * 100}%` }} />
      </div>
      <span className="bar-value">
        {value}/{max}
      </span>
    </div>
  );
}

function QuestionCard({ item, criteria }) {
  const scored = item.evaluationStatus === 'EVALUATED';
  return (
    <article className="card q-report">
      <div className="q-head">
        <h3>
          {item.orderIndex + 1}. {item.text}
        </h3>
        {scored && <span className={`pill pill-${scoreClass(item.overall, 100)}`}>{item.overall}/100</span>}
      </div>
      <div className="badges">
        <span className="badge">{item.category}</span>
        <span className="badge">{item.topic}</span>
        <span className={`badge badge-${item.difficulty?.toLowerCase()}`}>{item.difficulty}</span>
      </div>

      {item.answerStatus === 'SKIPPED' && <p className="muted">You skipped this question.</p>}
      {item.answerStatus === 'NOT_ATTEMPTED' && <p className="muted">Not reached. The interview ended before this question.</p>}

      {item.answerStatus === 'ANSWERED' && (
        <>
          <h4>Your answer (transcript)</h4>
          <blockquote>{item.transcript}</blockquote>

          {scored && (
            <>
              <div className="bars">
                {criteria.map((c) => (
                  <Bar key={c.key} label={c.label} value={item.scores[c.key]} max={10} />
                ))}
              </div>
              <p>
                <strong>Feedback:</strong> {item.feedback}
              </p>
              {item.improvementTip && (
                <p>
                  <strong>To improve:</strong> {item.improvementTip}
                </p>
              )}
              {item.note && <p className="muted">{item.note}</p>}
            </>
          )}

          {item.evaluationStatus === 'UNRELIABLE' && (
            <Notice type="info">Not scored. {item.note}</Notice>
          )}
          {(item.evaluationStatus === 'FAILED' || item.evaluationStatus === 'PENDING') && (
            <Notice type="error">{item.note || 'This answer has not been scored yet.'}</Notice>
          )}
        </>
      )}

      {item.referencePoints && (
        <details>
          <summary>What a strong answer usually covers</summary>
          <p>{item.referencePoints}</p>
        </details>
      )}
    </article>
  );
}

export default function ReportPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [report, setReport] = useState(null);
  const [state, setState] = useState('loading');
  const [error, setError] = useState('');
  const started = useRef(false);

  const evaluate = useCallback(async () => {
    setState('evaluating');
    setError('');
    try {
      setReport(await api.evaluate(id));
      setState('ready');
    } catch (e) {
      setError(e.message);
      setState('error');
    }
  }, [id]);

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    (async () => {
      try {
        const r = await api.getReport(id);
        setReport(r);
        if (r.evaluationComplete) setState('ready');
        else await evaluate();
      } catch (e) {
        if (e.status === 409) {
          navigate(`/interview/${id}`, { replace: true });
        } else {
          setError(e.message);
          setState('error');
        }
      }
    })();
  }, [id, evaluate, navigate]);

  if (!report) {
    return (
      <section className="card">
        {state === 'error' ? (
          <>
            <h1>Could not load the report</h1>
            <Notice type="error">{error}</Notice>
            <div className="actions">
              <button className="btn" onClick={() => window.location.reload()}>
                Try again
              </button>
              <Link className="btn btn-primary" to="/">
                Back to setup
              </Link>
            </div>
          </>
        ) : (
          <p role="status">Loading your report...</p>
        )}
      </section>
    );
  }

  return (
    <div className="report">
      <section className="card">
        <h1>Interview report</h1>
        <p className="muted">
          {report.role ? `${report.role} · ` : ''}
          {report.topics.join(', ')} · {report.difficulty || 'Any difficulty'} ·{' '}
          {new Date(report.createdAt).toLocaleString()}
        </p>

        {state === 'evaluating' && (
          <Notice type="info">Scoring your answers. This can take up to a minute. Your transcripts are already saved.</Notice>
        )}
        {state === 'error' && (
          <Notice
            type="error"
            action={
              <button className="btn btn-small" onClick={evaluate}>
                Retry evaluation
              </button>
            }
          >
            {error}
          </Notice>
        )}
        {state === 'ready' && !report.evaluationComplete && (
          <Notice
            type="error"
            action={
              <button className="btn btn-small" onClick={evaluate}>
                Retry evaluation
              </button>
            }
          >
            {report.failedCount} answer(s) could not be scored because the evaluation service failed.
          </Notice>
        )}

        <div className="overview">
          <div className="score-box" aria-label="Overall score">
            {report.overallScore != null ? (
              <>
                <span className={`score-number score-${scoreClass(report.overallScore, 100)}`}>{report.overallScore}</span>
                <span className="score-max">/ 100</span>
              </>
            ) : (
              <span className="score-none">Not scored</span>
            )}
          </div>
          <p className="summary-text">{report.summary}</p>
        </div>
      </section>

      {report.scoredCount > 0 && (
        <section className="card">
          <h2>Average by criterion</h2>
          <div className="bars">
            {report.criteria.map((c) => (
              <Bar key={c.key} label={c.label} value={report.criteriaAverages[c.key]} max={10} />
            ))}
          </div>
          <div className="two-col">
            <div>
              <h3>Strengths</h3>
              <ul>
                {report.strengths.map((s) => (
                  <li key={s}>{s}</li>
                ))}
              </ul>
            </div>
            <div>
              <h3>Areas to improve</h3>
              <ul>
                {report.improvements.map((s) => (
                  <li key={s}>{s}</li>
                ))}
              </ul>
            </div>
          </div>
        </section>
      )}

      <h2 className="section-title">Question by question</h2>
      {report.items.map((item) => (
        <QuestionCard key={item.questionId} item={item} criteria={report.criteria} />
      ))}

      <section className="card">
        <h2>How answers are evaluated</h2>
        <p>
          Each answer is scored from 0 to 10 on five criteria by an AI model that is given the question, a short list of
          key points a strong answer covers, and your transcript. The per-answer score is the average of the five criteria
          (shown out of 100) and the overall score is the average of all reliably scored answers. These numbers are
          computed by the server, not written by the AI.
        </p>
        <ul>
          {report.criteria.map((c) => (
            <li key={c.key}>
              <strong>{c.label}:</strong> {c.description}
            </li>
          ))}
        </ul>
        <p className="muted">
          Limits to keep in mind: speech-to-text can mis-hear technical terms, and AI scoring is a guide rather than a
          verdict. Answers that are too short or unclear are shown as "Not scored" instead of receiving a made-up number.
        </p>
      </section>

      <div className="actions no-print">
        <Link className="btn btn-primary" to="/">
          Start a new interview
        </Link>
        <button className="btn" onClick={() => window.print()}>
          Print or save as PDF
        </button>
      </div>
    </div>
  );
}
