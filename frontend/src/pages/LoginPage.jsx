import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import AlertMessage from '../components/AlertMessage';
import { useAuth } from '../context/AuthContext';
import AuthLayout from '../layouts/AuthLayout';
import { extractApiError, getDashboardPathForRole } from '../utils/roleUtils';

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState(location.state?.email || '');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [infoMessage, setInfoMessage] = useState(location.state?.notice || '');
  const [needsVerification, setNeedsVerification] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setInfoMessage('');
    setNeedsVerification(false);

    if (!email.trim() || !password) {
      setError('Please enter your official university email and password.');
      return;
    }

    setLoading(true);
    try {
      const response = await login(email.trim(), password);
      const targetPath = response.dashboardPath || getDashboardPathForRole(response.user?.role);
      navigate(targetPath, { replace: true });
    } catch (err) {
      const message = extractApiError(err, 'Unable to sign in. Please check your credentials.');
      setError(message);
      if (message.toLowerCase().includes('email verification')) {
        setNeedsVerification(true);
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      title="Sign In"
      subtitle="Use your official University of the Assumption account"
    >
      <AlertMessage type="success" message={infoMessage} />
      <AlertMessage type="error" message={error} />

      {needsVerification && (
        <div className="alert alert-info">
          Need to verify your email?{' '}
          <Link to="/verify-email" state={{ email: email.trim(), purpose: 'REGISTRATION' }}>
            Enter your 6-digit verification code
          </Link>
        </div>
      )}

      <form onSubmit={handleSubmit} noValidate>
        <div className="form-group">
          <label className="form-label" htmlFor="login-email">
            Official University Email
          </label>
          <input
            id="login-email"
            type="email"
            className="form-input"
            placeholder="name@ua.edu.ph"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            autoComplete="email"
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="login-password">
            Password
          </label>
          <input
            id="login-password"
            type="password"
            className="form-input"
            placeholder="Enter your password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Signing in...' : 'Sign In'}
        </button>
      </form>

      <div className="auth-footer-links">
        <Link to="/register">Student Registration</Link>
        <Link to="/verify-email">Verify Email OTP</Link>
        <Link to="/forgot-password">Forgot Password?</Link>
      </div>
    </AuthLayout>
  );
}
