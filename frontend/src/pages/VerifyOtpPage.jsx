import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import AlertMessage from '../components/AlertMessage';
import AuthLayout from '../layouts/AuthLayout';
import { resendOtp, verifyEmailOtp } from '../services/authService';
import { extractApiError } from '../utils/roleUtils';

export default function VerifyOtpPage() {
  const location = useLocation();
  const navigate = useNavigate();

  const [email, setEmail] = useState(location.state?.email || '');
  const [otp, setOtp] = useState('');
  const [purpose] = useState(location.state?.purpose || 'REGISTRATION');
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

  const handleVerify = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');

    if (!email.trim()) {
      setError('Please enter your official university email.');
      return;
    }
    if (!/^\d{6}$/.test(otp.trim())) {
      setError('Please enter the 6-digit numeric verification code.');
      return;
    }

    setLoading(true);
    try {
      const response = await verifyEmailOtp({
        email: email.trim(),
        otp: otp.trim(),
        purpose,
      });

      navigate('/login', {
        replace: true,
        state: {
          email: email.trim(),
          notice: response.message,
        },
      });
    } catch (err) {
      setError(extractApiError(err, 'Verification failed. Please check your code.'));
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    setError('');
    setNotice('');

    if (!email.trim()) {
      setError('Enter your email address first before requesting a new code.');
      return;
    }

    setResending(true);
    try {
      const response = await resendOtp({
        email: email.trim(),
        purpose,
      });
      setNotice(response.message);
      setCooldown(60);
    } catch (err) {
      setError(extractApiError(err, 'Unable to resend verification code.'));
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthLayout
      title="Email OTP Verification"
      subtitle="Enter the 6-digit code sent to your university email (expires in 5 minutes)"
    >
      <AlertMessage type="success" message={notice} />
      <AlertMessage type="error" message={error} />

      <form onSubmit={handleVerify} noValidate>
        <div className="form-group">
          <label className="form-label" htmlFor="verify-email">
            Official University Email
          </label>
          <input
            id="verify-email"
            type="email"
            className="form-input"
            placeholder="name@ua.edu.ph"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="verify-otp">
            6-Digit Verification Code
          </label>
          <input
            id="verify-otp"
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

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Verifying...' : 'Verify Email'}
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
              : 'Resend Verification Code'}
        </button>
      </div>

      <div className="auth-footer-links">
        <Link to="/login">Back to Sign In</Link>
        <Link to="/register">Student Registration</Link>
      </div>
    </AuthLayout>
  );
}
