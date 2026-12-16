import { useId } from 'react';
import { usePreferences } from '../context/PreferencesContext.jsx';
import useVoiceAnnouncement from '../hooks/useVoiceAnnouncement.js';
import { LANGUAGES } from '../i18n/translations.js';

export default function AccessibilityControls({ showVoice = false, className = '' }) {
  const selectId = useId();
  const {
    language,
    largeText,
    voiceAnnouncements,
    setLanguage,
    toggleLargeText,
    toggleVoiceAnnouncements,
    t,
  } = usePreferences();
  const { supported: speechSupported, testVoice } = useVoiceAnnouncement();

  const handleVoiceToggle = () => {
    const turningOn = !voiceAnnouncements;
    toggleVoiceAnnouncements();
    if (turningOn && speechSupported) {
      testVoice(t('common.a11y.voiceTestText'));
    }
  };

  return (
    <div
      className={`a11y-controls${className ? ` ${className}` : ''}`}
      role="group"
      aria-label={t('common.a11y.controlsLabel')}
    >
      <div className="a11y-controls__item">
        <label htmlFor={selectId} className="a11y-controls__label">
          {t('common.a11y.language')}
        </label>
        <select
          id={selectId}
          className="a11y-controls__select"
          value={language}
          onChange={(event) => setLanguage(event.target.value)}
        >
          {LANGUAGES.map((item) => (
            <option key={item.code} value={item.code}>{item.nativeLabel}</option>
          ))}
        </select>
      </div>

      <button
        type="button"
        className={`a11y-toggle${largeText ? ' a11y-toggle--on' : ''}`}
        aria-pressed={largeText}
        onClick={toggleLargeText}
      >
        <span className="a11y-toggle__mark" aria-hidden="true">A+</span>
        <span>{t('common.a11y.largeText')}</span>
      </button>

      {showVoice && (
        <button
          type="button"
          className={`a11y-toggle${voiceAnnouncements && speechSupported ? ' a11y-toggle--on' : ''}`}
          aria-pressed={voiceAnnouncements && speechSupported}
          onClick={handleVoiceToggle}
          disabled={!speechSupported}
          title={speechSupported ? undefined : t('common.a11y.voiceUnsupported')}
        >
          <svg
            viewBox="0 0 24 24"
            width="16"
            height="16"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
          >
            <path d="M11 5 6 9H2v6h4l5 4V5z" />
            <path d="M15.5 8.5a5 5 0 0 1 0 7" />
            <path d="M18.5 5.5a9 9 0 0 1 0 13" />
          </svg>
          <span>{t('common.a11y.voice')}</span>
        </button>
      )}

      {showVoice && !speechSupported && (
        <span className="a11y-controls__hint" role="note">{t('common.a11y.voiceUnsupported')}</span>
      )}
    </div>
  );
}
