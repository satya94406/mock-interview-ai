const LABELS = {
  loading: 'Loading',
  ready: 'Ready',
  speaking: 'Speaking',
  listening: 'Listening',
  processing: 'Processing',
};

export default function StatusBadge({ phase }) {
  return (
    <span className={`status status-${phase}`} role="status" aria-live="polite">
      <span className="status-dot" aria-hidden="true" />
      {LABELS[phase] || phase}
    </span>
  );
}
