/** Vibration légère, facultative (appareils compatibles uniquement). */
export function vibrate(pattern = 12) {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(pattern);
    }
  } catch {
    /* ignore */
  }
}

/** Base publique des liens d'invitation (VITE_PUBLIC_BASE_URL en production, ex. https://sabaakingdom.com). */
export function publicBaseUrl() {
  const configured = import.meta.env?.VITE_PUBLIC_BASE_URL;
  if (configured) return String(configured).replace(/\/$/, '');
  return typeof window !== 'undefined' ? window.location.origin : '';
}

export function inviteUrl(token) {
  return `${publicBaseUrl()}/tassbi7/g/${token}`;
}

export function appUrl() {
  return `${publicBaseUrl()}/tassbi7`;
}

/** Copie dans le presse-papiers (API moderne, repli execCommand). */
export async function copyText(text) {
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch {
    /* repli ci-dessous */
  }
  try {
    const el = document.createElement('textarea');
    el.value = text;
    el.setAttribute('readonly', '');
    el.style.position = 'fixed';
    el.style.opacity = '0';
    document.body.appendChild(el);
    el.select();
    const ok = document.execCommand('copy');
    document.body.removeChild(el);
    return ok;
  } catch {
    return false;
  }
}

export function canNativeShare() {
  return typeof navigator !== 'undefined' && typeof navigator.share === 'function';
}

export function whatsappLink(message) {
  return `https://wa.me/?text=${encodeURIComponent(message)}`;
}

export function telegramLink(url, message) {
  return `https://t.me/share/url?url=${encodeURIComponent(url)}&text=${encodeURIComponent(message)}`;
}

/** Ouvre Messenger sur mobile ; sur ordinateur le lien est simplement à copier. */
export function messengerLink(url) {
  return `fb-messenger://share/?link=${encodeURIComponent(url)}`;
}
