import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import uaSeal from '../assets/ua-seal-placeholder.svg';
import { useAuth } from '../context/AuthContext';
import { getRoleLabel } from '../utils/roleUtils';

export default function DashboardLayout({ title, navItems, activeTab, onSelectTab, children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const handleLogout = async () => {
    setLoggingOut(true);
    await logout();
    navigate('/login', { replace: true });
  };

  const handleNavClick = (key) => {
    onSelectTab(key);
    setSidebarOpen(false);
  };

  return (
    <div className="app-shell">
      <div
        className={`sidebar-backdrop ${sidebarOpen ? 'open' : ''}`}
        onClick={() => setSidebarOpen(false)}
      />

      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <img src={uaSeal} alt="UA Seal Placeholder" />
          <div>
            <div className="sidebar-brand-title">UA E-ParentConsent</div>
            <div className="sidebar-brand-sub">{getRoleLabel(user?.role)}</div>
          </div>
        </div>

        <nav className="sidebar-nav" aria-label="Dashboard navigation">
          {navItems.map((item) => (
            <button
              key={item.key}
              type="button"
              className={`nav-item ${activeTab === item.key ? 'active' : ''}`}
              onClick={() => handleNavClick(item.key)}
            >
              <span>{item.label}</span>
            </button>
          ))}
        </nav>

        <div className="sidebar-footer">
          <button
            type="button"
            className="btn btn-secondary btn-block"
            onClick={handleLogout}
            disabled={loggingOut}
          >
            {loggingOut ? 'Signing out...' : 'Logout'}
          </button>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="mobile-menu-btn"
              onClick={() => setSidebarOpen((prev) => !prev)}
              aria-label="Toggle navigation menu"
            >
              Menu
            </button>
            <h1 className="topbar-title">{title}</h1>
          </div>

          <div className="topbar-user">
            <div className="user-pill">
              <div className="user-pill-name">{user?.fullName}</div>
              <div className="user-pill-role">{user?.email}</div>
            </div>
          </div>
        </header>

        <main className="content-area">{children}</main>
      </div>
    </div>
  );
}
