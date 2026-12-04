import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import { useUiLanguage } from '../../i18n/index.js';
import { Tassbi7Provider } from './Tassbi7Context.jsx';
import Tassbi7Logo from './components/Tassbi7Logo.jsx';
import AdhkarPage from './pages/AdhkarPage.jsx';
import FriendsPage from './pages/FriendsPage.jsx';
import JoinGroupPage from './pages/JoinGroupPage.jsx';
import Tassbi7Home from './pages/Tassbi7Home.jsx';
import { IS_STATIC_DEMO } from './utils/demo.js';
import './tassbi7.css';

/** Coque du module : logo, titre, onglets (Tasbih / Adhkar / Amis) et routes imbriquées sous `/tassbi7`. */
export default function Tassbi7Routes() {
  const { t } = useUiLanguage();
  const tabClass = ({ isActive }) => `tx7-tab${isActive ? ' is-active' : ''}`;

  return (
    <Tassbi7Provider>
      <div className="tx7-shell" data-testid="tassbi7-shell">
        <header className="tx7-header">
          <Tassbi7Logo size={44} />
          <div className="tx7-header__text">
            <h1 className="tx7-title">
              {t('tassbi7.brand')} <span lang="ar">{t('tassbi7.brandAr')}</span>
            </h1>
            <p className="tx7-slogan" lang="ar" dir="rtl">
              {t('tassbi7.slogan')}
            </p>
          </div>
        </header>

        <nav className="tx7-tabs" aria-label={t('tassbi7.tabs.aria')}>
          <NavLink to="/tassbi7" end className={tabClass} data-testid="tassbi7-tab-tasbih">
            {t('tassbi7.tabs.tasbih')}
          </NavLink>
          <NavLink to="/tassbi7/adhkar" className={tabClass} data-testid="tassbi7-tab-adhkar">
            {t('tassbi7.tabs.adhkar')}
          </NavLink>
          {!IS_STATIC_DEMO && (
            <NavLink to="/tassbi7/friends" className={tabClass} data-testid="tassbi7-tab-friends">
              {t('tassbi7.tabs.friends')}
            </NavLink>
          )}
        </nav>

        <div className="tx7-body">
          <Routes>
            <Route index element={<Tassbi7Home />} />
            <Route path="adhkar" element={<AdhkarPage />} />
            {!IS_STATIC_DEMO && <Route path="friends" element={<FriendsPage />} />}
            {!IS_STATIC_DEMO && <Route path="g/:inviteToken" element={<JoinGroupPage />} />}
            <Route path="*" element={<Navigate to="/tassbi7" replace />} />
          </Routes>
        </div>
      </div>
    </Tassbi7Provider>
  );
}
