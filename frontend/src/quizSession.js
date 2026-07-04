export const QUIZ_PLAYER_STORAGE_KEY = 'quizPlayer';

export function readQuizPlayer() {
  try {
    return JSON.parse(sessionStorage.getItem(QUIZ_PLAYER_STORAGE_KEY) || '{}');
  } catch {
    return {};
  }
}

export function hasActiveQuizSession() {
  const player = readQuizPlayer();
  return Boolean(player?.sessionId);
}

export function clearQuizPlayer() {
  try {
    sessionStorage.removeItem(QUIZ_PLAYER_STORAGE_KEY);
  } catch {
    /* ignore */
  }
}
