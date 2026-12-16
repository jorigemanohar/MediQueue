import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import {
  createDoctorServiceOrder,
  fetchDoctorServiceOrderContext,
  fetchDoctorServiceOrders,
} from '../../services/serviceQueueService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';
import { formatDateOnly, formatDateTime } from '../../utils/format.js';
import {
  serviceStatusLabel,
  serviceStatusPillClass,
  serviceTypeLabel,
  serviceTypePillClass,
} from '../../utils/serviceQueueDisplay.js';

const SERVICE_NAME_SUGGESTIONS = {
  LABORATORY: [
    'Complete Blood Count',
    'Lipid Profile',
    'Blood Sugar (Fasting)',
    'Thyroid Function Test',
    'Liver Function Test',
    'Urine Routine Examination',
  ],
  PHARMACY: [
    'Paracetamol 650mg',
    'Amoxicillin 500mg',
    'Pantoprazole 40mg',
    'Cetirizine 10mg',
    'ORS Sachet',
    'Metformin 500mg',
  ],
};

const EMPTY_FORM = {
  patientId: '',
  serviceType: 'LABORATORY',
  serviceName: '',
  notes: '',
};

export default function DoctorServiceOrdersPage() {
  const [context, setContext] = useState(null);
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      const [contextData, orderData] = await Promise.all([
        fetchDoctorServiceOrderContext(),
        fetchDoctorServiceOrders(),
      ]);
      setContext(contextData);
      setOrders(orderData || []);
      setForm((current) => {
        if (current.patientId) {
          return current;
        }
        const first = (contextData.patients || [])[0];
        return first ? { ...current, patientId: String(first.patientId) } : current;
      });
    } catch (err) {
      if (!silent) {
        setError(getErrorMessage(err, 'Unable to load service order details.'));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleChange = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
    setFieldErrors((current) => {
      if (!current[name]) {
        return current;
      }
      const next = { ...current };
      delete next[name];
      return next;
    });
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setNotice('');
    setFormError('');

    const errors = {};
    if (!form.patientId) {
      errors.patientId = 'Please choose a patient.';
    }
    if (!form.serviceName.trim()) {
      errors.serviceName = 'Service name is required.';
    }
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    const selectedQueue = form.serviceType === 'LABORATORY'
      ? context?.laboratoryQueue
      : context?.pharmacyQueue;
    if (!selectedQueue) {
      setFormError(
        `No ${serviceTypeLabel(form.serviceType).toLowerCase()} service queue is available at ${context?.branchName || 'your branch'}.`,
      );
      return;
    }

    setSubmitting(true);
    setFieldErrors({});
    try {
      const created = await createDoctorServiceOrder({
        patientId: Number(form.patientId),
        serviceType: form.serviceType,
        serviceName: form.serviceName.trim(),
        notes: form.notes.trim() || null,
      });
      setOrders((current) => [created, ...current]);
      setNotice(
        `Issued token ${created.tokenNumber} for ${created.patientName} — ${created.serviceName} at ${created.queueName} (${created.branchName}). The patient has been notified.`,
      );
      setForm((current) => ({ ...current, serviceName: '', notes: '' }));
    } catch (err) {
      setFormError(getErrorMessage(err, 'Unable to create the service order.'));
      setFieldErrors(getFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  const patients = context?.patients || [];
  const selectedQueue = form.serviceType === 'LABORATORY'
    ? context?.laboratoryQueue
    : context?.pharmacyQueue;
  const queueCards = context
    ? [
      { key: 'LABORATORY', queue: context.laboratoryQueue },
      { key: 'PHARMACY', queue: context.pharmacyQueue },
    ]
    : [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Doctor</p>
        <h1>Service Orders</h1>
        <p className="page-head__subtitle">
          Raise laboratory and pharmacy service orders for your patients. Each order issues a
          separate daily token at your branch&rsquo;s service counter, notifies the patient and
          tracks its own queue independently of your consultation queue.
        </p>
      </header>

      {loading && (
        <div className="card">
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading service orders…</span>
          </div>
        </div>
      )}

      {!loading && error && (
        <div className="card stack-sm">
          <Alert type="error">{error}</Alert>
          <div>
            <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadData()}>
              Try again
            </button>
          </div>
        </div>
      )}

      {!loading && !error && context && (
        <>
          <div className="card">
            <div className="card__header card__header--row">
              <div>
                <h2 className="card__title">
                  {context.doctorName} · {context.departmentName}
                </h2>
                <p className="card__subtitle">
                  {context.branchName}, {context.hospitalName}
                </p>
              </div>
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                onClick={() => loadData()}
                disabled={submitting}
              >
                Refresh
              </button>
            </div>

            <div className="current-grid">
              {queueCards.map(({ key, queue }) => (
                <div
                  key={key}
                  className={`subcard current-card${queue ? ' current-card--serving' : ''}`}
                >
                  <p className="current-card__label">{serviceTypeLabel(key)} counter</p>
                  {queue ? (
                    <>
                      <p className="current-card__name">{queue.queueName}</p>
                      <p className="muted cell-sub">
                        Code {queue.queueCode} · {queue.branchName} · about{' '}
                        {queue.averageServiceMinutes} min per patient
                      </p>
                    </>
                  ) : (
                    <p className="current-card__empty">
                      No {serviceTypeLabel(key).toLowerCase()} service queue is available at{' '}
                      {context.branchName}.
                    </p>
                  )}
                </div>
              ))}
            </div>
          </div>

          <div className="card">
            <div className="card__header">
              <h2 className="card__title">Raise a service order</h2>
              <p className="card__subtitle">
                Choose one of your patients and the service they need. A numbered token is issued
                for today at the matching counter.
              </p>
            </div>

            <Alert type="error">{formError}</Alert>
            <Alert type="success">{notice}</Alert>

            {patients.length === 0 ? (
              <p className="empty-state">
                You have no patients with appointments yet. Service orders can only be raised for
                patients who have an appointment with you.
              </p>
            ) : (
              <form className="form" onSubmit={handleSubmit} noValidate>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="order-patient">Patient</label>
                    <select
                      id="order-patient"
                      name="patientId"
                      value={form.patientId}
                      onChange={handleChange}
                      aria-invalid={Boolean(fieldErrors.patientId)}
                      aria-describedby={fieldErrors.patientId ? 'order-patient-error' : undefined}
                      disabled={submitting}
                    >
                      <option value="">Choose a patient…</option>
                      {patients.map((patient) => (
                        <option key={patient.patientId} value={patient.patientId}>
                          {patient.patientName}
                          {patient.phone ? ` · ${patient.phone}` : ''}
                          {patient.lastAppointmentDate
                            ? ` · last visit ${formatDateOnly(patient.lastAppointmentDate)}`
                            : ''}
                        </option>
                      ))}
                    </select>
                    {fieldErrors.patientId && (
                      <p className="field__error" id="order-patient-error">{fieldErrors.patientId}</p>
                    )}
                  </div>

                  <div className="field">
                    <label htmlFor="order-type">Service type</label>
                    <select
                      id="order-type"
                      name="serviceType"
                      value={form.serviceType}
                      onChange={handleChange}
                      aria-invalid={Boolean(fieldErrors.serviceType)}
                      aria-describedby={fieldErrors.serviceType ? 'order-type-error' : undefined}
                      disabled={submitting}
                    >
                      <option value="LABORATORY">
                        Laboratory{context.laboratoryQueue ? '' : ' (queue unavailable)'}
                      </option>
                      <option value="PHARMACY">
                        Pharmacy{context.pharmacyQueue ? '' : ' (queue unavailable)'}
                      </option>
                    </select>
                    {fieldErrors.serviceType && (
                      <p className="field__error" id="order-type-error">{fieldErrors.serviceType}</p>
                    )}
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="order-service-name">Service name</label>
                  <input
                    id="order-service-name"
                    name="serviceName"
                    type="text"
                    value={form.serviceName}
                    onChange={handleChange}
                    maxLength={160}
                    placeholder={
                      form.serviceType === 'LABORATORY'
                        ? 'e.g. Complete Blood Count'
                        : 'e.g. Paracetamol 650mg'
                    }
                    list="service-order-name-suggestions"
                    aria-invalid={Boolean(fieldErrors.serviceName)}
                    aria-describedby={fieldErrors.serviceName ? 'order-service-name-error' : undefined}
                    disabled={submitting}
                  />
                  <datalist id="service-order-name-suggestions">
                    {(SERVICE_NAME_SUGGESTIONS[form.serviceType] || []).map((item) => (
                      <option key={item} value={item} />
                    ))}
                  </datalist>
                  {fieldErrors.serviceName && (
                    <p className="field__error" id="order-service-name-error">
                      {fieldErrors.serviceName}
                    </p>
                  )}
                </div>

                <div className="field">
                  <label htmlFor="order-notes">
                    Notes for the counter <span className="field__optional">(optional)</span>
                  </label>
                  <textarea
                    id="order-notes"
                    name="notes"
                    rows={2}
                    value={form.notes}
                    onChange={handleChange}
                    maxLength={500}
                    placeholder="e.g. Fasting sample, collect before lunch"
                    aria-invalid={Boolean(fieldErrors.notes)}
                    aria-describedby={fieldErrors.notes ? 'order-notes-error' : undefined}
                    disabled={submitting}
                  />
                  {fieldErrors.notes && (
                    <p className="field__error" id="order-notes-error">{fieldErrors.notes}</p>
                  )}
                </div>

                {selectedQueue ? (
                  <p className="field__hint">
                    The token will be issued at {selectedQueue.queueName} ({selectedQueue.queueCode})
                    {' '}— {selectedQueue.branchName}, {selectedQueue.hospitalName} · about{' '}
                    {selectedQueue.averageServiceMinutes} min per patient.
                  </p>
                ) : (
                  <Alert type="info">
                    No {serviceTypeLabel(form.serviceType).toLowerCase()} service queue is available
                    at {context.branchName}. Choose the other service type or contact the
                    administrator.
                  </Alert>
                )}

                <div className="btn-row">
                  <button
                    type="submit"
                    className="btn btn--primary"
                    disabled={submitting || !selectedQueue}
                  >
                    {submitting
                      ? 'Issuing token…'
                      : `Create ${serviceTypeLabel(form.serviceType).toLowerCase()} order`}
                  </button>
                </div>
              </form>
            )}
          </div>

          <div className="card">
            <div className="card__header">
              <h2 className="card__title">Orders raised by you</h2>
              <p className="card__subtitle">
                {orders.length} service order{orders.length === 1 ? '' : 's'} · newest first
              </p>
            </div>

            {orders.length === 0 ? (
              <p className="empty-state">
                You have not raised any laboratory or pharmacy service orders yet.
              </p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Token</th>
                      <th scope="col">Type</th>
                      <th scope="col">Patient</th>
                      <th scope="col">Service</th>
                      <th scope="col">Counter</th>
                      <th scope="col">Status</th>
                      <th scope="col">Requested</th>
                    </tr>
                  </thead>
                  <tbody>
                    {orders.map((order) => (
                      <tr key={order.tokenId}>
                        <td className="cell-nowrap">
                          <span className="token-number-badge">{order.tokenNumber}</span>
                          <div className="muted cell-sub">{formatDateOnly(order.tokenDate)}</div>
                        </td>
                        <td>
                          <span className={`pill ${serviceTypePillClass(order.serviceType)}`}>
                            {serviceTypeLabel(order.serviceType).toUpperCase()}
                          </span>
                        </td>
                        <td>
                          <span className="cell-strong">{order.patientName}</span>
                          {order.patientPhone && (
                            <div className="muted cell-sub">{order.patientPhone}</div>
                          )}
                        </td>
                        <td>
                          <span>{order.serviceName}</span>
                          {order.notes && <div className="muted cell-sub">{order.notes}</div>}
                        </td>
                        <td>
                          <span>{order.queueName}</span>
                          <div className="muted cell-sub">
                            {order.queueCode} · {order.branchName}
                          </div>
                        </td>
                        <td>
                          <span className={`pill ${serviceStatusPillClass(order.status)}`}>
                            {serviceStatusLabel(order.status).toUpperCase()}
                          </span>
                          {order.closeReason && (
                            <div className="muted cell-sub">{order.closeReason}</div>
                          )}
                        </td>
                        <td className="cell-nowrap">{formatDateTime(order.createdAt)}</td>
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
