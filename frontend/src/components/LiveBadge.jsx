import { liveStatusLabel, liveStatusPillClass } from '../utils/queueDisplay.js';

export default function LiveBadge({ status }) {
  const label = liveStatusLabel(status);
  return (
    <span
      className={`pill live-badge ${liveStatusPillClass(status)}${status === 'connected' ? ' live-badge--on' : ''}`}
      title="Real-time updates over WebSocket"
    >
      <span className="live-badge__dot" aria-hidden="true" />
      {label}
    </span>
  );
}
