import { getRoleLabel, getStatusBadgeClass } from '../utils/roleUtils';

export default function ProfileSection({ user }) {
  if (!user) {
    return null;
  }

  return (
    <div className="card">
      <div className="card-header">
        <h2 className="card-title">My Account Profile</h2>
        <span className={`badge ${getStatusBadgeClass(user.accountStatus)}`}>
          {user.accountStatus}
        </span>
      </div>

      <div className="form-grid-2">
        <div>
          <p className="form-label">Full Name</p>
          <p>{user.fullName}</p>
        </div>
        <div>
          <p className="form-label">Official University Email</p>
          <p>{user.email}</p>
        </div>
        <div>
          <p className="form-label">Assigned Role</p>
          <p>{getRoleLabel(user.role)}</p>
        </div>
        <div>
          <p className="form-label">Email Verification</p>
          <p>
            <span className={`badge ${user.emailVerified ? 'badge-success' : 'badge-warning'}`}>
              {user.emailVerified ? 'Verified' : 'Pending Verification'}
            </span>
          </p>
        </div>
        <div>
          <p className="form-label">Account Created</p>
          <p>{user.createdAt ? new Date(user.createdAt).toLocaleString() : '—'}</p>
        </div>
      </div>
    </div>
  );
}
