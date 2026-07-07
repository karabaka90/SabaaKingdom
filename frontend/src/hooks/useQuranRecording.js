import { useCallback, useEffect, useRef, useState } from 'react';

const MIME_CANDIDATES = [
  'audio/webm;codecs=opus',
  'audio/webm',
  'audio/ogg;codecs=opus',
  'audio/mp4',
];

function pickMimeType() {
  if (typeof MediaRecorder === 'undefined') return '';
  return MIME_CANDIDATES.find((m) => MediaRecorder.isTypeSupported(m)) || '';
}

export default function useQuranRecording(maxRecordingSeconds = 0) {
  const [status, setStatus] = useState('idle');
  const [error, setError] = useState('');
  const [limitReached, setLimitReached] = useState(false);
  const [audioUrl, setAudioUrl] = useState('');
  const [audioBlob, setAudioBlob] = useState(null);
  const [durationSec, setDurationSec] = useState(0);

  const mediaRecorderRef = useRef(null);
  const streamRef = useRef(null);
  const chunksRef = useRef([]);
  const timerRef = useRef(null);
  const startedAtRef = useRef(0);
  const maxSecondsRef = useRef(maxRecordingSeconds);

  useEffect(() => {
    maxSecondsRef.current = maxRecordingSeconds;
  }, [maxRecordingSeconds]);

  const cleanupStream = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    if (timerRef.current) {
      clearInterval(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const revokeUrl = useCallback(() => {
    if (audioUrl) {
      URL.revokeObjectURL(audioUrl);
    }
  }, [audioUrl]);

  useEffect(() => () => {
    cleanupStream();
    revokeUrl();
  }, [cleanupStream, revokeUrl]);

  const reset = useCallback(() => {
    cleanupStream();
    revokeUrl();
    chunksRef.current = [];
    setAudioBlob(null);
    setAudioUrl('');
    setDurationSec(0);
    setError('');
    setLimitReached(false);
    setStatus('idle');
  }, [cleanupStream, revokeUrl]);

  const stop = useCallback(() => {
    const recorder = mediaRecorderRef.current;
    if (recorder && recorder.state !== 'inactive') {
      recorder.stop();
    }
  }, []);

  const start = useCallback(async () => {
    setError('');
    setLimitReached(false);
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Microphone non supporté par ce navigateur.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      const mimeType = pickMimeType();
      const recorder = mimeType
        ? new MediaRecorder(stream, { mimeType })
        : new MediaRecorder(stream);
      chunksRef.current = [];
      recorder.ondataavailable = (e) => {
        if (e.data?.size > 0) chunksRef.current.push(e.data);
      };
      recorder.onstop = () => {
        const blob = new Blob(chunksRef.current, {
          type: recorder.mimeType || mimeType || 'audio/webm',
        });
        revokeUrl();
        const url = URL.createObjectURL(blob);
        setAudioBlob(blob);
        setAudioUrl(url);
        setDurationSec(Math.max(1, Math.round((Date.now() - startedAtRef.current) / 1000)));
        setStatus('recorded');
        cleanupStream();
      };
      mediaRecorderRef.current = recorder;
      startedAtRef.current = Date.now();
      recorder.start(250);
      setStatus('recording');
      timerRef.current = setInterval(() => {
        const elapsed = Math.round((Date.now() - startedAtRef.current) / 1000);
        setDurationSec(elapsed);
        const max = maxSecondsRef.current;
        if (max > 0 && elapsed >= max) {
          setLimitReached(true);
          stop();
        }
      }, 500);
    } catch (e) {
      cleanupStream();
      setStatus('idle');
      setError(e?.name === 'NotAllowedError'
        ? 'Permission micro refusée. Autorisez le micro dans le navigateur.'
        : 'Impossible d\'accéder au micro.');
    }
  }, [cleanupStream, revokeUrl, stop]);

  return {
    status,
    error,
    limitReached,
    audioUrl,
    audioBlob,
    durationSec,
    start,
    stop,
    reset,
    isRecording: status === 'recording',
    hasRecording: Boolean(audioBlob),
  };
}
