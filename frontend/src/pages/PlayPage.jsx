import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { createSessionSocket } from '../ws.js';
import { QRCodeSVG } from 'qrcode.react';
import { getSessionLobby, updateSessionPreferences, submitClaim, submitQuestionReport } from '../api.js';
import { extractApiError } from '../apiError.js';
import SessionPrefHint from '../components/SessionPrefHint.jsx';
import MalekGptChat from '../components/MalekGptChat.jsx';
import { clearQuizPlayer, readQuizPlayer } from '../quizSession.js';
import { langLabel, useUiLanguage } from '../i18n/index.js';

/** Durées proposées en lobby (doit rester aligné avec l’UI). */
const QUESTION_TIMER_CHOICES = [5, 10, 15, 20];

function snapQuestionTimerSeconds(sec) {
  if (!Number.isFinite(sec)) return 10;
  if (QUESTION_TIMER_CHOICES.includes(sec)) return sec;
  return QUESTION_TIMER_CHOICES.reduce((best, t) =>
    (Math.abs(t - sec) < Math.abs(best - sec) ? t : best));
}

const LOBBY_QUESTION_COUNTS = [10, 20];

/** Réclamation sur la réponse affichée : masqué pour l’instant, réactivation prévue. */
const SHOW_CLAIM_ANSWER_BUTTON = false;

function SessionInviteContent({ shareLink, onShareLink, omitTitle = false }) {
  const { t } = useUiLanguage();
  const shareText = t('play.shareText', { link: shareLink });
  return (
    <>
      {!omitTitle && <h3 className="h6 mb-2">{t('play.inviteParticipants')}</h3>}
      <div className="small text-muted mb-2">{t('play.inviteShareHint')}</div>
      <div className="invite-link mb-2">{shareLink}</div>
      <div className="invite-share-row mb-3" role="group" aria-label={t('play.inviteShareAria')}>
        <button type="button" className="invite-share-btn invite-share-btn--copy" onClick={onShareLink}>
          <span className="invite-share-btn__icon" aria-hidden>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
              <rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" strokeWidth="2" />
              <path d="M5 15H4a2 2 0 01-2-2V4a2 2 0 012-2h9a2 2 0 012 2v1" stroke="currentColor" strokeWidth="2" />
            </svg>
          </span>
          {t('play.copyLink')}
        </button>
        <a
          className="invite-share-btn invite-share-btn--messenger"
          href={`https://www.messenger.com/new?text=${encodeURIComponent(shareText)}`}
          target="_blank"
          rel="noreferrer"
        >
          <span className="invite-share-btn__icon" aria-hidden>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" xmlns="http://www.w3.org/2000/svg">
              <path d="M12 2C6.48 2 2 6.13 2 11.2c0 2.57 1.19 4.86 3.05 6.47L3 22l4.55-1.96A9.43 9.43 0 0012 20.4c5.52 0 10-4.13 10-9.2S17.52 2 12 2zm.55 12.45l-2.2-2.33-4.3 2.33 4.77-5.07 2.2 2.33 4.3-2.33-4.77 5.07z" />
            </svg>
          </span>
          {t('play.shareMessenger')}
        </a>
        <a
          className="invite-share-btn invite-share-btn--whatsapp"
          href={`https://wa.me/?text=${encodeURIComponent(shareText)}`}
          target="_blank"
          rel="noreferrer"
        >
          <span className="invite-share-btn__icon" aria-hidden>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" xmlns="http://www.w3.org/2000/svg">
              <path d="M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.123 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.435 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413z" />
            </svg>
          </span>
          {t('play.shareWhatsapp')}
        </a>
      </div>
      <div className="qr-box mb-0">
        <QRCodeSVG value={shareLink} size={180} includeMargin />
      </div>
    </>
  );
}

function leaderboardTop(players) {
  return [...players].sort((a, b) => b.score - a.score);
}

function normalizeSessionId(id) {
  return (id || '').trim().toUpperCase();
}

function isActiveSessionStatus(status) {
  const normalized = normalizeSessionStatusValue(status);
  return normalized === 'STARTED' || normalized === 'RUNNING';
}

/** Statut de session (API / WS) : chaîne, enum JSON, etc. */
function normalizeSessionStatusValue(status) {
  if (status == null) return null;
  if (typeof status === 'string') return status.trim().toUpperCase();
  if (typeof status === 'object' && status != null && status.name != null) {
    return String(status.name).trim().toUpperCase();
  }
  return String(status).trim().toUpperCase();
}

function normalizeLobbyLanguage(lang) {
  if (lang == null) return 'FRENCH';
  if (typeof lang === 'string') return lang.trim().toUpperCase();
  if (typeof lang === 'object' && lang != null && lang.name != null) {
    return String(lang.name).trim().toUpperCase();
  }
  return 'FRENCH';
}

export default function PlayPage() {
  const { sessionId: sessionIdFromRoute } = useParams();
  const sessionId = normalizeSessionId(sessionIdFromRoute);
  const navigate = useNavigate();
  const { t, language: uiLanguage } = useUiLanguage();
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
  const [showBankReportPopup, setShowBankReportPopup] = useState(false);
  const [bankReportEmail, setBankReportEmail] = useState('');
  const [bankReportText, setBankReportText] = useState('');
  const [bankReportError, setBankReportError] = useState('');
  const [bankReportLoading, setBankReportLoading] = useState(false);
  const claimSuccessTimeoutRef = useRef(null);
  const timerRef = useRef(null);
  const timerDeadlineRef = useRef(0);
  const questionStartRef = useRef(0);
  const clientRef = useRef(null);
  const previousRanksRef = useRef(new Map());
  const [questionTotalTime, setQuestionTotalTime] = useState(0);
  const [prefsSaving, setPrefsSaving] = useState(false);
  const [prefsError, setPrefsError] = useState('');
  const [timerSlider, setTimerSlider] = useState(10);
  const [lobbyInviteExpanded, setLobbyInviteExpanded] = useState(true);
  const [showAdvancedPrefs, setShowAdvancedPrefs] = useState(false);
  const [startingGame, setStartingGame] = useState(false);
  const [wsReady, setWsReady] = useState(false);
  const [malekGptOpen, setMalekGptOpen] = useState(false);

  const isHost = !!player?.host;

  function applyQuestionStarted(incoming) {
    if (!incoming?.question) return false;
    setEvent((prev) => {
      const base = prev && typeof prev === 'object' ? prev : {};
      return { ...base, ...incoming, type: 'QUESTION_STARTED' };
    });
    setStartingGame(false);
    setLastQuestion(incoming.question);
    setSelected(null);
    setClaimSuccess('');
    setTimeLeft(incoming.question.timerSeconds);
    setQuestionTotalTime(incoming.question.timerSeconds);
    timerDeadlineRef.current = Date.now() + incoming.question.timerSeconds * 1000;
    questionStartRef.current = Date.now();
    return true;
  }

  async function syncPlayStateFromLobby() {
    try {
      const data = await getSessionLobby(sessionId);
      const status = normalizeSessionStatusValue(data.status);
      if (data.currentQuestion && (status === 'STARTED' || status === 'RUNNING')) {
        applyQuestionStarted({
          type: 'QUESTION_STARTED',
          sessionId: data.sessionId,
          status: data.status,
          lockChoiceAfterTimerEnds: data.lockChoiceAfterTimerEnds,
          useSpeedScoring: data.useSpeedScoring,
          question: data.currentQuestion,
          leaderboard: data.leaderboard,
          serverTime: data.serverTime,
        });
      }
    } catch {
      /* lobby peut être indisponible brièvement */
    }
  }

  useLayoutEffect(() => {
    setSessionReady(false);
    const stored = readQuizPlayer();
    const storedId = normalizeSessionId(stored.sessionId);
    if (!stored.sessionId || storedId !== sessionId) {
      clearQuizPlayer();
      navigate(`/join/${sessionId}`, { replace: true });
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
      setEvent((prev) => {
        const t = incoming.type;
        if (t === 'QUESTION_STARTED' || t === 'QUESTION_REVEAL' || t === 'GAME_FINISHED') {
          return incoming;
        }
        if (t === 'LOBBY_UPDATED') {
          const base = prev && typeof prev === 'object' ? prev : {};
          return {
            ...base,
            ...incoming,
            status: incoming.status ?? base.status,
            lockChoiceAfterTimerEnds:
              incoming.lockChoiceAfterTimerEnds ?? base.lockChoiceAfterTimerEnds,
            useSpeedScoring: incoming.useSpeedScoring ?? base.useSpeedScoring,
            timerSeconds: incoming.timerSeconds ?? base.timerSeconds,
            questionCount: incoming.questionCount ?? base.questionCount,
            language: incoming.language ?? base.language,
            leaderboard: incoming.leaderboard ?? base.leaderboard,
          };
        }
        return { ...(prev && typeof prev === 'object' ? prev : {}), ...incoming };
      });
      if (incoming.type === 'QUESTION_STARTED' && incoming.question) {
        applyQuestionStarted(incoming);
      }
      if (incoming.type === 'QUESTION_REVEAL' && incoming.question) {
        setLastQuestion(incoming.question);
        setTimeLeft(0);
      }
      if (incoming.type === 'GAME_FINISHED') {
        setShowFinalPopup(true);
      }
    }, {
      onReady: () => {
        setWsReady(true);
        syncPlayStateFromLobby();
      },
    });
    clientRef.current = client;
    return () => {
      setWsReady(false);
      if (timerRef.current) clearInterval(timerRef.current);
      if (claimSuccessTimeoutRef.current) clearTimeout(claimSuccessTimeoutRef.current);
      client.deactivate();
    };
  }, [sessionId, sessionReady]);

  useEffect(() => {
    if (!sessionReady) {
      return undefined;
    }
    let cancelled = false;
    getSessionLobby(sessionId)
      .then((data) => {
        if (cancelled) return;
        setEvent({
          type: 'LOBBY_UPDATED',
          sessionId: data.sessionId,
          status: data.status,
          lockChoiceAfterTimerEnds: data.lockChoiceAfterTimerEnds,
          useSpeedScoring: data.useSpeedScoring,
          timerSeconds: data.timerSeconds,
          questionCount: data.questionCount,
          language: data.language,
          leaderboard: data.leaderboard,
          serverTime: data.serverTime,
        });
        const status = normalizeSessionStatusValue(data.status);
        if (data.currentQuestion && (status === 'STARTED' || status === 'RUNNING')) {
          applyQuestionStarted({
            type: 'QUESTION_STARTED',
            sessionId: data.sessionId,
            status: data.status,
            lockChoiceAfterTimerEnds: data.lockChoiceAfterTimerEnds,
            useSpeedScoring: data.useSpeedScoring,
            question: data.currentQuestion,
            leaderboard: data.leaderboard,
            serverTime: data.serverTime,
          });
        }
      })
      .catch(() => {
        /* le WebSocket peut fournir l’état ensuite */
      });
    return () => {
      cancelled = true;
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

  useEffect(() => {
    if (event?.timerSeconds != null && Number.isFinite(event.timerSeconds)) {
      setTimerSlider(snapQuestionTimerSeconds(event.timerSeconds));
    }
  }, [event?.timerSeconds]);

  useEffect(() => {
    if (!startingGame) return undefined;
    const poll = setInterval(() => {
      syncPlayStateFromLobby();
    }, 800);
    const stop = setTimeout(() => setStartingGame(false), 180000);
    return () => {
      clearInterval(poll);
      clearTimeout(stop);
    };
  }, [startingGame, sessionId]);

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

  const sessionStatusUpper = normalizeSessionStatusValue(event?.status);
  const inLobbyWaiting =
    sessionStatusUpper === 'WAITING'
    || (event?.type === 'LOBBY_UPDATED' && sessionStatusUpper == null);
  const showNarratorPrefsPanel = isHost && sessionReady && (event === null || inLobbyWaiting);
  const canEditSessionPrefs = Boolean(event) && showNarratorPrefsPanel;

  if (!sessionReady || !player?.playerId) {
    return (
      <div className="container py-3 py-md-4">
        <div className="alert alert-info mb-0">{t('play.loadingSession')}</div>
      </div>
    );
  }

  function send(dest, body) {
    const c = clientRef.current;
    if (!c) return;
    c.publish(dest, body);
  }

  function nextQuestion() {
    const gameStarted =
      isActiveSessionStatus(event?.status)
      || event?.type === 'QUESTION_STARTED'
      || event?.type === 'QUESTION_REVEAL';
    if (isHost && !gameStarted) {
      setStartingGame(true);
    }
    send('/app/session.next', { sessionId, hostId: player.playerId });
  }

  function reveal() {
    send('/app/session.reveal', { sessionId, hostId: player.playerId });
  }

  function removePlayer(targetPlayerId, targetName) {
    if (!isHost || !targetPlayerId || targetPlayerId === player.playerId) return;
    const ok = window.confirm(t('play.removePlayerConfirm', { name: targetName }));
    if (!ok) return;
    send('/app/session.remove-player', {
      sessionId,
      hostId: player.playerId,
      playerId: targetPlayerId,
    });
  }

  async function pushSessionPrefs(partial) {
    setPrefsError('');
    setPrefsSaving(true);
    try {
      await updateSessionPreferences(sessionId, {
        hostId: player.playerId,
        ...partial,
      });
    } catch (e) {
      setPrefsError(extractApiError(e, t('play.prefsUpdateError')));
    } finally {
      setPrefsSaving(false);
    }
  }

  function answer(choice) {
    if (!event?.question || event?.type !== 'QUESTION_STARTED') return;
    const lockAfterTimer = event?.lockChoiceAfterTimerEnds ?? true;
    if (lockAfterTimer && timeLeft <= 0) return;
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
  const started =
    isActiveSessionStatus(event?.status)
    || event?.type === 'QUESTION_STARTED'
    || event?.type === 'QUESTION_REVEAL';
  const timerEnded = timeLeft <= 0;
  const lockChoiceAfterTimerEnds = event?.lockChoiceAfterTimerEnds ?? true;
  const answersLockedByChrono = !revealType && lockChoiceAfterTimerEnds && timerEnded;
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
    const shortLevels = {
      CHILD: 'CHILD',
      ADULT: 'ADULT',
      MUSLIM_PRO: 'MUSLIM_PRO',
      MUSLIM_PRO_MAX: 'MUSLIM_PRO_MAX',
      MUSLIM_PRO_MAX_PLUS: 'MUSLIM_PRO_MAX_PLUS',
    };
    const levelKey = shortLevels[level] ? level : 'default';
    const levelLabel = t(`home.levels.short.${levelKey}`);
    if (rank === 1) return t('play.reward.rank1', { levelLabel });
    if (rank === 2) return t('play.reward.rank2', { levelLabel });
    if (rank === 3) return t('play.reward.rank3', { levelLabel });
    return t('play.reward.other');
  }

  async function nativeShare() {
    try {
      if (navigator.share) {
        await navigator.share({
          title: t('play.shareTitle'),
          text: t('play.shareNativeText', { id: sessionId }),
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
      setClaimError(t('play.alerts.claimAfterReveal'));
      return;
    }
    const msg = claimMessage.trim();
    if (!msg) {
      setClaimError(t('play.alerts.claimMessageRequired'));
      return;
    }
    if (msg.length > 160) {
      setClaimError(t('play.alerts.claimMaxLength'));
      return;
    }
    setClaimError('');
    setClaimSuccess('');
    setClaimLoading(true);
    try {
      const selectedIndex = myResult?.selectedChoice ?? selected;
      const userSelectedAnswer = selectedIndex == null
        ? t('common.noAnswer')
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
        playerName: player.name || t('common.guest'),
        questionId: activeQuestion.id,
        questionText: activeQuestion.question,
        userSelectedAnswer,
        siteCorrectAnswer,
        otherChoices,
        message: msg,
      });
      setShowClaimPopup(false);
      setClaimMessage('');
      setClaimSuccess(t('play.alerts.claimSuccess'));
      if (claimSuccessTimeoutRef.current) clearTimeout(claimSuccessTimeoutRef.current);
      claimSuccessTimeoutRef.current = setTimeout(() => {
        setClaimSuccess('');
      }, 4000);
    } catch (e) {
      setClaimError(extractApiError(e, t('play.alerts.claimSendError')));
    } finally {
      setClaimLoading(false);
    }
  }

  async function sendBankReport() {
    const bid = activeQuestion?.bankQuestionId;
    if (bid == null) {
      setBankReportError(t('play.alerts.bankNoId'));
      return;
    }
    const email = bankReportEmail.trim();
    const text = bankReportText.trim();
    if (!email) {
      setBankReportError(t('play.alerts.bankEmailRequired'));
      return;
    }
    if (!text) {
      setBankReportError(t('play.alerts.bankDescriptionRequired'));
      return;
    }
    if (text.length > 4000) {
      setBankReportError(t('play.alerts.bankMessageTooLong'));
      return;
    }
    setBankReportError('');
    setBankReportLoading(true);
    try {
      await submitQuestionReport(bid, {
        questionId: bid,
        reporterEmail: email,
        reportText: text,
      });
      setShowBankReportPopup(false);
      setBankReportText('');
      setClaimSuccess(t('play.alerts.bankReportSuccess'));
      if (claimSuccessTimeoutRef.current) clearTimeout(claimSuccessTimeoutRef.current);
      claimSuccessTimeoutRef.current = setTimeout(() => setClaimSuccess(''), 4000);
    } catch (e) {
      setBankReportError(extractApiError(e, t('play.alerts.bankSendError')));
    } finally {
      setBankReportLoading(false);
    }
  }

  return (
    <>
    <div className={`container py-3 py-md-4 ${halfTimeReached ? 'danger-side-flash' : ''}`}>
      <div className="d-flex justify-content-between align-items-center mb-3">
        <div>
          <h2 className="h5 mb-0">{t('play.sessionTitle', { id: sessionId })}</h2>
          <small className="text-muted">{isHost ? t('play.roleHost') : t('play.roleParticipant')}</small>
        </div>
        <div className="d-flex gap-2">
          {isHost && (
            <button className="btn btn-outline-dark btn-sm" onClick={() => setShowInvitePopup(true)}>
              {t('play.invite')}
            </button>
          )}
          <Link to="/" className="btn btn-outline-secondary btn-sm">{t('common.home')}</Link>
        </div>
      </div>

      <div className="card quiz-card mb-3 p-3">
        <h3 className="h6">{t('play.lobbyLeaderboard')}</h3>
        {rivalGap !== null && (
          <div className="challenge-banner mb-2">
            {t('play.rivalGapBanner', { gap: rivalGap })}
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
                <span className="fw-bold">{p.score} {t('play.points')}</span>
              </div>
              {isHost && p.id !== player.playerId && (
                <button
                  className="btn btn-outline-danger btn-sm"
                  onClick={() => removePlayer(p.id, p.name)}
                >
                  {t('play.removePlayer')}
                </button>
              )}
            </li>
          ))}
        </ol>
      </div>

      {showNarratorPrefsPanel && (
        <div className="card quiz-card mb-3 p-3 session-prefs-lobby border border-2 border-warning">
          <div className="d-flex align-items-baseline flex-wrap gap-1 mb-3">
            <h3 className="h6 mb-0">{t('play.prefsTitle')}</h3>
            <SessionPrefHint text={t('play.hints.intro')} />
          </div>
          {!event && (
            <p className="small text-muted mb-2">{t('play.loadingLobby')}</p>
          )}
          <div className="session-invite-collapsible mb-4">
            <button
              type="button"
              className="session-invite-collapsible__toggle w-100 text-start"
              aria-expanded={lobbyInviteExpanded}
              aria-controls="lobby-invite-panel"
              id="lobby-invite-toggle"
              onClick={() => setLobbyInviteExpanded((v) => !v)}
            >
              <span className="session-invite-collapsible__title">{t('play.inviteParticipants')}</span>
              <span className="session-invite-collapsible__hint">
                {lobbyInviteExpanded ? t('play.inviteToggleHide') : t('play.inviteToggleShow')}
              </span>
            </button>
            {lobbyInviteExpanded && (
              <div
                id="lobby-invite-panel"
                className="invite-popup-card session-invite-inline-copy session-invite-collapsible__body"
                role="region"
                aria-labelledby="lobby-invite-toggle"
              >
                <SessionInviteContent shareLink={shareLink} onShareLink={nativeShare} omitTitle />
              </div>
            )}
          </div>
          <div className="d-flex align-items-baseline flex-wrap gap-1 mb-2">
            <span className="fw-semibold small">{t('play.questionCountLabel')}</span>
            <SessionPrefHint text={t('play.hints.questions')} />
          </div>
          <div className="session-timer-choices mb-4">
            <div className="row g-2" role="group" aria-label={t('play.questionCountAria')}>
              {LOBBY_QUESTION_COUNTS.map((n) => (
                <div key={n} className="col-4">
                  <button
                    type="button"
                    className={`btn w-100 session-timer-choice-btn ${(event?.questionCount ?? 10) === n ? 'btn-dark' : 'btn-outline-dark'}`}
                    disabled={prefsSaving || !canEditSessionPrefs}
                    onClick={() => {
                      const server = event?.questionCount ?? 10;
                      if (n !== server && canEditSessionPrefs) {
                        pushSessionPrefs({ questionCount: n });
                      }
                    }}
                  >
                    {n}
                  </button>
                </div>
              ))}
              <div className="col-4">
                <button
                  type="button"
                  className="btn w-100 session-timer-choice-btn btn-outline-secondary"
                  disabled
                  title={t('play.questionCount50Title')}
                  aria-label={t('play.questionCount50Soon')}
                >
                  50
                </button>
              </div>
            </div>
          </div>
          <div className="d-flex align-items-baseline flex-wrap gap-1 mb-2">
            <span className="fw-semibold small">{t('play.timerLabel')}</span>
            <SessionPrefHint text={t('play.hints.timer')} />
          </div>
          <div className="session-timer-choices mb-4">
            <div className="row g-2" role="group" aria-label={t('play.timerAria')}>
              {QUESTION_TIMER_CHOICES.map((sec) => (
                <div key={sec} className="col-6 col-md-3">
                  <button
                    type="button"
                    className={`btn w-100 session-timer-choice-btn ${timerSlider === sec ? 'btn-dark' : 'btn-outline-dark'}`}
                    disabled={prefsSaving || !canEditSessionPrefs}
                    onClick={() => {
                      setTimerSlider(sec);
                      const server = event?.timerSeconds;
                      if (server !== sec && canEditSessionPrefs) {
                        pushSessionPrefs({ timerSeconds: sec });
                      }
                    }}
                  >
                    {sec}s
                  </button>
                </div>
              ))}
            </div>
          </div>
          <div className="session-prefs-advanced-toggle-wrap mb-3">
            <button
              type="button"
              className="btn btn-link session-prefs-advanced-toggle px-0"
              aria-expanded={showAdvancedPrefs}
              onClick={() => setShowAdvancedPrefs((v) => !v)}
            >
              {showAdvancedPrefs ? t('play.lessPrefs') : t('play.morePrefs')}
            </button>
          </div>
          {showAdvancedPrefs && (
            <>
          <div className="d-flex align-items-baseline flex-wrap gap-1 mb-2">
            <span className="fw-semibold small">{t('play.lockLabel')}</span>
            <SessionPrefHint text={t('play.hints.lock')} />
          </div>
          <div className="d-grid gap-2 mb-4">
            <button
              type="button"
              className={`btn ${(event?.lockChoiceAfterTimerEnds ?? true) ? 'btn-dark' : 'btn-outline-dark'}`}
              disabled={prefsSaving || !canEditSessionPrefs}
              onClick={() => pushSessionPrefs({ lockChoiceAfterTimerEnds: true })}
            >
              {t('play.lockBlockAtEnd')}
            </button>
            <button
              type="button"
              className={`btn ${!(event?.lockChoiceAfterTimerEnds ?? true) ? 'btn-dark' : 'btn-outline-dark'}`}
              disabled={prefsSaving || !canEditSessionPrefs}
              onClick={() => pushSessionPrefs({ lockChoiceAfterTimerEnds: false })}
            >
              {t('play.lockUntilReveal')}
            </button>
          </div>

          <div className="d-flex align-items-baseline flex-wrap gap-1 mb-2">
            <span className="fw-semibold small">{t('play.scoringLabel')}</span>
            <SessionPrefHint text={t('play.hints.scoring')} />
          </div>
          <div className="d-grid gap-2">
            <button
              type="button"
              className={`btn ${!(event?.useSpeedScoring ?? false) ? 'btn-dark' : 'btn-outline-dark'}`}
              disabled={prefsSaving || !canEditSessionPrefs}
              onClick={() => pushSessionPrefs({ useSpeedScoring: false })}
            >
              {t('play.scoringFixed')}
            </button>
            <button
              type="button"
              className={`btn ${(event?.useSpeedScoring ?? false) ? 'btn-dark' : 'btn-outline-dark'}`}
              disabled={prefsSaving || !canEditSessionPrefs}
              onClick={() => pushSessionPrefs({ useSpeedScoring: true })}
            >
              {t('play.scoringSpeed')}
            </button>
          </div>
            </>
          )}
          {prefsSaving && <div className="small text-muted mt-2">{t('play.prefsSaving')}</div>}
          {prefsError && <div className="alert alert-danger py-2 mt-2 mb-0 small">{prefsError}</div>}
        </div>
      )}

      {isHost && showInvitePopup && (
        <div className="invite-popup-overlay" role="dialog" aria-modal="true" aria-label={t('play.inviteParticipants')}>
          <div className="invite-popup-card">
            <SessionInviteContent shareLink={shareLink} onShareLink={nativeShare} />
            <button type="button" className="btn btn-outline-dark w-100 mt-3" onClick={() => setShowInvitePopup(false)}>
              {t('common.close')}
            </button>
          </div>
        </div>
      )}

      {activeQuestion && (
        <div className="card quiz-card p-3 p-md-4 mb-3">
          <div className="d-flex justify-content-between align-items-center mb-2">
            <span className="badge text-bg-dark">{t('play.questionBadge', { index: activeQuestion.index, total: activeQuestion.total })}</span>
            <span className="timer">{timeLeft}s</span>
          </div>
          <h3 className="h5 mb-3">{activeQuestion.question}</h3>
          {answersLockedByChrono && (
            <div className="alert alert-secondary py-2 small mb-2 mb-md-3" role="status">
              {t('play.answersLocked')}
            </div>
          )}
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
                  disabled={revealType || answersLockedByChrono}
                >
                  {String.fromCharCode(65 + i)}. {c}
                </button>
              );
            })}
          </div>
          {revealType && (
            <div className="mt-3 p-3 border rounded bg-light">
              <div className="fw-bold mb-2">
                {t('play.correctAnswerLabel', {
                  letter: String.fromCharCode(65 + event.correctAnswer),
                  text: activeQuestion.choices[event.correctAnswer],
                })}
              </div>
              {myResult ? (
                <div className={`fw-semibold ${myResult.correct ? 'text-success' : 'text-danger'}`}>
                  {myResult.correct ? t('play.yourAnswerCorrect') : t('play.yourAnswerWrong')}
                  {myResult.pointsAwarded > 0 ? ` (+${myResult.pointsAwarded} ${t('play.points')})` : ''}
                </div>
              ) : selected !== null ? (
                <div className={`fw-semibold ${localChoiceIsCorrect ? 'text-success' : 'text-danger'}`}>
                  {localChoiceIsCorrect ? t('play.yourAnswerCorrect') : t('play.yourAnswerWrong')}
                </div>
              ) : showTimedOut ? (
                <div className="text-danger fw-semibold">{t('play.timedOut')}</div>
              ) : (
                <div className="text-muted fw-semibold">{t('play.resultPending')}</div>
              )}
              {(SHOW_CLAIM_ANSWER_BUTTON || activeQuestion.bankQuestionId != null) && (
                <div className="mt-3 d-flex flex-wrap gap-2">
                  {SHOW_CLAIM_ANSWER_BUTTON && (
                    <button className="btn btn-outline-danger btn-sm" onClick={() => setShowClaimPopup(true)}>
                      {t('play.reportAnswer')}
                    </button>
                  )}
                  {activeQuestion.bankQuestionId != null && (
                    <button
                      type="button"
                      className="btn btn-outline-secondary btn-sm"
                      onClick={() => {
                        setBankReportError('');
                        setShowBankReportPopup(true);
                      }}
                    >
                      {t('play.reportQuestionBank', { id: activeQuestion.bankQuestionId })}
                    </button>
                  )}
                </div>
              )}
              {claimSuccess && <div className="alert alert-success py-2 mt-2 mb-0">{claimSuccess}</div>}
            </div>
          )}
        </div>
      )}

      {showBankReportPopup && (
        <div className="claim-popup-overlay" role="dialog" aria-modal="true" aria-label={t('play.bankReportTitle')}>
          <div className="claim-popup-card">
            <h3 className="h6 mb-2">{t('play.bankReportTitle')}</h3>
            <label className="form-label small">{t('common.email')}</label>
            <input
              type="email"
              className="form-control form-control-sm mb-2"
              value={bankReportEmail}
              onChange={(e) => setBankReportEmail(e.target.value)}
              placeholder={t('play.bankReportEmailPlaceholder')}
              autoComplete="email"
            />
            <label className="form-label small">{t('play.bankReportDescriptionLabel')}</label>
            <textarea
              className="form-control form-control-sm"
              rows={4}
              maxLength={4000}
              value={bankReportText}
              onChange={(e) => setBankReportText(e.target.value)}
              placeholder={t('play.bankReportDescriptionPlaceholder')}
            />
            <div className="small text-muted mt-1">{bankReportText.length}/4000</div>
            {bankReportError && <div className="alert alert-danger py-2 mt-2 mb-0 small">{bankReportError}</div>}
            <div className="d-flex gap-2 mt-3">
              <button
                type="button"
                className="btn btn-outline-dark flex-fill"
                onClick={() => setShowBankReportPopup(false)}
                disabled={bankReportLoading}
              >
                {t('common.cancel')}
              </button>
              <button type="button" className="btn btn-dark flex-fill" onClick={sendBankReport} disabled={bankReportLoading}>
                {bankReportLoading ? t('common.sending') : t('common.send')}
              </button>
            </div>
          </div>
        </div>
      )}

      {showClaimPopup && (
        <div className="claim-popup-overlay" role="dialog" aria-modal="true" aria-label={t('play.claimTitle')}>
          <div className="claim-popup-card">
            <h3 className="h6 mb-2">{t('play.claimTitle')}</h3>
            <div className="small text-muted mb-2">
              {t('play.claimNote')}
            </div>
            <textarea
              className="form-control"
              rows={2}
              maxLength={160}
              placeholder={t('play.claimPlaceholder')}
              value={claimMessage}
              onChange={(e) => setClaimMessage(e.target.value)}
            />
            <div className="small text-muted mt-1">{claimMessage.length}/160</div>
            {claimError && <div className="alert alert-danger py-2 mt-2 mb-0">{claimError}</div>}
            <div className="d-flex gap-2 mt-3">
              <button className="btn btn-outline-dark flex-fill" onClick={() => setShowClaimPopup(false)} disabled={claimLoading}>
                {t('common.cancel')}
              </button>
              <button className="btn btn-dark flex-fill" onClick={sendClaim} disabled={claimLoading}>
                {t('common.send')}
              </button>
            </div>
          </div>
        </div>
      )}

      {isHost && (
        <div className="d-grid gap-2 mb-3">
          {!started && (
            <button className="btn btn-dark big-btn" onClick={nextQuestion} disabled={startingGame || !wsReady}>
              {startingGame ? (
                <>
                  <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                  {t('play.generatingQuestions')}
                </>
              ) : (
                t('play.startGame')
              )}
            </button>
          )}
          {started && !revealType && (
            <button
              className="btn btn-warning big-btn"
              onClick={reveal}
              disabled={!timerEnded}
            >
              {t('play.revealAnswer')}
            </button>
          )}
          {started && revealType && (
            <button className="btn btn-dark big-btn" onClick={nextQuestion}>
              {t('play.nextQuestion')}
            </button>
          )}
        </div>
      )}

      {!isHost && !started && (
        <div className="card quiz-card p-3 mb-3">
          <h3 className="h6 mb-2">{t('play.waitingHostTitle')}</h3>
          <p className="mb-2 text-muted">
            {t('play.waitingHostBody')}
          </p>
          <p className="mb-0 small text-muted">
            {t('play.waitingHostMeta', {
              language: langLabel(uiLanguage, normalizeLobbyLanguage(event?.language)),
              seconds: event?.timerSeconds ?? 10,
              count: event?.questionCount ?? 10,
            })}
          </p>
        </div>
      )}

      {event?.type === 'GAME_FINISHED' && showFinalPopup && (
        <div className="final-popup-overlay" role="dialog" aria-modal="true" aria-label={t('play.finalTitle')}>
          <div className="final-popup-card">
            <div className="final-popup-title">{t('play.finalTitle')}</div>
            <div className="final-popup-subtitle">{t('play.finalSubtitle')}</div>
            <div className="final-podium">
              {leaderboard.slice(0, 3).map((p, idx) => (
                <div key={p.id} className={`final-podium-item rank-${idx + 1}`}>
                  <div className="medal">{idx === 0 ? '🥇' : idx === 1 ? '🥈' : '🥉'}</div>
                  <div className="name">{p.name}</div>
                  <div className="score">{p.score} {t('play.points')}</div>
                </div>
              ))}
            </div>
            <div className="final-list">
              <div className="alert alert-warning py-2 mb-2">
                {rewardMessage(myRank, myLevel)}
              </div>
              <div className="small text-muted mb-2">{t('play.finalFullRanking')}</div>
              <ol className="mb-0">
                {leaderboard.map((p) => (
                  <li key={`all-${p.id}`}>
                    {p.name} - {p.score} {t('play.points')}
                  </li>
                ))}
              </ol>
            </div>
            <div className="d-flex gap-2 mt-3">
              <button className="btn btn-outline-dark flex-fill" onClick={() => setShowFinalPopup(false)}>
                {t('common.close')}
              </button>
              <Link to="/" className="btn btn-dark flex-fill">
                {t('common.backHome')}
              </Link>
            </div>
          </div>
        </div>
      )}
    </div>
    <MalekGptChat open={malekGptOpen} onOpenChange={setMalekGptOpen} />
    </>
  );
}
