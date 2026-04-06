import { useCallback, useEffect, useRef, useState } from 'react';
import { askMalekGpt } from '../api.js';
import { extractApiError } from '../apiError.js';

const MALEKGPT_VERSION = '1.0.0';

const SAMPLE_QUESTIONS = [
  "Qu'est-ce que al-Muwatta ?",
  "Qui est Imām Mālik ?",
  "Comment l'école mālikite aborde-t-elle la prière en voyage ?",
];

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
  const [helpOpen, setHelpOpen] = useState(false);
  const scrollRef = useRef(null);
  const inputRef = useRef(null);
  const helpWrapRef = useRef(null);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
    }
  }, [messages, open]);

  useEffect(() => {
    if (!helpOpen) return;
    function onPointerDown(e) {
      if (helpWrapRef.current && !helpWrapRef.current.contains(e.target)) {
        setHelpOpen(false);
      }
    }
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('touchstart', onPointerDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('touchstart', onPointerDown);
    };
  }, [helpOpen]);

  useEffect(() => {
    if (!open) setHelpOpen(false);
  }, [open]);

  const applySampleQuestion = useCallback((q) => {
    setInput(q);
    setHelpOpen(false);
    requestAnimationFrame(() => inputRef.current?.focus());
  }, []);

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
      {open && (
        <div id="malekgpt-panel" className="malekgpt-panel card shadow-lg" data-testid="malekgpt-panel">
          <div className="malekgpt-panel-head">
            <div className="malekgpt-panel-head-text">
              <div className="malekgpt-panel-title-row">
                <span className="malekgpt-panel-title">MalekGPT</span>
                <span className="malekgpt-panel-version" title="Version">
                  v{MALEKGPT_VERSION}
                </span>
              </div>
              <div className="malekgpt-panel-sub small">
                Assistant RAG : réponses à partir de tes PDF (école mālikite). FR / AR / EN. Quotas journaliers : invité 3
                questions ; connecté (particulier 10, école 20, offre premium école 50).{' '}
              </div>
            </div>
            <div className="malekgpt-panel-head-actions" ref={helpWrapRef}>
              <button
                type="button"
                className="malekgpt-help-btn"
                onClick={() => setHelpOpen((v) => !v)}
                aria-expanded={helpOpen}
                aria-controls={helpOpen ? 'malekgpt-help-popover' : undefined}
                aria-label="Aide et exemples de questions"
              >
                ?
              </button>
              {helpOpen && (
                <div
                  id="malekgpt-help-popover"
                  className="malekgpt-help-popover"
                  role="dialog"
                  aria-label="Exemples de questions"
                >
                  <div className="malekgpt-help-popover-title">Essayer une question</div>
                  <ul className="malekgpt-help-list">
                    {SAMPLE_QUESTIONS.map((q) => (
                      <li key={q}>
                        <button type="button" className="malekgpt-help-q" onClick={() => applySampleQuestion(q)}>
                          {q}
                        </button>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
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
              ref={inputRef}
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
      <div className="malekgpt-fab-stack">
        <button
          type="button"
          data-testid="malekgpt-fab"
          className={`malekgpt-fab ${open ? 'malekgpt-fab--open' : 'malekgpt-fab--idle'}`}
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          aria-controls={open ? 'malekgpt-panel' : undefined}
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
        <div className="malekgpt-fab-version">v{MALEKGPT_VERSION}</div>
      </div>
    </div>
  );
}
