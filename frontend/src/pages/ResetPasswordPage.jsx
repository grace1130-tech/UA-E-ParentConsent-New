import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import AlertMessage from '../components/AlertMessage';
import AuthLayout from '../layouts/AuthLayout';
import { resendOtp, resetPassword } from '../services/authService';
import { extractApiError, validatePasswordStrength } from '../utils/roleUtils';

export default function ResetPasswordPage() {
  const location = useLocation();
  const navigate = useNavigate();

  const [email, setEmail] = useState(location.state?.email || '');
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [cooldown, setCooldown] = useState(location.state?.email ? 60 : 0);
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState(location.state?.notice || '');

  useEffect(() => {
    if (cooldown <= 0) {
      return undefined;
    }
    const timer = setInterval(() => {
      setCooldown((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(timer);
  }, [cooldown]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');

    if (!email.trim()) {
      setError('Email address is required.');
      return;
    }
    if (!/^\d{6}$/.test(otp.trim())) {
      setError('Please enter the 6-digit reset code.');
      return;
    }

    const passwordError = validatePasswordStrength(newPassword);
    if (passwordError) {
      setError(passwordError);
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setLoading(true);
    try {
      const response = await resetPassword({
        email: email.trim(),
        otp: otp.trim(),
        newPassword,
      });

      navigate('/login', {
        replace: true,
        state: {
          email: email.trim(),
          notice: response.message,
        },
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to reset password.'));
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    setError('');
    setNotice('');
    if (!email.trim()) {
      setError('Enter your email address first.');
      return;
    }
    setResending(true);
    try {
      const response = await resendOtp({
        email: email.trim(),
        purpose: 'PASSWORD_RESET',
      });
      setNotice(response.message);
      setCooldown(60);
    } catch (err) {
      setError(extractApiError(err, 'Unable to resend reset code.'));
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthLayout
      title="Reset Password"
      subtitle="Confirm your 6-digit OTP and choose a new password"
    >
      <AlertMessage type="success" message={notice} />
      <AlertMessage type="error" message={error} />

      <form onSubmit={handleSubmit} noValidate>
        <div className="form-group">
          <label className="form-label" htmlFor="reset-email">
            Official University Email
          </label>
          <input
            id="reset-email"
            type="email"
            className="form-input"
            placeholder="name@ua.edu.ph"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reset-otp">
            6-Digit Reset Code
          </label>
          <input
            id="reset-otp"
            type="text"
            inputMode="numeric"
            maxLength={6}
            className="form-input"
            placeholder="000000"
            value={otp}
            onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reset-password">
            New Password
          </label>
          <input
            id="reset-password"
            type="password"
            className="form-input"
            placeholder="At least 8 chars with A-Z, a-z, and 0-9"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            autoComplete="new-password"
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reset-confirm-password">
            Confirm New Password
          </label>
          <input
            id="reset-confirm-password"
            type="password"
            className="form-input"
            placeholder="Re-enter your new password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            autoComplete="new-password"
            required
          />
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Resetting Password...' : 'Reset Password'}
        </button>
      </form>

      <div style={{ marginTop: '12px' }}>
        <button
          type="button"
          className="btn btn-secondary btn-block"
          onClick={handleResend}
          disabled={resending || cooldown > 0}
        >
          {resending
            ? 'Sending new code...'
            : cooldown > 0
              ? `Resend Code in ${cooldown}s`
              : 'Resend Reset Code'}
        </button>
      </div>

      <div className="auth-footer-links">
        <Link to="/login">Back to Sign In</Link>
        <Link to="/forgot-password">Request Another Reset</Link>
      </div>
    </AuthLayout>
  );
}
