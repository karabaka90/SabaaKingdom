import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { createSessionSocket } from '../ws.js';

function leaderboardTop(players) {
  return [...players].sort((a, b) => b.score - a.score);
}

export default function PlayPage() {
  const { sessionId } = useParams();
  const player = useMemo(() => JSON.parse(sessionStorage.getItem('quizPlayer') || '{}'), []);
  const isHost = !!player.host;
  const [event, setEvent] = useState(null);
  const [timeLeft, setTimeLeft] = useState(0);
  const [selected, setSelected] = useState(null);
  const [lastQuestion, setLastQuestion] = useState(null);
  const [showFinalPopup, setShowFinalPopup] = useState(false);
  const timerRef = useRef(null);
  const timerDeadlineRef = useRef(0);
  const questionStartRef = useRef(0);
  const clientRef = useRef(null);

  useEffect(() => {
    const client = createSessionSocket(sessionId, (incoming) => {
      setEvent(incoming);
      if (incoming.type === 'QUESTION_STARTED' && incoming.question) {
        setLastQuestion(incoming.question);
        setSelected(null);
        setTimeLeft(incoming.question.timerSeconds);
        timerDeadlineRef.current = Date.now() + incoming.question.timerSeconds * 1000;
        questionStartRef.current = Date.now();
      }
      if (incoming.type === 'QUESTION_REVEAL' && incoming.question) {
        setLastQuestion(incoming.question);
        setTimeLeft(0);
      }
      if (incoming.type === 'GAME_FINISHED') {
        setShowFinalPopup(true);
      }
    });
    clientRef.current = client;
    return () => {
      if (timerRef.current) clearInterval(timerRef.current);
      client.deactivate();
    };
  }, [sessionId]);

  useEffect(() => {
    if (!event?.question || event?.type !== 'QUESTION_STARTED') {
      if (timerRef.current) clearInterval(timerRef.current);
      return;
    }
    if (timerRef.current) clearInterval(timerRef.current);
    timerRef.current = setInterval(() => {
      const msLeft = Math.max(0, timerDeadlineRef.current - Date.now());
      const sec = Math.ceil(msLeft / 1000);
      setTimeLeft(sec);
      if (sec <= 0 && timerRef.current) {
        clearInterval(timerRef.current);
      }
    }, 250);
    return () => {
      if (timerRef.current) clearInterval(timerRef.current);
    };
  }, [event?.type, event?.question?.id]);

  const leaderboard = leaderboardTop(event?.leaderboard || []);

  function send(dest, body) {
    const c = clientRef.current;
    if (!c || !c.connected) return;
    c.publish({ destination: dest, body: JSON.stringify(body) });
  }

  function nextQuestion() {
    send('/app/session.next', { sessionId, hostId: player.playerId });
  }

  function reveal() {
    send('/app/session.reveal', { sessionId, hostId: player.playerId });
  }

  function answer(choice) {
    if (!event?.question || event?.type !== 'QUESTION_STARTED') return;
    setSelected(choice);
    const responseTimeMs = Math.max(0, Date.now() - questionStartRef.current);
    send('/app/session.answer', {
      sessionId,
      playerId: player.playerId,
      questionId: event.question.id,
      selectedChoice: choice,
      responseTimeMs,
    });
  }

  const activeQuestion = event?.question || lastQuestion;
  const revealType = event?.type === 'QUESTION_REVEAL';
  const myResult = revealType ? (event?.answerResults || []).find((r) => r.playerId === player.playerId) : null;
  const localChoiceIsCorrect = revealType && selected !== null && selected === event?.correctAnswer;
  const showTimedOut = revealType && !myResult && selected === null;

  return (
    <div className="container py-3 py-md-4">
      <div className="d-flex justify-content-between align-items-center mb-3">
        <div>
          <h2 className="h5 mb-0">Session {sessionId}</h2>
          <small className="text-muted">{isHost ? 'Narrateur' : 'Participant'}</small>
        </div>
        <Link to="/" className="btn btn-outline-secondary btn-sm">Accueil</Link>
      </div>

      <div className="card quiz-card mb-3 p-3">
        <h3 className="h6">Lobby / Classement</h3>
        <ol className="mb-0">
          {leaderboard.map((p) => (
            <li key={p.id}>
              {p.name} - {p.score} pts
            </li>
          ))}
        </ol>
      </div>

      {activeQuestion && (
        <div className="card quiz-card p-3 p-md-4 mb-3">
          <div className="d-flex justify-content-between align-items-center mb-2">
            <span className="badge text-bg-dark">Q {activeQuestion.index}/{activeQuestion.total}</span>
            <span className="timer">{timeLeft}s</span>
          </div>
          <h3 className="h5 mb-3">{activeQuestion.question}</h3>
          <div className="d-grid gap-2">
            {activeQuestion.choices.map((c, i) => {
              const isCorrect = revealType && event.correctAnswer === i;
              const isWrongChosen = revealType && selected === i && !isCorrect;
              const isSelected = !revealType && selected === i;
              return (
                <button
                  key={i}
                  className={`btn btn-outline-dark big-btn answer-btn ${isSelected ? 'selected' : ''} ${isCorrect ? 'correct' : ''} ${isWrongChosen ? 'wrong' : ''}`}
                  onClick={() => answer(i)}
                  disabled={revealType}
                >
                  {String.fromCharCode(65 + i)}. {c}
                </button>
              );
            })}
          </div>
          {revealType && (
            <div className="mt-3 p-3 border rounded bg-light">
              <div className="fw-bold mb-2">
                Bonne réponse : {String.fromCharCode(65 + event.correctAnswer)} (
                {activeQuestion.choices[event.correctAnswer]})
              </div>
              {myResult ? (
                <div className={`fw-semibold ${myResult.correct ? 'text-success' : 'text-danger'}`}>
                  {myResult.correct ? 'Votre réponse est juste ✅' : 'Votre réponse est fausse ❌'}
                  {myResult.pointsAwarded > 0 ? ` (+${myResult.pointsAwarded} pts)` : ''}
                </div>
              ) : selected !== null ? (
                <div className={`fw-semibold ${localChoiceIsCorrect ? 'text-success' : 'text-danger'}`}>
                  {localChoiceIsCorrect ? 'Votre réponse est juste ✅' : 'Votre réponse est fausse ❌'}
                </div>
              ) : showTimedOut ? (
                <div className="text-danger fw-semibold">Vous n'avez pas répondu à temps.</div>
              ) : (
                <div className="text-muted fw-semibold">Résultat en attente…</div>
              )}
            </div>
          )}
        </div>
      )}

      {isHost && (
        <div className="d-grid gap-2 mb-3">
          <button className="btn btn-dark big-btn" onClick={nextQuestion}>Question suivante</button>
          <button className="btn btn-warning big-btn" onClick={reveal}>Afficher la bonne réponse</button>
        </div>
      )}

      {event?.type === 'GAME_FINISHED' && showFinalPopup && (
        <div className="final-popup-overlay" role="dialog" aria-modal="true" aria-label="Resultat final">
          <div className="final-popup-card">
            <div className="final-popup-title">Resultat final</div>
            <div className="final-popup-subtitle">Top 3 du Royaume</div>
            <div className="final-podium">
              {leaderboard.slice(0, 3).map((p, idx) => (
                <div key={p.id} className={`final-podium-item rank-${idx + 1}`}>
                  <div className="medal">{idx === 0 ? '🥇' : idx === 1 ? '🥈' : '🥉'}</div>
                  <div className="name">{p.name}</div>
                  <div className="score">{p.score} pts</div>
                </div>
              ))}
            </div>
            <div className="final-list">
              <div className="small text-muted mb-2">Classement complet</div>
              <ol className="mb-0">
                {leaderboard.map((p) => (
                  <li key={`all-${p.id}`}>
                    {p.name} - {p.score} pts
                  </li>
                ))}
              </ol>
            </div>
            <div className="d-flex gap-2 mt-3">
              <button className="btn btn-outline-dark flex-fill" onClick={() => setShowFinalPopup(false)}>
                Fermer
              </button>
              <Link to="/" className="btn btn-dark flex-fill">
                Retour accueil
              </Link>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
