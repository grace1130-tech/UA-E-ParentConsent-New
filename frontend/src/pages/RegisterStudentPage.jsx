import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import AlertMessage from '../components/AlertMessage';
import AuthLayout from '../layouts/AuthLayout';
import { registerStudent } from '../services/authService';
import { extractApiError, validatePasswordStrength } from '../utils/roleUtils';

export default function RegisterStudentPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    studentNumber: '',
    email: '',
    fullName: '',
    password: '',
    confirmPassword: '',
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleChange = (field) => (e) => {
    setForm((prev) => ({ ...prev, [field]: e.target.value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!form.studentNumber.trim() || !form.email.trim() || !form.fullName.trim()) {
      setError('Student number, official email, and full name are required.');
      return;
    }

    if (!form.email.trim().toLowerCase().endsWith('@ua.edu.ph')) {
      setError('Please use your official @ua.edu.ph university email address.');
      return;
    }

    const passwordError = validatePasswordStrength(form.password);
    if (passwordError) {
      setError(passwordError);
      return;
    }

    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setLoading(true);
    try {
      const response = await registerStudent({
        studentNumber: form.studentNumber.trim(),
        email: form.email.trim(),
        fullName: form.fullName.trim(),
        password: form.password,
      });

      navigate('/login', {
        state: {
          email: form.email.trim(),
          notice: response.message || 'Registration complete! You may now sign in with your @ua.edu.ph email.',
        },
      });
    } catch (err) {
      setError(extractApiError(err, 'Registration failed. Please verify your student information.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      title="Student Registration"
      subtitle="Verify your authorized UA student record and university email"
    >
      <AlertMessage
        type="info"
        message="Only students with authorized university records can register here. Director, President, and Faculty accounts are provisioned internally."
      />
      <AlertMessage type="error" message={error} />

      <form onSubmit={handleSubmit} noValidate>
        <div className="form-group">
          <label className="form-label" htmlFor="reg-student-number">
            Student Number
          </label>
          <input
            id="reg-student-number"
            type="text"
            className="form-input"
            placeholder="e.g. 2024-0001"
            value={form.studentNumber}
            onChange={handleChange('studentNumber')}
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reg-email">
            Official University Email
          </label>
          <input
            id="reg-email"
            type="email"
            className="form-input"
            placeholder="student@ua.edu.ph"
            value={form.email}
            onChange={handleChange('email')}
            autoComplete="email"
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reg-fullname">
            Full Name
          </label>
          <input
            id="reg-fullname"
            type="text"
            className="form-input"
            placeholder="First Name Last Name"
            value={form.fullName}
            onChange={handleChange('fullName')}
            autoComplete="name"
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reg-password">
            Password
          </label>
          <input
            id="reg-password"
            type="password"
            className="form-input"
            placeholder="At least 8 chars with A-Z, a-z, and 0-9"
            value={form.password}
            onChange={handleChange('password')}
            autoComplete="new-password"
            required
          />
        </div>

        <div className="form-group">
          <label className="form-label" htmlFor="reg-confirm-password">
            Confirm Password
          </label>
          <input
            id="reg-confirm-password"
            type="password"
            className="form-input"
            placeholder="Re-enter your password"
            value={form.confirmPassword}
            onChange={handleChange('confirmPassword')}
            autoComplete="new-password"
            required
          />
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Submitting Registration...' : 'Register & Send OTP'}
        </button>
      </form>

      <div className="auth-footer-links">
        <Link to="/login">Already have an account? Sign In</Link>
        <Link to="/verify-email">Already have a code?</Link>
      </div>
    </AuthLayout>
  );
}
