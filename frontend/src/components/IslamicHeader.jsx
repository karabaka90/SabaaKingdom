import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import {
  APP_AUTH_JWT_KEY,
  APP_AUTH_USER_KEY,
  APP_WELCOME_FLASH_KEY,
  getStoredAppUser,
  logoutApp,
} from '../api.js';
import { clearQuizPlayer, hasActiveQuizSession } from '../quizSession.js';
import { useUiLanguage } from '../i18n/index.js';

const BALKISS_ACADEMY_MENU_ENABLED = false;

function IconStage({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4 18h16M7 18V11a5 5 0 0110 0v7"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M12 4v3M9.5 6.5L12 4l2.5 2.5"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="12" cy="9" r="1.25" fill="currentColor" />
    </svg>
  );
}

function IconBook({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M5 4.5A2.5 2.5 0 017.5 2H18v18H7.5A2.5 2.5 0 005 17.5v-13zM7.5 4H16v14H7.5a.5.5 0 00-.5.5v12a.5.5 0 01.5.5H18"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function IconTassbi7({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="4.5" r="1.7" stroke="currentColor" strokeWidth="1.5" />
      <circle cx="18.2" cy="8.4" r="1.7" stroke="currentColor" strokeWidth="1.5" />
      <circle cx="18.2" cy="15.6" r="1.7" stroke="currentColor" strokeWidth="1.5" />
      <circle cx="12" cy="19.5" r="1.7" stroke="currentColor" strokeWidth="1.5" />
      <circle cx="5.8" cy="15.6" r="1.7" stroke="currentColor" strokeWidth="1.5" />
      <circle cx="5.8" cy="8.4" r="1.7" stroke="currentColor" strokeWidth="1.5" />
    </svg>
  );
}

function IconSchool({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M12 3L2 9l10 6 10-6-10-6zM4 10.5V17l8 4.5 8-4.5v-6.5"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinejoin="round"
      />
      <path d="M12 12v9.5" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" />
    </svg>
  );
}

function IconHome({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4 10.5L12 4l8 6.5V20a1 1 0 01-1 1h-5v-6H10v6H5a1 1 0 01-1-1v-9.5z"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function IconPen({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M12 20h9M16.5 3.5a2.12 2.12 0 013 3L8 18l-4 1 1-4L16.5 3.5z"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function IconUser({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="8" r="3.5" stroke="currentColor" strokeWidth="1.75" />
      <path
        d="M6 20v-1a4 4 0 014-4h4a4 4 0 014 4v1"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
      />
    </svg>
  );
}

function IconLogout({ className }) {
  return (
    <svg className={className} width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M10 17H6a2 2 0 01-2-2V9a2 2 0 012-2h4M14 15l4-3-4-3M18 12H9"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function greetingLine(user, t) {
  if (!user) return t('header.greetingDefault');
  if (user.userType === 'SCHOOL') {
    const n = String(user.schoolName || user.displayName || '').trim();
    return n ? t('header.greetingSchool', { name: n }) : t('header.greetingDefault');
  }
  const n = String(user.displayName || '').trim();
  return n ? t('header.greetingUser', { name: n }) : t('header.greetingDefault');
}

export default function IslamicHeader() {
  const navigate = useNavigate();
  const location = useLocation();
  const { t, language, setLanguage, languageOptions } = useUiLanguage();
  const [menuOpen, setMenuOpen] = useState(false);
  const [leaveConfirmOpen, setLeaveConfirmOpen] = useState(false);
  const [jwt, setJwt] = useState(() => localStorage.getItem(APP_AUTH_JWT_KEY));
  const [appUser, setAppUser] = useState(() => getStoredAppUser());
  const [welcomeFlash, setWelcomeFlash] = useState(false);
  const triggerRef = useRef(null);
  const panelRef = useRef(null);

  const isLoggedIn = Boolean(jwt);

  function syncAuthFromStorage() {
    const j = localStorage.getItem(APP_AUTH_JWT_KEY);
    setJwt(j);
    setAppUser(j ? getStoredAppUser() : null);
  }

  useEffect(() => {
    function onLogin() {
      syncAuthFromStorage();
      try {
        if (sessionStorage.getItem(APP_WELCOME_FLASH_KEY)) {
          setWelcomeFlash(true);
          sessionStorage.removeItem(APP_WELCOME_FLASH_KEY);
        }
      } catch {
        /* ignore */
      }
    }
    function onLogout() {
      setWelcomeFlash(false);
      setJwt(null);
      setAppUser(null);
    }
    function onStorage(e) {
      if (e.key === APP_AUTH_JWT_KEY || e.key === APP_AUTH_USER_KEY) {
        syncAuthFromStorage();
      }
    }
    window.addEventListener('sabaa-app-login', onLogin);
    window.addEventListener('sabaa-app-logout', onLogout);
    window.addEventListener('storage', onStorage);
    return () => {
      window.removeEventListener('sabaa-app-login', onLogin);
      window.removeEventListener('sabaa-app-logout', onLogout);
      window.removeEventListener('storage', onStorage);
    };
  }, []);

  useEffect(() => {
    if (!welcomeFlash) return undefined;
    const t = setTimeout(() => setWelcomeFlash(false), 8000);
    return () => clearTimeout(t);
  }, [welcomeFlash]);

  useEffect(() => {
    if (!menuOpen) return undefined;
    function onKey(e) {
      if (e.key === 'Escape') setMenuOpen(false);
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [menuOpen]);

  useEffect(() => {
    if (!menuOpen) return undefined;
    function onPointerDown(e) {
      const t = e.target;
      if (triggerRef.current?.contains(t)) return;
      if (panelRef.current?.contains(t)) return;
      setMenuOpen(false);
    }
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('touchstart', onPointerDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('touchstart', onPointerDown);
    };
  }, [menuOpen]);

  function handleLogout() {
    logoutApp();
    setMenuOpen(false);
  }

  function goHome() {
    setMenuOpen(false);
    setLeaveConfirmOpen(false);
    clearQuizPlayer();
    navigate('/');
  }

  function requestHomeNavigation() {
    if (location.pathname === '/') {
      return;
    }
    if (hasActiveQuizSession()) {
      setLeaveConfirmOpen(true);
      return;
    }
    setMenuOpen(false);
    navigate('/');
  }

  function handleHomeMenuClick(e) {
    if (location.pathname === '/') {
      setMenuOpen(false);
      return;
    }
    if (hasActiveQuizSession()) {
      e.preventDefault();
      setMenuOpen(false);
      setLeaveConfirmOpen(true);
      return;
    }
    setMenuOpen(false);
  }

  useEffect(() => {
    if (!leaveConfirmOpen) return undefined;
    function onKey(e) {
      if (e.key === 'Escape') setLeaveConfirmOpen(false);
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [leaveConfirmOpen]);

  return (
    <header className="container pt-3 pt-md-4">
      <div className="auth-menu-floating">
        <button
          ref={triggerRef}
          type="button"
          className="auth-menu-trigger"
          aria-expanded={menuOpen}
          aria-controls="auth-account-menu"
          aria-haspopup="true"
          aria-label={t('header.navMenuAria')}
          onClick={() => setMenuOpen((v) => !v)}
        >
          <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
            <circle cx="12" cy="5" r="2" />
            <circle cx="12" cy="12" r="2" />
            <circle cx="12" cy="19" r="2" />
          </svg>
        </button>
        {menuOpen && (
          <>
            <div
              className="auth-menu-backdrop"
              aria-hidden="true"
              onClick={() => setMenuOpen(false)}
            />
            <nav
              ref={panelRef}
              id="auth-account-menu"
              className="auth-menu-panel"
              role="menu"
              aria-label={t('header.navAria')}
            >
              <p className="auth-menu-panel__label">{t('header.brand')}</p>
              <label className="auth-menu-lang-label small text-muted mb-1" htmlFor="auth-ui-language">
                {t('common.uiLanguage')}
              </label>
              <select
                id="auth-ui-language"
                className="form-select form-select-sm auth-menu-lang-select mb-2"
                value={language}
                onChange={(e) => setLanguage(e.target.value)}
                data-testid="header-ui-language"
              >
                {languageOptions.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
              {isLoggedIn && (
                <div className="auth-menu-greeting-block">
                  {welcomeFlash && <p className="auth-menu-success">{t('header.loginSuccess')}</p>}
                  <p className="auth-menu-greeting">{greetingLine(appUser, t)}</p>
                </div>
              )}
              <Link
                role="menuitem"
                to="/"
                className="auth-menu-item"
                onClick={handleHomeMenuClick}
              >
                <IconHome className="auth-menu-item__icon" />
                <span className="auth-menu-item__text">{t('common.home')}</span>
              </Link>
              <Link
                role="menuitem"
                to="/yomna"
                className="auth-menu-item auth-menu-item--yomna"
                onClick={() => setMenuOpen(false)}
              >
                <IconStage className="auth-menu-item__icon" />
                <span className="auth-menu-item__text">{t('nav.yomna')}</span>
              </Link>
              <Link
                role="menuitem"
                to="/tassbi7"
                className="auth-menu-item auth-menu-item--yomna"
                onClick={() => setMenuOpen(false)}
                data-testid="menu-tassbi7"
              >
                <IconTassbi7 className="auth-menu-item__icon" />
                <span className="auth-menu-item__text">{t('tassbi7.menu')}</span>
              </Link>
              {BALKISS_ACADEMY_MENU_ENABLED ? (
                <Link
                  role="menuitem"
                  to="/balkiss-academy"
                  className="auth-menu-item auth-menu-item--academy"
                  onClick={() => setMenuOpen(false)}
                >
                  <IconSchool className="auth-menu-item__icon" />
                  <span className="auth-menu-item__text">{t('nav.academy')}</span>
                </Link>
              ) : null}
              {isLoggedIn ? (
                <Link
                  role="menuitem"
                  to="/profil"
                  className="auth-menu-item"
                  onClick={() => setMenuOpen(false)}
                >
                  <IconUser className="auth-menu-item__icon" />
                  <span className="auth-menu-item__text">{t('common.profile')}</span>
                </Link>
              ) : (
                <Link
                  role="menuitem"
                  to="/inscription"
                  className="auth-menu-item"
                  onClick={() => setMenuOpen(false)}
                >
                  <IconPen className="auth-menu-item__icon" />
                  <span className="auth-menu-item__text">{t('common.register')}</span>
                </Link>
              )}
              {isLoggedIn ? (
                <button
                  type="button"
                  role="menuitem"
                  className="auth-menu-item auth-menu-item--button"
                  onClick={handleLogout}
                >
                  <IconLogout className="auth-menu-item__icon" />
                  <span className="auth-menu-item__text">{t('common.logout')}</span>
                </button>
              ) : (
                <Link
                  role="menuitem"
                  to="/connexion"
                  className="auth-menu-item"
                  onClick={() => setMenuOpen(false)}
                >
                  <IconUser className="auth-menu-item__icon" />
                  <span className="auth-menu-item__text">{t('common.login')}</span>
                </Link>
              )}
            </nav>
          </>
        )}
      </div>
      <div className="islamic-header mb-3 mb-md-4">
        <button
          type="button"
          className="islamic-header-home-link"
          onClick={requestHomeNavigation}
          aria-label={t('header.homeLinkAria')}
          data-testid="header-home-link"
        >
          <div className="islamic-pattern">
            <img
              src={`${import.meta.env.BASE_URL}logo-royaume-sabaa-proposition3.png`}
              alt=""
              className="islamic-logo"
              width={200}
              height={200}
              data-testid="home-logo"
            />
          </div>
          <div className="islamic-arch">
            <h1>{t('header.brand')}</h1>
            <p>{t('header.brandSub')}</p>
          </div>
        </button>
      </div>
      {leaveConfirmOpen && (
        <div
          className="claim-popup-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="leave-session-title"
          data-testid="leave-session-dialog"
        >
          <div className="claim-popup-card">
            <h2 id="leave-session-title" className="h5 mb-2">
              {t('header.leaveSessionTitle')}
            </h2>
            <p className="text-muted mb-3">{t('header.leaveSessionBody')}</p>
            <div className="d-flex flex-wrap gap-2 justify-content-end">
              <button
                type="button"
                className="btn btn-outline-secondary"
                onClick={() => setLeaveConfirmOpen(false)}
                data-testid="leave-session-cancel"
              >
                {t('header.leaveSessionStay')}
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={goHome}
                data-testid="leave-session-confirm"
              >
                {t('header.leaveSessionConfirm')}
              </button>
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
