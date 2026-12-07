import { useCallback, useEffect, useMemo, useState } from 'react';
import AlertMessage from '../components/AlertMessage';
import ConfirmDialog from '../components/ConfirmDialog';
import ConsentFormDetailsCard from '../components/ConsentFormDetailsCard';
import ProfileSection from '../components/ProfileSection';
import SignaturePad from '../components/SignaturePad';
import { useAuth } from '../context/AuthContext';
import DashboardLayout from '../layouts/DashboardLayout';
import {
  fetchPresidentConsentForms,
  submitPresidentDecision,
} from '../services/consentService';
import { fetchPresidentOverview } from '../services/dashboardService';
import { extractApiError, getStatusBadgeClass } from '../utils/roleUtils';

const NAV_ITEMS = [
  { key: 'overview', label: 'Dashboard Overview' },
  { key: 'pending', label: 'Pending Consent Approvals' },
  { key: 'approved', label: 'Approved Consent Forms' },
  { key: 'rejected', label: 'Rejected Consent Forms' },
  { key: 'history', label: 'Approval History' },
  { key: 'profile', label: 'Profile' },
];

export default function PresidentDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');
  const [overview, setOverview] = useState(null);
  const [forms, setForms] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [selectedForm, setSelectedForm] = useState(null);
  const [presidentSignerName, setPresidentSignerName] = useState(user?.fullName || '');
  const [signatureDataUrl, setSignatureDataUrl] = useState('');
  const [comments, setComments] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);
  const [pendingDecision, setPendingDecision] = useState(null);

  const loadPresidentData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewData, formList] = await Promise.all([
        fetchPresidentOverview(),
        fetchPresidentConsentForms(),
      ]);
      setOverview(overviewData);
      setForms(formList);
      setPresidentSignerName((prev) => prev || overviewData?.fullName || user?.fullName || '');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load President dashboard.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPresidentData();
  }, [loadPresidentData]);

  const counts = useMemo(() => {
    return {
      pending: forms.filter((f) => f.status === 'PENDING_PRESIDENT').length,
      approved: forms.filter(
        (f) => f.status === 'APPROVED_FOR_PARENTS' || f.status === 'CLOSED'
      ).length,
      rejected: forms.filter((f) => f.status === 'REJECTED').length,
    };
  }, [forms]);

  const filteredForms = useMemo(() => {
    switch (activeTab) {
      case 'pending':
        return forms.filter((f) => f.status === 'PENDING_PRESIDENT');
      case 'approved':
        return forms.filter(
          (f) => f.status === 'APPROVED_FOR_PARENTS' || f.status === 'CLOSED'
        );
      case 'rejected':
        return forms.filter((f) => f.status === 'REJECTED');
      default:
        return forms;
    }
  }, [forms, activeTab]);

  const approvalHistoryEntries = useMemo(() => {
    const entries = [];
    forms.forEach((form) => {
      (form.approvalHistory || []).forEach((item) => {
        if (
          item.action === 'PRESIDENT_APPROVED' ||
          item.action === 'PRESIDENT_REJECTED'
        ) {
          entries.push({
            ...item,
            formId: form.id,
            controlNumber: form.controlNumber,
            activityTitle: form.activityTitle,
          });
        }
      });
    });
    return entries.sort((a, b) => new Date(b.actedAt) - new Date(a.actedAt));
  }, [forms]);

  const handleSelectForm = (form) => {
    setError('');
    setFeedback('');
    setSelectedForm(form);
    setPresidentSignerName((prev) => prev || overview?.fullName || user?.fullName || '');
    setSignatureDataUrl('');
    setComments('');
  };

  const requestDecisionConfirm = (approved) => {
    if (!selectedForm) return;
    setError('');
    setFeedback('');

    const trimmedComments = comments.trim();
    const trimmedSignerName = presidentSignerName.trim();
    if (approved && !trimmedSignerName) {
      setError('Please enter your name to be displayed on the PDF.');
      return;
    }
    if (approved && !signatureDataUrl) {
      setError('Your electronic signature is required to approve a consent form.');
      return;
    }
    if (!approved && !trimmedComments) {
      setError('Rejection comments are required when returning a consent form to Faculty.');
      return;
    }
    setPendingDecision(approved);
  };

  const handleDecision = async () => {
    if (!selectedForm || pendingDecision === null) return;
    const approved = pendingDecision;
    const trimmedComments = comments.trim();
    const trimmedSignerName = presidentSignerName.trim();

    setSubmittingDecision(true);
    try {
      const updated = await submitPresidentDecision(selectedForm.id, {
        approved,
        signerName: approved ? trimmedSignerName : null,
        comments: trimmedComments || null,
        signatureDataUrl: approved ? signatureDataUrl : null,
      });
      setFeedback(
        approved
          ? `Consent form ${updated.controlNumber} approved as final and released to assigned students and parents/guardians.`
          : `Consent form ${updated.controlNumber} rejected and returned to Faculty for revision.`
      );
      setSelectedForm(updated);
      setSignatureDataUrl('');
      setComments('');
      setPendingDecision(null);
      await loadPresidentData();
    } catch (err) {
      setPendingDecision(null);
      setError(extractApiError(err, 'Unable to submit Presidential decision.'));
    } finally {
      setSubmittingDecision(false);
    }
  };

  const isListTab =
    activeTab === 'pending' || activeTab === 'approved' || activeTab === 'rejected';

  return (
    <DashboardLayout
      title={overview?.dashboard || 'University President Dashboard'}
      navItems={NAV_ITEMS}
      activeTab={activeTab}
      onSelectTab={(tab) => {
        setError('');
        setFeedback('');
        setSelectedForm(null);
        setActiveTab(tab);
      }}
    >
      <AlertMessage type="success" message={feedback} />
      <AlertMessage type="error" message={error} />

      {loading ? (
        <div className="card">
          <div className="loading-inline">
            <div className="spinner-sm" />
            <span>Loading University President workspace...</span>
          </div>
        </div>
      ) : (
        <>
          {activeTab === 'overview' && (
            <>
              <div className="stats-grid">
                <div className="stat-card">
                  <div className="stat-label">Pending Presidential Review</div>
                  <div className="stat-value">{counts.pending}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Approved Forms</div>
                  <div className="stat-value">{counts.approved}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Rejected Forms</div>
                  <div className="stat-value">{counts.rejected}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Recorded Decisions</div>
                  <div className="stat-value">{approvalHistoryEntries.length}</div>
                </div>
              </div>

              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Welcome, {overview?.fullName || user?.fullName}</h2>
                  <span className="badge badge-info">{overview?.role || user?.role}</span>
                </div>
                <p style={{ margin: '0 0 14px', color: 'var(--ua-text-muted)' }}>
                  Review Faculty-submitted consent forms, inspect assigned students and activity
                  details, and either approve with your electronic signature or return with required
                  rejection remarks.
                </p>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => setActiveTab('pending')}
                >
                  Review Pending Consent Forms ({counts.pending})
                </button>
              </div>
            </>
          )}

          {isListTab && (
            <>
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    {NAV_ITEMS.find((i) => i.key === activeTab)?.label || 'Consent Forms'}
                  </h2>
                </div>
                <div className="table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Control No.</th>
                        <th>Activity Title</th>
                        <th>Department</th>
                        <th>Faculty / Adviser</th>
                        <th>Date</th>
                        <th>Status</th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredForms.length === 0 ? (
                        <tr>
                          <td colSpan={7}>No consent forms found in this category.</td>
                        </tr>
                      ) : (
                        filteredForms.map((form) => (
                          <tr key={form.id}>
                            <td><strong>{form.controlNumber}</strong></td>
                            <td>{form.activityTitle}</td>
                            <td>{form.departmentCollege}</td>
                            <td>{form.adviserName}</td>
                            <td>{form.activityDate}</td>
                            <td>
                              <span className={`badge ${getStatusBadgeClass(form.status)}`}>
                                {form.status}
                              </span>
                            </td>
                            <td>
                              <button
                                type="button"
                                className="btn btn-primary btn-sm"
                                onClick={() => handleSelectForm(form)}
                              >
                                {form.status === 'PENDING_PRESIDENT' ? 'Review & Decide' : 'View Details'}
                              </button>
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>

              {selectedForm && (
                <>
                  <ConsentFormDetailsCard
                    form={selectedForm}
                    onClose={() => setSelectedForm(null)}
                  />

                  {selectedForm.status === 'PENDING_PRESIDENT' && (
                    <div className="card">
                      <div className="card-header">
                        <h3 className="card-title">Presidential Decision &amp; Electronic Signature</h3>
                      </div>

                      <div className="form-group">
                        <label className="form-label" htmlFor="presidentSignerName">
                          University President Full Name (Displayed on PDF) *
                        </label>
                        <input
                          id="presidentSignerName"
                          type="text"
                          className="form-input"
                          value={presidentSignerName}
                          onChange={(e) => setPresidentSignerName(e.target.value)}
                          placeholder="Enter full name to appear on the PDF"
                          required
                        />
                      </div>

                      <div className="form-group">
                        <label className="form-label" htmlFor="presidentComments">
                          Remarks / Comments (Required if rejecting)
                        </label>
                        <textarea
                          id="presidentComments"
                          className="form-input"
                          rows={3}
                          value={comments}
                          onChange={(e) => setComments(e.target.value)}
                          placeholder="Enter approval remarks or clear instructions for revision if rejecting..."
                        />
                      </div>

                      <SignaturePad
                        label="University President Electronic Signature (Required for Approval)"
                        value={signatureDataUrl}
                        onChange={setSignatureDataUrl}
                      />

                      <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginTop: 14 }}>
                        <button
                          type="button"
                          className="btn btn-primary"
                          disabled={submittingDecision}
                          onClick={() => requestDecisionConfirm(true)}
                        >
                          {submittingDecision ? 'Processing...' : 'Approve & Sign'}
                        </button>
                        <button
                          type="button"
                          className="btn btn-danger"
                          disabled={submittingDecision}
                          onClick={() => requestDecisionConfirm(false)}
                        >
                          {submittingDecision ? 'Processing...' : 'Reject with Comments'}
                        </button>
                      </div>
                    </div>
                  )}
                </>
              )}
            </>
          )}

          {activeTab === 'history' && (
            <div className="card">
              <div className="card-header">
                <h2 className="card-title">Presidential Approval &amp; Rejection History</h2>
              </div>
              <div className="table-wrapper">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Control No.</th>
                      <th>Activity Title</th>
                      <th>Decision</th>
                      <th>Decided By</th>
                      <th>Date</th>
                      <th>Comments</th>
                    </tr>
                  </thead>
                  <tbody>
                    {approvalHistoryEntries.length === 0 ? (
                      <tr>
                        <td colSpan={6}>No Presidential decisions recorded yet.</td>
                      </tr>
                    ) : (
                      approvalHistoryEntries.map((entry) => (
                        <tr key={entry.id}>
                          <td><strong>{entry.controlNumber}</strong></td>
                          <td>{entry.activityTitle}</td>
                          <td>
                            <span
                              className={`badge ${
                                entry.action === 'PRESIDENT_APPROVED'
                                  ? 'badge-success'
                                  : 'badge-danger'
                              }`}
                            >
                              {entry.action}
                            </span>
                          </td>
                          <td>{entry.actorName}</td>
                          <td>{new Date(entry.actedAt).toLocaleString()}</td>
                          <td>{entry.comments || '—'}</td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {activeTab === 'profile' && <ProfileSection user={user} />}
        </>
      )}

      <ConfirmDialog
        open={pendingDecision !== null}
        title={pendingDecision ? 'Confirm Presidential Approval' : 'Confirm Consent Form Rejection'}
        message={
          pendingDecision
            ? `Approve and electronically sign "${selectedForm?.activityTitle}" (${selectedForm?.controlNumber})? This is the final institutional approval and will release the consent form to assigned students and parents/guardians.`
            : `Reject "${selectedForm?.activityTitle}" (${selectedForm?.controlNumber}) and return it to Faculty for revision?`
        }
        confirmLabel={pendingDecision ? 'Yes, Approve & Sign' : 'Yes, Reject Form'}
        variant={pendingDecision ? 'primary' : 'danger'}
        busy={submittingDecision}
        onConfirm={handleDecision}
        onCancel={() => setPendingDecision(null)}
      />
    </DashboardLayout>
  );
}
