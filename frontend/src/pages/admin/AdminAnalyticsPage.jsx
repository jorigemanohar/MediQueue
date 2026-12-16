import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import { fetchAnalyticsOverview } from '../../services/adminService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import {
  formatDateLong,
  formatDateTime,
  isoPlusDays,
  pad2,
  todayIso,
} from '../../utils/format.js';

const MAX_RANGE_DAYS = 366;

const PRESETS = [
  { days: 1, label: 'Today' },
  { days: 7, label: 'Last 7 days' },
  { days: 30, label: 'Last 30 days' },
];

function rangeLengthDays(from, to) {
  const start = Date.parse(`${from}T00:00:00Z`);
  const end = Date.parse(`${to}T00:00:00Z`);
  if (Number.isNaN(start) || Number.isNaN(end)) {
    return Number.NaN;
  }
  return Math.round((end - start) / 86400000) + 1;
}

function shortDate(iso) {
  if (!iso) {
    return '';
  }
  const date = new Date(`${iso}T00:00:00`);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleDateString('en-IN', { day: '2-digit', month: 'short' });
}

function hourLabel(hour) {
  return `${pad2(hour)}:00`;
}

function hourRange(hour) {
  const next = (hour + 1) % 24;
  return `${pad2(hour)}:00–${pad2(next)}:00`;
}

function minutes(value) {
  const amount = Number(value);
  if (Number.isNaN(amount)) {
    return '0.0 min';
  }
  return `${amount.toFixed(1)} min`;
}

function percentOf(value, max) {
  if (!value || !max || max <= 0) {
    return 0;
  }
  return Math.max(3, Math.round((value / max) * 100));
}

function serviceTypeText(type) {
  if (type === 'LABORATORY') {
    return 'Laboratory';
  }
  if (type === 'PHARMACY') {
    return 'Pharmacy';
  }
  return type || '—';
}

function initialRange() {
  const to = todayIso();
  return { from: isoPlusDays(to, -6), to };
}

export default function AdminAnalyticsPage() {
  const [initial] = useState(initialRange);
  const [fromInput, setFromInput] = useState(initial.from);
  const [toInput, setToInput] = useState(initial.to);
  const [applied, setApplied] = useState({ from: initial.from, to: initial.to, nonce: 0 });
  const [filterError, setFilterError] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadOverview = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const result = await fetchAnalyticsOverview({ from: applied.from, to: applied.to });
      setData(result);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load analytics.'));
    } finally {
      setLoading(false);
    }
  }, [applied]);

  useEffect(() => {
    loadOverview();
  }, [loadOverview]);

  const applyRange = (from, to) => {
    if (!from || !to) {
      setFilterError('Choose both a start date and an end date.');
      return;
    }
    if (from > to) {
      setFilterError('The start date must be on or before the end date.');
      return;
    }
    const span = rangeLengthDays(from, to);
    if (Number.isNaN(span)) {
      setFilterError('Enter valid dates in YYYY-MM-DD format.');
      return;
    }
    if (span > MAX_RANGE_DAYS) {
      setFilterError('The report range can span at most 366 days.');
      return;
    }
    setFilterError('');
    setFromInput(from);
    setToInput(to);
    setApplied((current) => ({ from, to, nonce: current.nonce + 1 }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    applyRange(fromInput, toInput);
  };

  const handlePreset = (days) => {
    const to = todayIso();
    const from = isoPlusDays(to, -(days - 1));
    applyRange(from, to);
  };

  const presetIsActive = (days) => {
    const to = todayIso();
    const from = isoPlusDays(to, -(days - 1));
    return applied.from === from && applied.to === to;
  };

  const handleReload = () => {
    setApplied((current) => ({ ...current, nonce: current.nonce + 1 }));
  };

  const dailySeries = data?.dailySeries ?? [];
  const departments = data?.departmentWisePatients ?? [];
  const doctorWorkloads = data?.doctorWorkloads ?? [];
  const peakHours = data?.peakHours ?? [];
  const branchReports = data?.branchReports ?? [];
  const serviceQueueVolumes = data?.serviceQueueVolumes ?? [];

  const maxDaily = dailySeries.reduce((max, point) => Math.max(max, point.total), 0) || 1;
  const maxDepartment = departments.reduce((max, item) => Math.max(max, item.appointmentCount), 0) || 1;
  const maxDoctor = doctorWorkloads.reduce((max, item) => Math.max(max, item.appointmentsInRange), 0) || 1;
  const maxPeak = peakHours.reduce(
    (max, item) => Math.max(max, item.appointmentCount, item.checkInCount),
    0,
  ) || 1;

  const kpis = data ? [
    {
      key: 'patients',
      label: 'Total registered patients',
      value: Number(data.totalRegisteredPatients).toLocaleString('en-IN'),
      hint: `${data.newPatientsInRange} registered in selected range`,
      tone: '',
    },
    {
      key: 'appointments',
      label: 'Daily appointments (range)',
      value: Number(data.dailyAppointments).toLocaleString('en-IN'),
      hint: `${data.completedConsultations} completed · ${data.cancelledAppointments} cancelled · ${data.noShowAppointments} no-show`,
      tone: '',
    },
    {
      key: 'completed',
      label: 'Completed consultations',
      value: Number(data.completedConsultations).toLocaleString('en-IN'),
      hint: 'Consultations completed in selected range',
      tone: 'analytics-kpi--ok',
    },
    {
      key: 'pending',
      label: 'Pending appointments',
      value: Number(data.pendingAppointments).toLocaleString('en-IN'),
      hint: 'Booked for today or later',
      tone: 'analytics-kpi--warn',
    },
    {
      key: 'queue',
      label: 'Current queue size',
      value: Number(data.currentQueueSize).toLocaleString('en-IN'),
      hint: `${data.doctorQueueActiveToday} doctor queue · ${data.serviceQueueActiveToday} lab/pharmacy active today`,
      tone: 'analytics-kpi--teal',
    },
    {
      key: 'wait',
      label: 'Average waiting time',
      value: minutes(data.averageWaitingTimeMinutes),
      hint: 'Checked in → consultation started (tokens in range)',
      tone: '',
    },
    {
      key: 'consult',
      label: 'Average consultation time',
      value: minutes(data.averageConsultationMinutes),
      hint: 'Consultation started → completed',
      tone: '',
    },
    {
      key: 'noshow',
      label: 'No-show rate',
      value: `${Number(data.noShowRate).toFixed(1)}%`,
      hint: `${data.noShowAppointments} no-show of ${data.completedConsultations + data.noShowAppointments} finished visits`,
      tone: 'analytics-kpi--warn',
    },
    {
      key: 'peak',
      label: 'Peak hospital hour',
      value: data.peakHour === null || data.peakHour === undefined ? '—' : hourRange(data.peakHour),
      hint: 'Busiest appointment start hour in range',
      tone: 'analytics-kpi--teal',
    },
  ] : [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Analytics &amp; Reports</h1>
        <p className="page-head__subtitle">
          Rule-based operational reports computed directly from PostgreSQL records — patient
          volumes, consultations, queue load, peak hours and branch performance. No AI or
          machine-learning models are used.
        </p>
      </header>

      <div className="card analytics-range-card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Report range</h2>
            <p className="card__subtitle">
              Choose any range up to {MAX_RANGE_DAYS} days. Live “today” metrics such as the
              current queue size always reflect {formatDateLong(data?.generatedFor || todayIso())}.
            </p>
          </div>
          <div className="segmented" role="group" aria-label="Quick date ranges">
            {PRESETS.map((preset) => (
              <button
                key={preset.days}
                type="button"
                className={`segmented__btn${presetIsActive(preset.days) ? ' segmented__btn--active' : ''}`}
                aria-pressed={presetIsActive(preset.days)}
                onClick={() => handlePreset(preset.days)}
                disabled={loading}
              >
                {preset.label}
              </button>
            ))}
          </div>
        </div>

        <form className="analytics-filters" onSubmit={handleSubmit} noValidate>
          <div className="field field--inline">
            <label htmlFor="analytics-from">From</label>
            <input
              id="analytics-from"
              type="date"
              value={fromInput}
              max={toInput || undefined}
              onChange={(event) => setFromInput(event.target.value)}
              disabled={loading}
            />
          </div>
          <div className="field field--inline">
            <label htmlFor="analytics-to">To</label>
            <input
              id="analytics-to"
              type="date"
              value={toInput}
              min={fromInput || undefined}
              onChange={(event) => setToInput(event.target.value)}
              disabled={loading}
            />
          </div>
          <div className="filters__actions">
            <button type="submit" className="btn btn--primary btn--sm" disabled={loading}>
              {loading ? 'Refreshing…' : 'Apply range'}
            </button>
          </div>
          {data && (
            <span className="analytics-meta">
              Showing {formatDateLong(data.from)} → {formatDateLong(data.to)} · generated{' '}
              {formatDateTime(data.generatedAt)}
            </span>
          )}
        </form>

        <Alert type="error">{filterError}</Alert>
      </div>

      {error && (
        <div className="card stack-sm">
          <Alert type="error">{error}</Alert>
          <div>
            <button type="button" className="btn btn--ghost btn--sm" onClick={handleReload}>
              Try again
            </button>
          </div>
        </div>
      )}

      {loading && !data && (
        <div className="card">
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading analytics…</span>
          </div>
        </div>
      )}

      {data && (
        <>
          <div className="analytics-kpis" aria-live="polite">
            {kpis.map((kpi) => (
              <article className={`analytics-kpi ${kpi.tone}`.trim()} key={kpi.key}>
                <p className="analytics-kpi__label">{kpi.label}</p>
                <p className="analytics-kpi__value">{kpi.value}</p>
                <p className="analytics-kpi__hint">{kpi.hint}</p>
              </article>
            ))}
          </div>

          <div className="analytics-grid">
            <div className="card analytics-panel">
              <div className="card__header">
                <h2 className="card__title">Daily appointments</h2>
                <p className="card__subtitle">
                  Appointments per day in the selected range, split by status.
                </p>
              </div>

              {dailySeries.length === 0 ? (
                <p className="empty-state">No days available for this range.</p>
              ) : (
                <>
                  <div className="chart-legend">
                    <span className="legend-item"><span className="legend-swatch legend-swatch--completed" /> Completed</span>
                    <span className="legend-item"><span className="legend-swatch legend-swatch--booked" /> Booked</span>
                    <span className="legend-item"><span className="legend-swatch legend-swatch--cancelled" /> Cancelled</span>
                    <span className="legend-item"><span className="legend-swatch legend-swatch--noshow" /> No-show</span>
                  </div>
                  <div className="chart-scroll">
                    <div
                      className="chart-columns"
                      role="img"
                      aria-label={`Daily appointments from ${data.from} to ${data.to}`}
                    >
                      {dailySeries.map((point) => (
                        <div
                          className="chart-col"
                          key={point.date}
                          title={`${formatDateLong(point.date)}: ${point.total} total · ${point.completed} completed · ${point.booked} booked · ${point.cancelled} cancelled · ${point.noShow} no-show`}
                        >
                          <span className="chart-col__value">{point.total > 0 ? point.total : ''}</span>
                          <div className="chart-col__track">
                            {point.total > 0 && (
                              <div
                                className="chart-stack"
                                style={{ height: `${percentOf(point.total, maxDaily)}%` }}
                              >
                                {point.completed > 0 && (
                                  <span className="chart-seg chart-seg--completed" style={{ flexGrow: point.completed }} />
                                )}
                                {point.booked > 0 && (
                                  <span className="chart-seg chart-seg--booked" style={{ flexGrow: point.booked }} />
                                )}
                                {point.cancelled > 0 && (
                                  <span className="chart-seg chart-seg--cancelled" style={{ flexGrow: point.cancelled }} />
                                )}
                                {point.noShow > 0 && (
                                  <span className="chart-seg chart-seg--noshow" style={{ flexGrow: point.noShow }} />
                                )}
                              </div>
                            )}
                          </div>
                          <span className="chart-col__label">{shortDate(point.date)}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                </>
              )}
            </div>

            <div className="card analytics-panel">
              <div className="card__header">
                <h2 className="card__title">Peak hospital hours</h2>
                <p className="card__subtitle">
                  Appointment start times compared with patient check-ins for each active hour.
                </p>
              </div>

              {peakHours.length === 0 ? (
                <p className="empty-state">
                  No appointment start times or check-ins were recorded in this range.
                </p>
              ) : (
                <>
                  <div className="chart-legend">
                    <span className="legend-item"><span className="legend-swatch legend-swatch--booked" /> Appointments starting</span>
                    <span className="legend-item"><span className="legend-swatch" style={{ background: 'var(--color-teal-text)' }} /> Check-ins</span>
                  </div>
                  <div className="chart-scroll">
                    <div
                      className="chart-groups"
                      role="img"
                      aria-label={`Peak hours from ${data.from} to ${data.to}`}
                    >
                      {peakHours.map((item) => (
                        <div
                          className="chart-group"
                          key={item.hour}
                          title={`${hourRange(item.hour)}: ${item.appointmentCount} appointment starts, ${item.checkInCount} check-ins`}
                        >
                          <div className="chart-group__bars">
                            <div className="chart-bar-col">
                              <span className="chart-bar__num">{item.appointmentCount}</span>
                              <span
                                className={`chart-bar chart-bar--appointments${item.appointmentCount === 0 ? ' chart-bar--empty' : ''}`}
                                style={{ height: `${percentOf(item.appointmentCount, maxPeak)}%` }}
                              />
                            </div>
                            <div className="chart-bar-col">
                              <span className="chart-bar__num">{item.checkInCount}</span>
                              <span
                                className={`chart-bar chart-bar--checkins${item.checkInCount === 0 ? ' chart-bar--empty' : ''}`}
                                style={{ height: `${percentOf(item.checkInCount, maxPeak)}%` }}
                              />
                            </div>
                          </div>
                          <span className="chart-group__label">{hourLabel(item.hour)}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                </>
              )}
            </div>
          </div>

          <div className="card analytics-panel">
            <div className="card__header">
              <h2 className="card__title">Department-wise patient counts</h2>
              <p className="card__subtitle">
                Appointments and distinct patients per department in the selected range.
              </p>
            </div>

            {departments.length === 0 ? (
              <p className="empty-state">No appointments were recorded in this range.</p>
            ) : (
              <ul className="hbar-list">
                {departments.map((item) => (
                  <li className="hbar-row" key={`${item.departmentId}-${item.branchId}`}>
                    <div className="hbar-row__head">
                      <span className="hbar-row__name">{item.departmentName}</span>
                      <span className="hbar-row__value">
                        {item.appointmentCount} appointment{item.appointmentCount === 1 ? '' : 's'} ·{' '}
                        {item.distinctPatients} patient{item.distinctPatients === 1 ? '' : 's'}
                      </span>
                    </div>
                    <div className="hbar-track" aria-hidden="true">
                      <span
                        className="hbar-fill"
                        style={{ width: `${percentOf(item.appointmentCount, maxDepartment)}%` }}
                      />
                    </div>
                    <span className="hbar-row__sub">
                      {item.branchName}, {item.hospitalName} · {item.completedCount} completed
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="card analytics-panel">
            <div className="card__header">
              <h2 className="card__title">Doctor workloads</h2>
              <p className="card__subtitle">
                Appointments, queue tokens and consultation times for doctors with activity in the
                range or tokens today.
              </p>
            </div>

            {doctorWorkloads.length === 0 ? (
              <p className="empty-state">No doctors were available for the selected range.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Doctor</th>
                      <th scope="col">Department / Branch</th>
                      <th scope="col">Appointments in range</th>
                      <th scope="col">Completed</th>
                      <th scope="col">No-show</th>
                      <th scope="col">Tokens in range</th>
                      <th scope="col">Tokens today</th>
                      <th scope="col">Active in queue</th>
                      <th scope="col">Avg consultation</th>
                    </tr>
                  </thead>
                  <tbody>
                    {doctorWorkloads.map((item) => (
                      <tr key={item.doctorId}>
                        <td>
                          <strong>{item.doctorName}</strong>
                          <div className="muted">{item.specialization}</div>
                        </td>
                        <td>
                          {item.departmentName}
                          <div className="muted">{item.branchName}</div>
                        </td>
                        <td className="cell-num">
                          {item.appointmentsInRange}
                          <span className="table-bar" aria-hidden="true">
                            <span
                              className="table-bar__fill"
                              style={{ width: `${percentOf(item.appointmentsInRange, maxDoctor)}%` }}
                            />
                          </span>
                        </td>
                        <td className="cell-num">{item.completed}</td>
                        <td className="cell-num">{item.noShow}</td>
                        <td className="cell-num">{item.tokensInRange}</td>
                        <td className="cell-num">{item.tokensToday}</td>
                        <td className="cell-num">{item.activeInQueueToday}</td>
                        <td className="cell-num">{minutes(item.averageConsultationMinutes)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card analytics-panel">
            <div className="card__header">
              <h2 className="card__title">Branch-wise operational reports</h2>
              <p className="card__subtitle">
                Appointment outcomes, live queue activity and average waiting time for every branch.
              </p>
            </div>

            {branchReports.length === 0 ? (
              <p className="empty-state">No branches are configured yet.</p>
            ) : (
              <div className="branch-report-grid">
                {branchReports.map((branch) => (
                  <article className="branch-report" key={branch.branchId}>
                    <div>
                      <h3 className="branch-report__name">{branch.branchName}</h3>
                      <p className="branch-report__meta">{branch.hospitalName}</p>
                    </div>
                    <dl className="stat-pairs">
                      <div><dt>Appointments</dt><dd>{branch.appointmentsInRange}</dd></div>
                      <div><dt>Completed</dt><dd>{branch.completed}</dd></div>
                      <div><dt>Cancelled</dt><dd>{branch.cancelled}</dd></div>
                      <div><dt>No-show</dt><dd>{branch.noShow}</dd></div>
                      <div><dt>Avg waiting time</dt><dd>{minutes(branch.averageWaitingTimeMinutes)}</dd></div>
                      <div><dt>Active tokens today</dt><dd>{branch.activeTokensToday}</dd></div>
                      <div><dt>Service tokens (range)</dt><dd>{branch.serviceTokensInRange}</dd></div>
                      <div><dt>Services completed</dt><dd>{branch.completedServices}</dd></div>
                    </dl>
                  </article>
                ))}
              </div>
            )}
          </div>

          <div className="card analytics-panel">
            <div className="card__header">
              <h2 className="card__title">Service queue volumes</h2>
              <p className="card__subtitle">
                Laboratory and pharmacy counters in the range. Average service wait:{' '}
                {minutes(data.averageServiceWaitMinutes)} · average service time:{' '}
                {minutes(data.averageServiceMinutes)}.
              </p>
            </div>

            {serviceQueueVolumes.length === 0 ? (
              <p className="empty-state">
                No laboratory or pharmacy tokens were issued in this range and no counters have
                active tokens today.
              </p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Counter</th>
                      <th scope="col">Type</th>
                      <th scope="col">Branch</th>
                      <th scope="col">Issued in range</th>
                      <th scope="col">Completed</th>
                      <th scope="col">Skipped</th>
                      <th scope="col">Cancelled</th>
                      <th scope="col">Active today</th>
                      <th scope="col">Avg service time</th>
                    </tr>
                  </thead>
                  <tbody>
                    {serviceQueueVolumes.map((queue) => (
                      <tr key={queue.queueId}>
                        <td>
                          <strong>{queue.queueName}</strong>
                          <div className="muted">{queue.queueCode}</div>
                        </td>
                        <td>{serviceTypeText(queue.serviceType)}</td>
                        <td>
                          {queue.branchName}
                          <div className="muted">{queue.hospitalName}</div>
                        </td>
                        <td className="cell-num">{queue.issuedInRange}</td>
                        <td className="cell-num">{queue.completed}</td>
                        <td className="cell-num">{queue.skipped}</td>
                        <td className="cell-num">{queue.cancelled}</td>
                        <td className="cell-num">{queue.activeToday}</td>
                        <td className="cell-num">{minutes(queue.averageServiceMinutes)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
