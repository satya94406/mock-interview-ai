export const ttsSupported =
  typeof window !== 'undefined' && 'speechSynthesis' in window && 'SpeechSynthesisUtterance' in window;

let token = 0;

export function cancelSpeech() {
  token += 1;
  if (ttsSupported) window.speechSynthesis.cancel();
}

function pickVoice() {
  const voices = window.speechSynthesis.getVoices();
  return (
    voices.find((v) => v.lang === 'en-US' && /Google|Natural|Samantha|Microsoft/i.test(v.name)) ||
    voices.find((v) => v.lang && v.lang.startsWith('en')) ||
    null
  );
}

export function speak(text, { onEnd, onError } = {}) {
  if (!ttsSupported) {
    onError?.('unsupported');
    return;
  }
  cancelSpeech();
  const mine = token;
  setTimeout(() => {
    if (mine !== token) return;
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'en-US';
    utterance.rate = 0.95;
    const voice = pickVoice();
    if (voice) utterance.voice = voice;
    utterance.onend = () => {
      if (mine === token) onEnd?.();
    };
    utterance.onerror = (event) => {
      if (mine === token) onError?.(event.error);
    };
    window.speechSynthesis.speak(utterance);
  }, 60);
}
