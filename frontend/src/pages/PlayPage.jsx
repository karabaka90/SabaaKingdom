import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { createSessionSocket } from '../ws.js';
import { QRCodeSVG } from 'qrcode.react';
import { submitClaim } from '../api.js';

function leaderboardTop(players) {
  return [...players].sort((a, b) => b.score - a.score);
}

function readQuizPlayer() {
  try {
    return JSON.parse(sessionStorage.getItem('quizPlayer') || '{}');
  } catch {
    return {};
  }
}

function normalizeSessionId(id) {
  return (id || '').trim().toUpperCase();
}

export default function PlayPage() {
  const { sessionId } = useParams();
  const navigate = useNavigate();
  const [player, setPlayer] = useState(null);
  const [sessionReady, setSessionReady] = useState(false);
  const [event, setEvent] = useState(null);
  const [timeLeft, setTimeLeft] = useState(0);
  const [selected, setSelected] = useState(null);
  const [lastQuestion, setLastQuestion] = useState(null);
  const [showFinalPopup, setShowFinalPopup] = useState(false);
  const [showInvitePopup, setShowInvitePopup] = useState(false);
  const [showClaimPopup, setShowClaimPopup] = useState(false);
  const [claimMessage, setClaimMessage] = useState('');
  const [claimError, setClaimError] = useState('');
  const [claimSuccess, setClaimSuccess] = useState('');
  const [claimLoading, setClaimLoading] = useState(false);
  const claimSuccessTimeoutRef = useRef(null);
  const timerRef = useRef(null);
  const timerDeadlineRef = useRef(0);
  const questionStartRef = useRef(0);
  const clientRef = useRef(null);
  const previousRanksRef = useRef(new Map());
  const [questionTotalTime, setQuestionTotalTime] = useState(0);

  const isHost = !!player?.host;

  useLayoutEffect(() => {
    setSessionReady(false);
    const urlId = normalizeSessionId(sessionId);
    const stored = readQuizPlayer();
    const storedId = normalizeSessionId(stored.sessionId);
    if (!stored.sessionId || storedId !== urlId) {
      sessionStorage.removeItem('quizPlayer');
      navigate(`/join/${urlId}`, { replace: true });
      return;
    }
    setPlayer(stored);
    setSessionReady(true);
  }, [sessionId, navigate]);

  useEffect(() => {
    if (!sessionReady) {
      return undefined;
    }
    const client = createSessionSocket(sessionId, (incoming) => {
      setEvent(incoming);
      if (incoming.type === 'QUESTION_STARTED' && incoming.question) {
        setLastQuestion(incoming.question);
        setSelected(null);
        setClaimSuccess('');
        setTimeLeft(incoming.question.timerSeconds);
        setQuestionTotalTime(incoming.question.timerSeconds);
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
      if (claimSuccessTimeoutRef.current) clearTimeout(claimSuccessTimeoutRef.current);
      client.deactivate();
    };
  }, [sessionId, sessionReady]);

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
  const maxScore = leaderboard[0]?.score || 0;
  const rivalGap = leaderboard.length >= 2 ? leaderboard[0].score - leaderboard[1].score : null;
  const enhancedLeaderboard = leaderboard.map((p, idx) => {
    const rank = idx + 1;
    const previousRank = previousRanksRef.current.get(p.id);
    const movement = previousRank == null ? 0 : previousRank - rank;
    return { ...p, rank, movement };
  });

  useEffect(() => {
    const next = new Map();
    leaderboard.forEach((p, idx) => {
      next.set(p.id, idx + 1);
    });
    previousRanksRef.current = next;
  }, [event?.leaderboard]);

  if (!sessionReady || !player?.playerId) {
    return (
      <div className="container py-3 py-md-4">
        <div className="alert alert-info mb-0">Chargement de la session…</div>
      </div>
    );
  }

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

  function removePlayer(targetPlayerId, targetName) {
    if (!isHost || !targetPlayerId || targetPlayerId === player.playerId) return;
    const ok = window.confirm(`Supprimer ${targetName} de la session ?`);
    if (!ok) return;
    send('/app/session.remove-player', {
      sessionId,
      hostId: player.playerId,
      playerId: targetPlayerId,
    });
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
  const started = event?.status === 'RUNNING' || !!activeQuestion;
  const timerEnded = timeLeft <= 0;
  const myResult = revealType ? (event?.answerResults || []).find((r) => r.playerId === player.playerId) : null;
  const localChoiceIsCorrect = revealType && selected !== null && selected === event?.correctAnswer;
  const showTimedOut = revealType && !myResult && selected === null;
  const shareLink = `${window.location.origin}/join/${sessionId}`;
  const halfTimeReached = event?.type === 'QUESTION_STARTED'
    && questionTotalTime > 0
    && timeLeft > 0
    && timeLeft <= Math.floor(questionTotalTime / 2);
  const myRank = leaderboard.findIndex((p) => p.id === player.playerId) + 1;
  const myLevel = player.level || 'CHILD';

  function rewardMessage(rank, level) {
    const levelLabel = {
      CHILD: 'Apprenti',
      ADULT: 'Citoyen',
      MUSLIM_PRO: 'Gardien',
      MUSLIM_PRO_MAX: 'Elite',
      MUSLIM_PRO_MAX_PLUS: 'Sage',
    }[level] || 'Heros';
    if (rank === 1) {
      return `La Reine Balkiss te salue, ${levelLabel}! Ton triomphe ouvre la porte du niveau suivant.`;
    }
    if (rank === 2) {
      return `Balkiss voit ton potentiel, ${levelLabel}: encore un effort et le trone du savoir sera a toi.`;
    }
    if (rank === 3) {
      return `Belle avancee, ${levelLabel}! La Reine Balkiss t'encourage a forger ton esprit pour la prochaine bataille.`;
    }
    return `Le Royaume de Sabaa compte sur toi: renforce les murs du savoir et reviens plus fort a la prochaine session.`;
  }

  async function nativeShare() {
    try {
      if (navigator.share) {
        await navigator.share({
          title: 'Royaume de Sabaa',
          text: `Rejoins ma session ${sessionId}`,
          url: shareLink,
        });
      } else if (navigator.clipboard) {
        await navigator.clipboard.writeText(shareLink);
      }
    } catch {
      // User can still use manual links below.
    }
  }

  async function sendClaim() {
    if (!activeQuestion) return;
    if (!revealType || event?.correctAnswer == null) {
      setClaimError('La reclamation est disponible apres affichage de la reponse.');
      return;
    }
    const msg = claimMessage.trim();
    if (!msg) {
      setClaimError('Ajoute une petite remarque.');
      return;
    }
    if (msg.length > 160) {
      setClaimError('Maximum 160 caracteres.');
      return;
    }
    setClaimError('');
    setClaimSuccess('');
    setClaimLoading(true);
    try {
      const selectedIndex = myResult?.selectedChoice ?? selected;
      const userSelectedAnswer = selectedIndex == null
        ? 'Aucune reponse'
        : `${String.fromCharCode(65 + selectedIndex)}. ${activeQuestion.choices[selectedIndex] || ''}`;
      const siteCorrectAnswer = `${String.fromCharCode(65 + event.correctAnswer)}. ${activeQuestion.choices[event.correctAnswer] || ''}`;
      const otherChoices = activeQuestion.choices
        .map((choice, idx) => ({ choice, idx }))
        .filter((item) => item.idx !== event.correctAnswer)
        .map((item) => `${String.fromCharCode(65 + item.idx)}. ${item.choice}`)
        .slice(0, 3);
      await submitClaim({
        sessionId,
        playerId: player.playerId,
        playerName: player.name || 'Invité',
        questionId: activeQuestion.id,
        questionText: activeQuestion.question,
        userSelectedAnswer,
        siteCorrectAnswer,
        otherChoices,
        message: msg,
      });
      setShowClaimPopup(false);
      setClaimMessage('');
      setClaimSuccess("Reclamation envoyee. Merci d'aider a renforcer les murs du Royaume de Sabaa.");
      if (claimSuccessTimeoutRef.current) clearTimeout(claimSuccessTimeoutRef.current);
      claimSuccessTimeoutRef.current = setTimeout(() => {
        setClaimSuccess('');
      }, 4000);
    } catch (e) {
      setClaimError(e.response?.data?.detail || 'Impossible d envoyer la reclamation.');
    } finally {
      setClaimLoading(false);
    }
  }

  return (
    <div className={`container py-3 py-md-4 ${halfTimeReached ? 'danger-side-flash' : ''}`}>
      <div className="d-flex justify-content-between align-items-center mb-3">
        <div>
          <h2 className="h5 mb-0">Session {sessionId}</h2>
          <small className="text-muted">{isHost ? 'Narrateur' : 'Participant'}</small>
        </div>
        <div className="d-flex gap-2">
          {isHost && (
            <button className="btn btn-outline-dark btn-sm" onClick={() => setShowInvitePopup(true)}>
              Inviter
            </button>
          )}
          <Link to="/" className="btn btn-outline-secondary btn-sm">Accueil</Link>
        </div>
      </div>

      <div className="card quiz-card mb-3 p-3">
        <h3 className="h6">Lobby / Classement</h3>
        {rivalGap !== null && (
          <div className="challenge-banner mb-2">
            Duel en tete: seulement <strong>{rivalGap} pts</strong> d'ecart entre #1 et #2
          </div>
        )}
        <ol className="mb-0 ps-0 leaderboard-list">
          {enhancedLeaderboard.map((p) => (
            <li
              key={p.id}
              className={`leaderboard-item d-flex align-items-center justify-content-between gap-2 py-2 ${p.id === player.playerId ? 'me' : ''}`}
            >
              <div className="d-flex align-items-center gap-2 flex-grow-1">
                <span className={`rank-badge rank-${Math.min(3, p.rank)}`}>#{p.rank}</span>
                <div className="flex-grow-1">
                  <div className="fw-semibold">
                    {p.name}
                    {p.movement > 0 && <span className="ms-2 text-success">↑{p.movement}</span>}
                    {p.movement < 0 && <span className="ms-2 text-danger">↓{Math.abs(p.movement)}</span>}
                  </div>
                  <div className="score-track">
                    <div
                      className="score-fill"
                      style={{ width: `${maxScore > 0 ? Math.max(8, Math.round((p.score / maxScore) * 100)) : 8}%` }}
                    />
                  </div>
                </div>
                <span className="fw-bold">{p.score} pts</span>
              </div>
              {isHost && p.id !== player.playerId && (
                <button
                  className="btn btn-outline-danger btn-sm"
                  onClick={() => removePlayer(p.id, p.name)}
                >
                  Supprimer
                </button>
              )}
            </li>
          ))}
        </ol>
      </div>

      {isHost && showInvitePopup && (
        <div className="invite-popup-overlay" role="dialog" aria-modal="true" aria-label="Inviter des participants">
          <div className="invite-popup-card">
            <h3 className="h6 mb-2">Inviter des participants</h3>
            <div className="small text-muted mb-2">Partage ce lien ou ce QR code</div>
            <div className="invite-link mb-2">{shareLink}</div>
            <div className="d-flex flex-wrap gap-2 mb-3">
              <button className="btn btn-dark btn-sm" onClick={nativeShare}>Share link</button>
              <a
                className="btn btn-success btn-sm"
                href={`https://wa.me/?text=${encodeURIComponent(`Rejoins ma session Sabaa: ${shareLink}`)}`}
                target="_blank"
                rel="noreferrer"
              >
                WhatsApp
              </a>
              <a
                className="btn btn-primary btn-sm"
                href={`https://www.messenger.com/new?text=${encodeURIComponent(`Rejoins ma session Sabaa: ${shareLink}`)}`}
                target="_blank"
                rel="noreferrer"
              >
                Messenger
              </a>
            </div>
            <div className="qr-box mb-3">
              <QRCodeSVG value={shareLink} size={180} includeMargin />
            </div>
            <button className="btn btn-outline-dark w-100" onClick={() => setShowInvitePopup(false)}>
              Fermer
            </button>
          </div>
        </div>
      )}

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
              <div className="mt-3">
                <button className="btn btn-outline-danger btn-sm" onClick={() => setShowClaimPopup(true)}>
                  Signaler la reponse
                </button>
              </div>
              {claimSuccess && <div className="alert alert-success py-2 mt-2 mb-0">{claimSuccess}</div>}
            </div>
          )}
        </div>
      )}

      {showClaimPopup && (
        <div className="claim-popup-overlay" role="dialog" aria-modal="true" aria-label="Signaler une reponse">
          <div className="claim-popup-card">
            <h3 className="h6 mb-2">Signaler une reponse</h3>
            <div className="small text-muted mb-2">
              Une phrase courte pour expliquer la reclamation.
            </div>
            <textarea
              className="form-control"
              rows={2}
              maxLength={160}
              placeholder="Ex: La bonne reponse semble incorrecte selon..."
              value={claimMessage}
              onChange={(e) => setClaimMessage(e.target.value)}
            />
            <div className="small text-muted mt-1">{claimMessage.length}/160</div>
            {claimError && <div className="alert alert-danger py-2 mt-2 mb-0">{claimError}</div>}
            <div className="d-flex gap-2 mt-3">
              <button className="btn btn-outline-dark flex-fill" onClick={() => setShowClaimPopup(false)} disabled={claimLoading}>
                Annuler
              </button>
              <button className="btn btn-dark flex-fill" onClick={sendClaim} disabled={claimLoading}>
                Envoyer
              </button>
            </div>
          </div>
        </div>
      )}

      {isHost && (
        <div className="d-grid gap-2 mb-3">
          {!started && (
            <button className="btn btn-dark big-btn" onClick={nextQuestion}>
              Commencer la partie
            </button>
          )}
          {started && !revealType && (
            <button
              className="btn btn-warning big-btn"
              onClick={reveal}
              disabled={!timerEnded}
            >
              Afficher la bonne reponse
            </button>
          )}
          {started && revealType && (
            <button className="btn btn-dark big-btn" onClick={nextQuestion}>
              Question suivante
            </button>
          )}
        </div>
      )}

      {!isHost && !started && (
        <div className="card quiz-card p-3 mb-3">
          <h3 className="h6 mb-2">Le narrateur prepare la partie...</h3>
          <p className="mb-0 text-muted">
            Restez prets ! Invitez les autres participants et soyez rapides, la session commence bientot.
          </p>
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
              <div className="alert alert-warning py-2 mb-2">
                {rewardMessage(myRank, myLevel)}
              </div>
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
