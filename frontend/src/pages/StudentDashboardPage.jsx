import { useCallback, useEffect, useMemo, useState } from 'react';
import AlertMessage from '../components/AlertMessage';
import ConfirmDialog from '../components/ConfirmDialog';
import ConsentFormDetailsCard from '../components/ConsentFormDetailsCard';
import ProfileSection from '../components/ProfileSection';
import SignaturePad from '../components/SignaturePad';
import { useAuth } from '../context/AuthContext';
import DashboardLayout from '../layouts/DashboardLayout';
import {
  downloadConsentFormPdf,
  fetchStudentConsentItems,
  previewConsentFormPdf,
  submitParentConsentResponse,
  submitStudentSignature,
} from '../services/consentService';
import { fetchStudentOverview } from '../services/dashboardService';
import { extractApiError, getStatusBadgeClass } from '../utils/roleUtils';

const NAV_ITEMS = [
  { key: 'overview', label: 'Dashboard Overview' },
  { key: 'my-forms', label: 'My Consent Forms' },
  { key: 'pending-parent', label: 'Pending Parent Consent' },
  { key: 'completed', label: 'Completed Consent' },
  { key: 'history', label: 'Consent History' },
  { key: 'profile', label: 'Profile' },
];

export default function StudentDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');
  const [overview, setOverview] = useState(null);
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [selectedItem, setSelectedItem] = useState(null);

  // Student electronic signature state
  const [studentSignatureDataUrl, setStudentSignatureDataUrl] = useState('');
  const [studentAckAccepted, setStudentAckAccepted] = useState(false);
  const [submittingStudentSig, setSubmittingStudentSig] = useState(false);
  const [confirmStudentOpen, setConfirmStudentOpen] = useState(false);

  // Parent / Guardian consent state
  const [decision, setDecision] = useState('ALLOWED');
  const [parentPrintedName, setParentPrintedName] = useState('');
  const [parentSignatureDataUrl, setParentSignatureDataUrl] = useState('');
  const [attestationAccepted, setAttestationAccepted] = useState(false);
  const [submittingParent, setSubmittingParent] = useState(false);
  const [confirmParentOpen, setConfirmParentOpen] = useState(false);

  const [downloadingPdfId, setDownloadingPdfId] = useState(null);

  const loadStudentWorkspace = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewData, consentItems] = await Promise.all([
        fetchStudentOverview(),
        fetchStudentConsentItems(),
      ]);
      setOverview(overviewData);
      setItems(consentItems);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load Student dashboard.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStudentWorkspace();
  }, [loadStudentWorkspace]);

  const counts = useMemo(() => {
    const pendingParent = items.filter((i) => !i.parentResponse).length;
    const studentSigned = items.filter((i) => Boolean(i.studentSignature)).length;
    const completed = items.filter((i) => Boolean(i.parentResponse)).length;
    return {
      total: items.length,
      pendingParent,
      studentSigned,
      completed,
    };
  }, [items]);

  const filteredItems = useMemo(() => {
    switch (activeTab) {
      case 'pending-parent':
        return items.filter((i) => !i.parentResponse);
      case 'completed':
      case 'history':
        return items.filter((i) => Boolean(i.parentResponse));
      default:
        return items;
    }
  }, [items, activeTab]);

  const handleOpenItem = (item) => {
    setError('');
    setFeedback('');
    setSelectedItem(item);
    setStudentSignatureDataUrl('');
    setStudentAckAccepted(false);
    setDecision('ALLOWED');
    setParentPrintedName('');
    setParentSignatureDataUrl('');
    setAttestationAccepted(false);
  };

  const requestStudentSignatureConfirm = (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    if (!studentAckAccepted) {
      setError('Please confirm that you acknowledge the activity details before signing.');
      return;
    }
    if (!studentSignatureDataUrl) {
      setError('Please draw your Student electronic signature before submitting.');
      return;
    }
    setConfirmStudentOpen(true);
  };

  const handleConfirmStudentSignature = async () => {
    if (!selectedItem) return;
    setSubmittingStudentSig(true);
    try {
      const savedSig = await submitStudentSignature(selectedItem.form.id, {
        signatureDataUrl: studentSignatureDataUrl,
        acknowledgmentAccepted: studentAckAccepted,
      });
      setFeedback(`Your Student electronic signature has been recorded for ${savedSig.controlNumber}.`);
      setSelectedItem({
        ...selectedItem,
        studentSignature: savedSig,
      });
      setStudentSignatureDataUrl('');
      setStudentAckAccepted(false);
      setConfirmStudentOpen(false);
      await loadStudentWorkspace();
    } catch (err) {
      setConfirmStudentOpen(false);
      setError(extractApiError(err, 'Unable to submit Student electronic signature.'));
    } finally {
      setSubmittingStudentSig(false);
    }
  };

  const requestParentConsentConfirm = (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    if (!parentPrintedName.trim()) {
      setError('Parent or guardian printed name is required.');
      return;
    }
    if (!attestationAccepted) {
      setError('Please confirm the parent/guardian attestation statement before submitting.');
      return;
    }
    if (!parentSignatureDataUrl) {
      setError('Parent or guardian electronic signature is required.');
      return;
    }
    setConfirmParentOpen(true);
  };

  const handleConfirmParentConsent = async () => {
    if (!selectedItem) return;
    setSubmittingParent(true);
    try {
      const saved = await submitParentConsentResponse(selectedItem.form.id, {
        decision,
        parentPrintedName: parentPrintedName.trim(),
        signatureDataUrl: parentSignatureDataUrl,
        attestationAccepted,
      });
      setFeedback(
        `Parent/guardian consent (${saved.decision.replace('_', ' ')}) recorded for ${saved.controlNumber}.`
      );
      setSelectedItem({
        ...selectedItem,
        parentResponse: saved,
      });
      setParentPrintedName('');
      setParentSignatureDataUrl('');
      setAttestationAccepted(false);
      setConfirmParentOpen(false);
      await loadStudentWorkspace();
    } catch (err) {
      setConfirmParentOpen(false);
      setError(extractApiError(err, 'Unable to submit parent/guardian consent response.'));
    } finally {
      setSubmittingParent(false);
    }
  };

  const handleDownloadPdf = async (formId) => {
    setError('');
    setDownloadingPdfId(formId);
    try {
      await downloadConsentFormPdf('/student', formId);
    } catch (err) {
      setError(extractApiError(err, 'Unable to download official consent PDF.'));
    } finally {
      setDownloadingPdfId(null);
    }
  };

  const isListTab =
    activeTab === 'my-forms' ||
    activeTab === 'pending-parent' ||
    activeTab === 'completed' ||
    activeTab === 'history';

  return (
    <DashboardLayout
      title={overview?.dashboard || 'Student Dashboard'}
      navItems={NAV_ITEMS}
      activeTab={activeTab}
      onSelectTab={(tab) => {
        setError('');
        setFeedback('');
        setSelectedItem(null);
        setActiveTab(tab);
      }}
    >
      <AlertMessage type="success" message={feedback} />
      <AlertMessage type="error" message={error} />

      {loading ? (
        <div className="card">
          <div className="loading-inline">
            <div className="spinner-sm" />
            <span>Loading Student workspace...</span>
          </div>
        </div>
      ) : (
        <>
          {activeTab === 'overview' && (
            <>
              <div className="stats-grid">
                <div className="stat-card">
                  <div className="stat-label">Approved Consent Forms</div>
                  <div className="stat-value">{counts.total}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Student Signatures Recorded</div>
                  <div className="stat-value">{counts.studentSigned}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Pending Parent Consent</div>
                  <div className="stat-value">{counts.pendingParent}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Completed Consent Slips</div>
                  <div className="stat-value">{counts.completed}</div>
                </div>
              </div>

              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Welcome, {overview?.fullName || user?.fullName}</h2>
                  <span className="badge badge-info">{overview?.role || user?.role}</span>
                </div>
                <p style={{ margin: '0 0 14px', color: 'var(--ua-text-muted)' }}>
                  Review University-approved consent forms assigned to you, submit your Student
                  electronic signature, have your parent or guardian complete their electronic consent
                  on your device, and download the completed 5-signatory official PDF.
                </p>
                <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => setActiveTab('pending-parent')}
                  >
                    Pending Parent Consent ({counts.pendingParent})
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setActiveTab('my-forms')}
                  >
                    View All My Consent Forms
                  </button>
                </div>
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

                {filteredItems.length === 0 ? (
                  <div className="empty-state">
                    No approved consent forms found in this category.
                  </div>
                ) : (
                  <div className="table-wrapper">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Control No.</th>
                          <th>Activity Title</th>
                          <th>Date</th>
                          <th>Student Sig</th>
                          <th>Parent Response</th>
                          <th>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {filteredItems.map((item) => (
                          <tr key={item.form.id}>
                            <td><strong>{item.form.controlNumber}</strong></td>
                            <td>{item.form.activityTitle}</td>
                            <td>{item.form.activityDate}</td>
                            <td>
                              {item.studentSignature ? (
                                <span className="badge badge-success">SIGNED</span>
                              ) : (
                                <span className="badge badge-warning">PENDING</span>
                              )}
                            </td>
                            <td>
                              {item.parentResponse ? (
                                <span className={`badge ${getStatusBadgeClass(item.parentResponse.decision)}`}>
                                  {item.parentResponse.decision.replace('_', ' ')}
                                </span>
                              ) : (
                                <span className="badge badge-warning">PENDING PARENT</span>
                              )}
                            </td>
                            <td>
                              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm"
                                  onClick={() => handleOpenItem(item)}
                                >
                                  {item.parentResponse && item.studentSignature
                                    ? 'View Completed Slip'
                                    : 'Open Slip'}
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  disabled={downloadingPdfId === item.form.id}
                                  onClick={() => handleDownloadPdf(item.form.id)}
                                >
                                  {downloadingPdfId === item.form.id ? 'Generating...' : 'PDF'}
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              {selectedItem && (
                <>
                  <ConsentFormDetailsCard
                    form={selectedItem.form}
                    studentSignature={selectedItem.studentSignature}
                    parentResponse={selectedItem.parentResponse}
                    showParticipantSignatures
                    onClose={() => setSelectedItem(null)}
                  />

                  {/* Student Electronic Signature Card */}
                  <div className="card">
                    <div className="card-header">
                      <div>
                        <h3 className="card-title">
                          Step 1: Student Electronic Signature &amp; Acknowledgment
                        </h3>
                        <p className="form-hint" style={{ margin: '4px 0 0' }}>
                          {selectedItem.studentSignature
                            ? 'Your Student electronic signature is recorded and encrypted.'
                            : 'Review the activity details above, confirm your acknowledgment, and sign as the assigned student.'}
                        </p>
                      </div>
                      <span
                        className={`badge ${
                          selectedItem.studentSignature ? 'badge-success' : 'badge-warning'
                        }`}
                      >
                        {selectedItem.studentSignature ? 'SIGNED' : 'PENDING'}
                      </span>
                    </div>

                    {selectedItem.studentSignature ? (
                      <div className="detail-grid">
                        <div>
                          <span className="form-label">Student Name</span>
                          <p>{selectedItem.studentSignature.studentName}</p>
                        </div>
                        <div>
                          <span className="form-label">Student Number</span>
                          <p>{selectedItem.studentSignature.studentNumber}</p>
                        </div>
                        <div>
                          <span className="form-label">Signed At</span>
                          <p>{new Date(selectedItem.studentSignature.signedAt).toLocaleString()}</p>
                        </div>
                        <div>
                          <span className="form-label">Student Signature</span>
                          <div style={{ marginTop: 6 }}>
                            <img
                              src={selectedItem.studentSignature.signatureDataUrl}
                              alt="Student electronic signature"
                              className="signature-preview-img"
                            />
                          </div>
                        </div>
                      </div>
                    ) : (
                      <form onSubmit={requestStudentSignatureConfirm}>
                        <SignaturePad
                          label="Student Electronic Signature *"
                          value={studentSignatureDataUrl}
                          onChange={setStudentSignatureDataUrl}
                        />
                        <div className="form-group" style={{ marginTop: 12 }}>
                          <label className="checkbox-item">
                            <input
                              type="checkbox"
                              checked={studentAckAccepted}
                              onChange={(e) => setStudentAckAccepted(e.target.checked)}
                            />
                            <span>
                              I acknowledge that I have read and understood the activity details,
                              attire, schedule, and University guidelines above.
                            </span>
                          </label>
                        </div>
                        <button
                          type="submit"
                          className="btn btn-primary"
                          disabled={submittingStudentSig}
                        >
                          {submittingStudentSig
                            ? 'Recording Signature...'
                            : 'Submit Student Signature'}
                        </button>
                      </form>
                    )}
                  </div>

                  {/* Parent / Guardian Consent Card */}
                  <div className="card">
                    <div className="card-header">
                      <div>
                        <h3 className="card-title">
                          Step 2: Parent / Guardian Consent Submission
                        </h3>
                        <p className="form-hint" style={{ margin: '4px 0 0' }}>
                          {selectedItem.parentResponse
                            ? 'Parent/guardian consent has been signed and locked. Download the 5-signatory official PDF below.'
                            : 'Hand this device to your parent or legal guardian to select ALLOW or DO NOT ALLOW and provide their electronic signature.'}
                        </p>
                      </div>
                      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          disabled={downloadingPdfId === selectedItem.form.id}
                          onClick={() =>
                            previewConsentFormPdf('/student', selectedItem.form.id).catch((err) =>
                              setError(extractApiError(err, 'Unable to preview official consent PDF.'))
                            )
                          }
                        >
                          Preview PDF
                        </button>
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          disabled={downloadingPdfId === selectedItem.form.id}
                          onClick={() => handleDownloadPdf(selectedItem.form.id)}
                        >
                          {downloadingPdfId === selectedItem.form.id
                            ? 'Generating PDF...'
                            : 'Download Official PDF'}
                        </button>
                      </div>
                    </div>

                    {selectedItem.parentResponse ? (
                      <div className="detail-grid">
                        <div>
                          <span className="form-label">Consent Decision</span>
                          <p>
                            <span
                              className={`badge ${getStatusBadgeClass(
                                selectedItem.parentResponse.decision
                              )}`}
                            >
                              {selectedItem.parentResponse.decision.replace('_', ' ')}
                            </span>
                          </p>
                        </div>
                        <div>
                          <span className="form-label">Parent / Guardian Printed Name</span>
                          <p>{selectedItem.parentResponse.parentPrintedName}</p>
                        </div>
                        <div>
                          <span className="form-label">Submitted At</span>
                          <p>{new Date(selectedItem.parentResponse.submittedAt).toLocaleString()}</p>
                        </div>
                        <div>
                          <span className="form-label">Parent / Guardian Signature</span>
                          <div style={{ marginTop: 6 }}>
                            <img
                              src={selectedItem.parentResponse.signatureDataUrl}
                              alt="Parent or guardian electronic signature"
                              className="signature-preview-img"
                            />
                          </div>
                        </div>
                      </div>
                    ) : (
                      <form onSubmit={requestParentConsentConfirm}>
                        <div className="form-group">
                          <span className="form-label">Consent Decision *</span>
                          <div style={{ display: 'flex', gap: 18, flexWrap: 'wrap', marginTop: 6 }}>
                            <label className="checkbox-item">
                              <input
                                type="radio"
                                name="parentDecision"
                                value="ALLOWED"
                                checked={decision === 'ALLOWED'}
                                onChange={() => setDecision('ALLOWED')}
                              />
                              <span><strong>ALLOW</strong> my child/ward to participate</span>
                            </label>
                            <label className="checkbox-item">
                              <input
                                type="radio"
                                name="parentDecision"
                                value="NOT_ALLOWED"
                                checked={decision === 'NOT_ALLOWED'}
                                onChange={() => setDecision('NOT_ALLOWED')}
                              />
                              <span><strong>DO NOT ALLOW</strong> my child/ward to participate</span>
                            </label>
                          </div>
                        </div>

                        <div className="form-group">
                          <label className="form-label" htmlFor="parentPrintedName">
                            Parent / Guardian Full Printed Name *
                          </label>
                          <input
                            id="parentPrintedName"
                            className="form-input"
                            value={parentPrintedName}
                            onChange={(e) => setParentPrintedName(e.target.value)}
                            placeholder="Enter parent or legal guardian's full name"
                            required
                          />
                        </div>

                        <SignaturePad
                          label="Parent / Guardian Electronic Signature *"
                          value={parentSignatureDataUrl}
                          onChange={setParentSignatureDataUrl}
                        />

                        <div className="form-group" style={{ marginTop: 12 }}>
                          <label className="checkbox-item">
                            <input
                              type="checkbox"
                              checked={attestationAccepted}
                              onChange={(e) => setAttestationAccepted(e.target.checked)}
                            />
                            <span>
                              I attest that I am the parent or legal guardian of the student and that
                              this electronic decision and signature are genuine and final.
                            </span>
                          </label>
                        </div>

                        <button
                          type="submit"
                          className="btn btn-primary"
                          disabled={submittingParent}
                        >
                          {submittingParent
                            ? 'Submitting Consent...'
                            : 'Submit Parent / Guardian Consent'}
                        </button>
                      </form>
                    )}
                  </div>
                </>
              )}
            </>
          )}

          {activeTab === 'profile' && <ProfileSection user={user} />}
        </>
      )}

      <ConfirmDialog
        open={confirmStudentOpen}
        title="Confirm Student Electronic Signature"
        message={`Submit your Student electronic signature for "${selectedItem?.form?.activityTitle}"? Once submitted, it cannot be altered.`}
        confirmLabel="Yes, Submit Signature"
        busy={submittingStudentSig}
        onConfirm={handleConfirmStudentSignature}
        onCancel={() => setConfirmStudentOpen(false)}
      />

      <ConfirmDialog
        open={confirmParentOpen}
        title="Confirm Parent / Guardian Consent"
        message={`Record "${decision.replace('_', ' ')}" by ${parentPrintedName.trim()} for "${selectedItem?.form?.activityTitle}"? This decision is final and locked once submitted.`}
        confirmLabel="Yes, Submit Consent"
        variant={decision === 'NOT_ALLOWED' ? 'danger' : 'primary'}
        busy={submittingParent}
        onConfirm={handleConfirmParentConsent}
        onCancel={() => setConfirmParentOpen(false)}
      />
    </DashboardLayout>
  );
}
