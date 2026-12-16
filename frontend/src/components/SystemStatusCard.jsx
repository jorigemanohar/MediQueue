import { useCallback, useEffect, useState } from 'react';
import { API_BASE_URL } from '../services/api';
import { fetchHealth } from '../services/healthService';

const COMPONENT_LABELS = {
  backend: 'Backend API',
  database: 'PostgreSQL',
  redis: 'Redis',
};

function statusTone(status) {
  if (status === 'UP') return 'ok';
  if (status === 'DEGRADED') return 'warn';
  return 'bad';
}

export default function SystemStatusCard() {
  const [health, setHealth] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [checkedAt, setCheckedAt] = useState(null);

  const loadHealth = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchHealth();
      setHealth(data);
    } catch (err) {
      if (err.response?.data?.components) {
        setHealth(err.response.data);
      } else {
        setHealth(null);
        setError(
          err.response
            ? `Backend replied with HTTP ${err.response.status}.`
            : 'Cannot reach the backend API. Is it running on port 8080?',
        );
      }
    } finally {
      setCheckedAt(new Date());
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadHealth();
  }, [loadHealth]);

  const rows = [
    {
      key: 'backend',
      status: error ? 'DOWN' : health ? 'UP' : 'DOWN',
      detail: error || (health ? `REST API ${API_BASE_URL} reachable` : 'Waiting for response'),
    },
    ...(health
      ? Object.entries(health.components || {}).map(([key, value]) => ({
          key,
          status: value.status,
          detail: value.detail,
        }))
      : []),
  ];

  return (
    <section className="status-card" aria-labelledby="status-heading" aria-live="polite">
      <div className="status-card__header">
        <div>
          <h2 id="status-heading">System connectivity</h2>
          <p className="status-card__subtitle">Live check of the MediQueue stack</p>
        </div>
        <button
          type="button"
          className="btn btn--ghost"
          onClick={loadHealth}
          disabled={loading}
        >
          {loading ? 'Checking…' : 'Refresh'}
        </button>
      </div>

      {loading && !health && !error ? (
        <div className="status-skeleton" role="status">
          <span className="spinner" aria-hidden="true" />
          <span>Checking services…</span>
        </div>
      ) : (
        <>
          <div className="status-overall">
            <span className={`pill pill--${statusTone(error ? 'DOWN' : health?.status)}`}>
              {error ? 'UNREACHABLE' : health?.status}
            </span>
            <span className="status-overall__meta">
              {health?.application ? `${health.application} v${health.version}` : 'mediqueue'}
            </span>
          </div>

          <ul className="status-list">
            {rows.map((row) => (
              <li key={row.key} className="status-row">
                <span className="status-row__label">{COMPONENT_LABELS[row.key] || row.key}</span>
                <span className="status-row__detail">{row.detail}</span>
                <span className={`pill pill--${statusTone(row.status)}`}>{row.status}</span>
              </li>
            ))}
          </ul>
        </>
      )}

      {error && (
        <p className="status-error" role="alert">
          {error}
        </p>
      )}

      {checkedAt && (
        <p className="status-footer">
          Last checked {checkedAt.toLocaleTimeString()}
        </p>
      )}
    </section>
  );
}
