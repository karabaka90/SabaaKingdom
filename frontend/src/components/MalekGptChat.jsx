import { useCallback, useEffect, useRef, useState } from 'react';
import { askMalekGpt } from '../api.js';
import { extractApiError } from '../apiError.js';

/**
 * @param {boolean} [open] — mode contrôlé : état ouverture
 * @param {(open: boolean) => void} [onOpenChange] — mode contrôlé : setter
 */
export default function MalekGptChat({ open: openProp, onOpenChange }) {
  const uncontrolled = typeof onOpenChange !== 'function';
  const [internalOpen, setInternalOpen] = useState(false);
  const open = uncontrolled ? internalOpen : !!openProp;

  function setOpen(next) {
    if (uncontrolled) {
      setInternalOpen(typeof next === 'function' ? next(internalOpen) : next);
    } else {
      onOpenChange(typeof next === 'function' ? next(!!openProp) : next);
    }
  }

  const [input, setInput] = useState('');
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(false);
  const scrollRef = useRef(null);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
    }
  }, [messages, open]);

  const send = useCallback(async () => {
    const q = input.trim();
    if (!q || loading) return;
    setInput('');
    setMessages((m) => [...m, { role: 'user', text: q }]);
    setLoading(true);
    try {
      const res = await askMalekGpt(q);
      const src =
        Array.isArray(res.sources) && res.sources.length > 0 ? `Sources : ${res.sources.join(' · ')}` : '';
      setMessages((m) => [...m, { role: 'assistant', text: res.answer || '', sources: src }]);
    } catch (err) {
      const msg = extractApiError(err, 'Erreur MalekGPT');
      setMessages((m) => [...m, { role: 'assistant', text: msg, sources: '' }]);
    } finally {
      setLoading(false);
    }
  }, [input, loading]);

  return (
    <div className="malekgpt-wrap" aria-live="polite">
      <button
        type="button"
        className={`malekgpt-fab ${open ? 'malekgpt-fab--open' : 'malekgpt-fab--idle'}`}
        onClick={() => setOpen((v) => !v)}
        aria-expanded={open}
        aria-controls="malekgpt-panel"
      >
        <span className="malekgpt-fab__icon" aria-hidden>
          {open ? (
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
              <path
                d="M18 6L6 18M6 6l12 12"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
              />
            </svg>
          ) : (
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
              <path
                d="M21 11.5a8.38 8.38 0 01-.9 3.8 8.5 8.5 0 01-7.6 4.7 8.38 8.38 0 01-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 01-.9-3.8 8.5 8.5 0 014.7-7.6 8.38 8.38 0 013.8-.9h.5a8.48 8.48 0 018 8.5z"
                stroke="currentColor"
                strokeWidth="1.75"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
              <path d="M9.5 10a.5.5 0 110-1 .5.5 0 010 1zm2.5 0a.5.5 0 110-1 .5.5 0 010 1zm2.5 0a.5.5 0 110-1 .5.5 0 010 1z" fill="currentColor" />
            </svg>
          )}
        </span>
        {open ? (
          <span className="malekgpt-fab__label">
            <span className="malekgpt-fab__title">Fermer</span>
            <span className="malekgpt-fab__sub">Masquer le chat</span>
          </span>
        ) : (
          <span className="malekgpt-fab__label">
            <span className="malekgpt-fab__title">MalekGPT</span>
            <span className="malekgpt-fab__sub">Poser une question</span>
          </span>
        )}
      </button>

      {open && (
        <div id="malekgpt-panel" className="malekgpt-panel card shadow-lg">
          <div className="malekgpt-panel-head">
            <div>
              <div className="malekgpt-panel-title">MalekGPT</div>
              <div className="malekgpt-panel-sub small">
                Assistant RAG : réponses à partir de tes PDF (école mālikite). FR / AR / EN.
              </div>
            </div>
          </div>
          <div ref={scrollRef} className="malekgpt-messages">
            {messages.length === 0 && (
              <div className="small text-muted">
                Pose une question en français, en arabe ou en anglais. Exemple : « Qu’est-ce que le fiqh selon Imam Mālik
                ? »
              </div>
            )}
            {messages.map((msg, i) => (
              <div key={i} className={`malekgpt-bubble malekgpt-bubble--${msg.role}`}>
                <div className="malekgpt-bubble-text">{msg.text}</div>
                {msg.sources ? <div className="malekgpt-bubble-src small mt-1">{msg.sources}</div> : null}
              </div>
            ))}
            {loading && (
              <div className="malekgpt-bubble malekgpt-bubble--assistant d-flex align-items-center">
                <span className="spinner-border spinner-border-sm text-dark" role="status" aria-hidden="true" />
                <span className="ms-2 small">Recherche dans les sources…</span>
              </div>
            )}
          </div>
          <div className="malekgpt-input-row">
            <input
              className="form-control form-control-sm"
              placeholder="Ta question…"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && !e.shiftKey && (e.preventDefault(), send())}
              disabled={loading}
              aria-label="Question pour MalekGPT"
            />
            <button type="button" className="btn btn-sm malekgpt-send-btn" onClick={send} disabled={loading || !input.trim()}>
              Envoyer
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
