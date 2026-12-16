import { useCallback, useEffect, useRef, useState } from 'react';
import { usePreferences } from '../context/PreferencesContext.jsx';

const VOICE_LANG = { en: 'en-IN', hi: 'hi-IN', mr: 'mr-IN' };

export function isSpeechSupported() {
  return typeof window !== 'undefined'
    && 'speechSynthesis' in window
    && typeof window.SpeechSynthesisUtterance === 'function';
}

export function spokenToken(tokenNumber) {
  return String(tokenNumber || '').replace(/-/g, ' ');
}

export default function useVoiceAnnouncement() {
  const { language, voiceAnnouncements } = usePreferences();
  const [supported] = useState(isSpeechSupported);
  const lastKeyRef = useRef('');

  const speakText = useCallback((text) => {
    if (!supported || !text) {
      return false;
    }
    try {
      window.speechSynthesis.cancel();
      const utterance = new window.SpeechSynthesisUtterance(text);
      utterance.lang = VOICE_LANG[language] || 'en-IN';
      utterance.rate = 0.92;
      window.speechSynthesis.speak(utterance);
      return true;
    } catch {
      return false;
    }
  }, [supported, language]);

  // The key is remembered even while announcements are off, so turning the
  // setting on never replays a call that was already shown on the board.
  const announce = useCallback((key, text) => {
    if (!key || lastKeyRef.current === key) {
      return false;
    }
    lastKeyRef.current = key;
    if (!supported || !voiceAnnouncements || !text) {
      return false;
    }
    return speakText(text);
  }, [supported, voiceAnnouncements, speakText]);

  const testVoice = useCallback((text) => speakText(text), [speakText]);

  useEffect(() => () => {
    if (supported) {
      try {
        window.speechSynthesis.cancel();
      } catch {
        // Ignore teardown errors from browsers without a usable speech engine.
      }
    }
  }, [supported]);

  return { supported, announce, testVoice };
}
