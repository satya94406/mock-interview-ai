import { useCallback, useEffect, useRef, useState } from 'react';

const Recognition =
  typeof window !== 'undefined' ? window.SpeechRecognition || window.webkitSpeechRecognition : null;

export const sttSupported = Boolean(Recognition);

export default function useSpeechRecognition({ lang = 'en-US', onFinal, onError }) {
  const [listening, setListening] = useState(false);
  const [interim, setInterim] = useState('');
  const recRef = useRef(null);
  const wanted = useRef(false);
  const active = useRef(false);
  const waiters = useRef([]);
  const callbacks = useRef({ onFinal, onError });
  callbacks.current = { onFinal, onError };

  const start = useCallback(() => {
    if (!Recognition) {
      callbacks.current.onError?.('unsupported');
      return;
    }
    if (wanted.current) return;

    const rec = new Recognition();
    rec.lang = lang;
    rec.continuous = true;
    rec.interimResults = true;

    rec.onstart = () => setListening(true);
    rec.onresult = (event) => {
      let finalText = '';
      let interimText = '';
      for (let i = event.resultIndex; i < event.results.length; i += 1) {
        const result = event.results[i];
        if (result.isFinal) finalText += result[0].transcript;
        else interimText += result[0].transcript;
      }
      setInterim(interimText);
      if (finalText.trim()) callbacks.current.onFinal?.(finalText.trim());
    };
    rec.onerror = (event) => {
      if (event.error === 'no-speech' || event.error === 'aborted') return;
      wanted.current = false;
      callbacks.current.onError?.(event.error);
    };
    rec.onend = () => {
      setInterim('');
      if (wanted.current) {
        try {
          rec.start();
          return;
        } catch {
          wanted.current = false;
        }
      }
      active.current = false;
      setListening(false);
      const pending = waiters.current;
      waiters.current = [];
      pending.forEach((resolve) => resolve());
    };

    recRef.current = rec;
    wanted.current = true;
    active.current = true;
    try {
      rec.start();
    } catch {
      wanted.current = false;
      active.current = false;
      callbacks.current.onError?.('start-failed');
    }
  }, [lang]);

  const stop = useCallback(
    () =>
      new Promise((resolve) => {
        const rec = recRef.current;
        wanted.current = false;
        if (!rec || !active.current) {
          resolve();
          return;
        }
        waiters.current.push(resolve);
        try {
          rec.stop();
        } catch {
          resolve();
        }
        setTimeout(resolve, 1500);
      }),
    [],
  );

  useEffect(
    () => () => {
      wanted.current = false;
      try {
        recRef.current?.abort();
      } catch {
      }
    },
    [],
  );

  return { listening, interim, start, stop };
}
