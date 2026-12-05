import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import AlertMessage from '../components/AlertMessage';
import AuthLayout from '../layouts/AuthLayout';
import { forgotPassword } from '../services/authService';
import { extractApiError } from '../utils/roleUtils';

export default function ForgotPasswordPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!email.trim()) {
      setError('Please enter your verified university email address.');
      return;
    }

    setLoading(true);
    try {
      const response = await forgotPassword({ email: email.trim() });
      navigate('/reset-password', {
        state: {
          email: email.trim(),
          notice: response.message,
        },
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to process password reset request.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      title="Forgot Password"
      subtitle="Request a verification code using your verified UA email"
    >
      <AlertMessage type="error" message={error} />

      <form onSubmit={handleSubmit} noValidate>
        <div className="form-group">
          <label className="form-label" htmlFor="forgot-email">
            Verified University Email
          </label>
          <input
            id="forgot-email"
            type="email"
            className="form-input"
            placeholder="name@ua.edu.ph"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Sending Reset Code...' : 'Send Reset Code'}
        </button>
      </form>

      <div className="auth-footer-links">
        <Link to="/login">Back to Sign In</Link>
        <Link to="/reset-password">Already have a reset code?</Link>
      </div>
    </AuthLayout>
  );
}
