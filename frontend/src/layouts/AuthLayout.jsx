import uaSeal from '../assets/ua-seal-placeholder.svg';

export default function AuthLayout({ title, subtitle, children }) {
  return (
    <div className="auth-page">
      <div className="auth-card">
        <header className="auth-header">
          <img src={uaSeal} alt="University of the Assumption Seal Placeholder" />
          <div>
            <h1>University of the Assumption</h1>
            <p>UA E-ParentConsent System</p>
          </div>
        </header>
        <main className="auth-body">
          <h2 className="auth-title">{title}</h2>
          {subtitle && <p className="auth-subtitle">{subtitle}</p>}
          {children}
        </main>
      </div>
    </div>
  );
}
