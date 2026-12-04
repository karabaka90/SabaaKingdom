import { useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import {
  canNativeShare,
  copyText,
  inviteUrl,
  messengerLink,
  telegramLink,
  whatsappLink,
} from '../utils/share.js';

/** Partage du lien d'invitation : WhatsApp, Telegram, Messenger, partage natif ou copie. */
export default function ShareGroupButton({ inviteToken, groupName }) {
  const { t } = useUiLanguage();
  const [copied, setCopied] = useState(false);
  if (!inviteToken) return null;

  const url = inviteUrl(inviteToken);
  const message = t('tassbi7.friends.shareMessage', { url });

  async function copy() {
    if (await copyText(url)) {
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  }

  async function nativeShare() {
    try {
      await navigator.share({ title: groupName, text: message, url });
    } catch {
      /* annulé par l'utilisateur */
    }
  }

  return (
    <div className="tx7-invite" data-testid="tassbi7-invite">
      <p className="tx7-invite__title">{t('tassbi7.friends.inviteTitle')}</p>
      <input className="tx7-invite__url" readOnly value={url} onFocus={(e) => e.target.select()} aria-label={url} dir="ltr" />
      <div className="tx7-invite__actions">
        <button type="button" className="tx7-chip-btn" onClick={copy} data-testid="tassbi7-copy-link">
          {copied ? t('tassbi7.friends.copied') : t('tassbi7.friends.copyLink')}
        </button>
        <a className="tx7-chip-btn" href={whatsappLink(message)} target="_blank" rel="noopener noreferrer">
          {t('tassbi7.friends.whatsapp')}
        </a>
        <a className="tx7-chip-btn" href={telegramLink(url, message)} target="_blank" rel="noopener noreferrer">
          {t('tassbi7.friends.telegram')}
        </a>
        <a className="tx7-chip-btn" href={messengerLink(url)} rel="noopener noreferrer">
          {t('tassbi7.friends.messenger')}
        </a>
        {canNativeShare() && (
          <button type="button" className="tx7-chip-btn" onClick={nativeShare}>
            {t('tassbi7.friends.nativeShare')}
          </button>
        )}
      </div>
    </div>
  );
}
