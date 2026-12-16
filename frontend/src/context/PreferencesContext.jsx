import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { DEFAULT_LANGUAGE, LANGUAGES, translate } from '../i18n/translations.js';

const STORAGE_KEY = 'mediqueue.preferences';

const PreferencesContext = createContext(null);

function sanitize(raw) {
  const parsed = raw && typeof raw === 'object' ? raw : {};
  const language = LANGUAGES.some((item) => item.code === parsed.language)
    ? parsed.language
    : DEFAULT_LANGUAGE;
  return {
    language,
    largeText: Boolean(parsed.largeText),
    voiceAnnouncements: Boolean(parsed.voiceAnnouncements),
  };
}

function loadPreferences() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    return sanitize(raw ? JSON.parse(raw) : null);
  } catch {
    return sanitize(null);
  }
}

export function PreferencesProvider({ children }) {
  const [preferences, setPreferences] = useState(loadPreferences);

  useEffect(() => {
    document.documentElement.lang = preferences.language;
    document.documentElement.classList.toggle('large-text', preferences.largeText);
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(preferences));
    } catch {
      // Storage can be unavailable (for example private browsing); preferences still apply for this session.
    }
  }, [preferences]);

  const setLanguage = useCallback((language) => {
    if (!LANGUAGES.some((item) => item.code === language)) {
      return;
    }
    setPreferences((current) => ({ ...current, language }));
  }, []);

  const toggleLargeText = useCallback(() => {
    setPreferences((current) => ({ ...current, largeText: !current.largeText }));
  }, []);

  const toggleVoiceAnnouncements = useCallback(() => {
    setPreferences((current) => ({ ...current, voiceAnnouncements: !current.voiceAnnouncements }));
  }, []);

  const t = useCallback((key, vars) => translate(preferences.language, key, vars), [preferences.language]);

  const value = useMemo(() => ({
    ...preferences,
    setLanguage,
    toggleLargeText,
    toggleVoiceAnnouncements,
    t,
  }), [preferences, setLanguage, toggleLargeText, toggleVoiceAnnouncements, t]);

  return <PreferencesContext.Provider value={value}>{children}</PreferencesContext.Provider>;
}

export function usePreferences() {
  const context = useContext(PreferencesContext);
  if (!context) {
    throw new Error('usePreferences must be used inside a PreferencesProvider.');
  }
  return context;
}

export function useTranslation() {
  return usePreferences().t;
}
