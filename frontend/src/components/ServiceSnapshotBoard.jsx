import { useTranslation } from '../context/PreferencesContext.jsx';
import { formatDateTime } from '../utils/format.js';

export default function ServiceSnapshotBoard({ snapshot, maxWaiting = 10, large = false }) {
  const t = useTranslation();
  if (!snapshot) {
    return null;
  }
  const { inService, called, queue, counts } = snapshot;
  const waiting = (queue || []).filter((item) => !item.called);
  const visibleWaiting = waiting.slice(0, maxWaiting);
  const remaining = waiting.length - visibleWaiting.length;
  const calledAt = called ? formatDateTime(called.calledAt) : '';

  return (
    <div className={`queue-board${large ? ' queue-board--large' : ''}`}>
      <div className="queue-board__hero">
        <div
          className={`queue-board__tile queue-board__tile--serving${inService ? '' : ' queue-board__tile--empty'}`}
        >
          <p className="queue-board__label">{t('board.nowServing')}</p>
          <p className="queue-board__token">{inService ? inService.tokenNumber : '—'}</p>
          <p className="queue-board__hint">
            {inService ? t('serviceBoard.inServiceHint') : t('serviceBoard.noService')}
          </p>
        </div>
        <div
          className={`queue-board__tile queue-board__tile--called${called ? '' : ' queue-board__tile--empty'}`}
          aria-live="polite"
          aria-atomic="true"
        >
          <p className="queue-board__label">{t('board.calledProceed')}</p>
          <p className="queue-board__token">{called ? called.tokenNumber : '—'}</p>
          <p className="queue-board__hint">
            {called
              ? (called.callCount > 1
                ? t('board.recallAt', { count: called.callCount, time: calledAt })
                : t('board.calledAt', { time: calledAt }))
              : t('board.nobodyCalled')}
          </p>
        </div>
      </div>

      <div className="queue-board__waiting">
        <p className="queue-board__label">{t('board.waitingNext', { count: waiting.length })}</p>
        {waiting.length === 0 ? (
          <p className="muted">{t('serviceBoard.noWaiting')}</p>
        ) : (
          <ol className="queue-chips">
            {visibleWaiting.map((item) => (
              <li key={`${item.sequenceNumber}-${item.tokenNumber}`} className="queue-chip">
                {item.tokenNumber}
              </li>
            ))}
            {remaining > 0 && <li className="queue-chip queue-chip--more">{t('board.more', { count: remaining })}</li>}
          </ol>
        )}
      </div>

      <div className="queue-board__counts">
        <div><span className="queue-board__count">{counts.waiting}</span><span>{t('board.count.waiting')}</span></div>
        <div><span className="queue-board__count">{counts.called}</span><span>{t('board.count.called')}</span></div>
        <div><span className="queue-board__count">{counts.inService}</span><span>{t('board.count.inService')}</span></div>
        <div><span className="queue-board__count">{counts.completed}</span><span>{t('board.count.completed')}</span></div>
        <div><span className="queue-board__count">{counts.skipped}</span><span>{t('board.count.skipped')}</span></div>
        <div><span className="queue-board__count">{counts.cancelled}</span><span>{t('board.count.cancelled')}</span></div>
      </div>
    </div>
  );
}
