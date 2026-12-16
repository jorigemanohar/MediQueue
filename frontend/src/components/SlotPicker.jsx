import { useEffect, useState } from 'react';
import Alert from './Alert.jsx';
import { fetchDoctorSlots } from '../services/catalogService.js';
import { getErrorMessage } from '../utils/apiError.js';
import { formatDateLong, formatTime } from '../utils/format.js';

const SLOT_LABEL = {
  BOOKED: 'Booked',
  PAST: 'Passed',
};

export default function SlotPicker({
  doctorId,
  date,
  onDateChange,
  selected,
  onSelect,
  minDate,
  maxDate,
  refreshKey = 0,
  idPrefix = 'slot',
  disabled = false,
  hint = 'Pick a date to see that day’s consultation hours and open slots.',
}) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!doctorId || !date) {
      setData(null);
      setError('');
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setLoading(true);
      setError('');
      try {
        const response = await fetchDoctorSlots(doctorId, date);
        if (!cancelled) {
          setData(response);
        }
      } catch (err) {
        if (!cancelled) {
          setData(null);
          setError(getErrorMessage(err, 'Unable to load available slots.'));
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [doctorId, date, refreshKey]);

  const handleDateChange = (event) => {
    onSelect(null);
    onDateChange(event.target.value);
  };

  const isSelected = (scheduleId, startTime) => Boolean(
    selected
    && String(selected.scheduleId) === String(scheduleId)
    && formatTime(selected.startTime) === formatTime(startTime),
  );

  return (
    <div className="slot-picker">
      <div className="field field--inline">
        <label htmlFor={`${idPrefix}-date`}>Appointment date</label>
        <input
          id={`${idPrefix}-date`}
          type="date"
          value={date}
          min={minDate}
          max={maxDate}
          onChange={handleDateChange}
          disabled={disabled || !doctorId}
        />
      </div>
      <p className="field__hint">{!doctorId ? 'Choose a doctor first to see available dates.' : hint}</p>

      {loading && (
        <div className="loading-row" role="status">
          <span className="spinner" aria-hidden="true" />
          <span>Loading available slots…</span>
        </div>
      )}

      <Alert type="error">{error}</Alert>

      {!loading && !error && data && (
        <>
          <p className="slot-summary">
            <strong>{data.doctorName}</strong> · {formatDateLong(data.date)} ({data.dayName})
          </p>

          {data.message && <p className="empty-state">{data.message}</p>}

          {data.schedules.map((schedule) => (
            <div className="subcard" key={schedule.scheduleId}>
              <div className="card__header card__header--row">
                <div>
                  <h4 className="card__title card__title--sm">
                    {formatTime(schedule.windowStart)} – {formatTime(schedule.windowEnd)}
                  </h4>
                  <p className="card__subtitle">
                    {schedule.slotDurationMinutes} min per slot · {schedule.slotsPerDay} slot
                    {schedule.slotsPerDay === 1 ? '' : 's'} per day · daily token limit {schedule.maxTokens}
                  </p>
                </div>
                <span className={`pill ${schedule.availableCount > 0 ? 'pill--ok' : 'pill--bad'}`}>
                  {schedule.availableCount} of {schedule.capacity} open
                </span>
              </div>

              <div className="slot-legend" aria-hidden="true">
                <span><i className="slot-dot slot-dot--available" /> Available</span>
                <span><i className="slot-dot slot-dot--booked" /> Booked</span>
                <span><i className="slot-dot slot-dot--past" /> Passed</span>
              </div>

              <div
                className="slot-grid"
                role="group"
                aria-label={`Slots from ${formatTime(schedule.windowStart)} to ${formatTime(schedule.windowEnd)}`}
              >
                {schedule.slots.map((slot) => {
                  const key = `${schedule.scheduleId}-${slot.startTime}`;
                  const start = formatTime(slot.startTime);
                  const end = formatTime(slot.endTime);

                  if (slot.status !== 'AVAILABLE') {
                    const label = SLOT_LABEL[slot.status] || slot.status;
                    return (
                      <button
                        key={key}
                        type="button"
                        className={`slot-btn slot-btn--${slot.status.toLowerCase()}`}
                        disabled
                        title={`${start} – ${end} · ${label}`}
                      >
                        <span>{start}</span>
                        <small>{label}</small>
                      </button>
                    );
                  }

                  const active = isSelected(schedule.scheduleId, start);
                  return (
                    <button
                      key={key}
                      type="button"
                      className={`slot-btn slot-btn--available${active ? ' slot-btn--selected' : ''}`}
                      onClick={() => onSelect({
                        scheduleId: schedule.scheduleId,
                        startTime: start,
                        endTime: end,
                        date: data.date,
                      })}
                      disabled={disabled}
                      aria-pressed={active}
                      title={`${start} – ${end}`}
                    >
                      <span>{start}</span>
                      <small>{active ? 'Selected' : end}</small>
                    </button>
                  );
                })}
              </div>
            </div>
          ))}
        </>
      )}
    </div>
  );
}
