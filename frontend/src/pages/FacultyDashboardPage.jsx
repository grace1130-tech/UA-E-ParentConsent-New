import { useCallback, useEffect, useMemo, useState } from 'react';
import AlertMessage from '../components/AlertMessage';
import ConfirmDialog from '../components/ConfirmDialog';
import ConsentFormDetailsCard from '../components/ConsentFormDetailsCard';
import ProfileSection from '../components/ProfileSection';
import SignaturePad from '../components/SignaturePad';
import { useAuth } from '../context/AuthContext';
import DashboardLayout from '../layouts/DashboardLayout';
import {
  closeConsentForm,
  createConsentFormDraft,
  downloadConsentFormPdf,
  fetchFacultyConsentForms,
  fetchFacultyConsentResponses,
  fetchFacultySections,
  fetchFacultyStudents,
  previewConsentFormPdf,
  submitConsentForm,
  updateConsentFormDraft,
} from '../services/consentService';
import { fetchFacultyOverview } from '../services/dashboardService';
import { exportToCsv } from '../utils/csvUtils';
import { extractApiError, getStatusBadgeClass } from '../utils/roleUtils';

const DEPARTMENT_COLLEGE_OPTIONS = [
  'School of Arts and Sciences',
  'School of Business and Public Administration',
  'School of Education',
  'College of Engineering and Architecture',
  'College of Nursing and Pharmacy',
  'College of Information Technology',
  'College of Accountancy',
  'College of Hospitality and Tourism Management',
];

const NAV_ITEMS = [
  { key: 'overview', label: 'Dashboard Overview' },
  { key: 'create', label: 'Create Consent Form' },
  { key: 'my-forms', label: 'My Consent Forms' },
  { key: 'drafts', label: 'Draft Forms' },
  { key: 'pending', label: 'Pending Approval' },
  { key: 'approved', label: 'Approved Forms' },
  { key: 'rejected', label: 'Rejected Forms' },
  { key: 'responses', label: 'Student Consent Responses' },
  { key: 'profile', label: 'Profile' },
];

function createEmptyFormState(defaultAdviserName = '') {
  return {
    adviserName: defaultAdviserName,
    facultyInCharge: '',
    activityTitle: '',
    activityDescription: '',
    activityDate: '',
    activityTime: '',
    attire: '',
    venue: '',
    departmentCollege: '',
    sectionIds: [],
    studentIds: [],
  };
}

export default function FacultyDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');
  const [overview, setOverview] = useState(null);
  const [forms, setForms] = useState([]);
  const [responseSummaries, setResponseSummaries] = useState([]);
  const [selectedResponseForm, setSelectedResponseForm] = useState(null);
  const [responseFilter, setResponseFilter] = useState('ALL');
  const [sections, setSections] = useState([]);
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [editingFormId, setEditingFormId] = useState(null);
  const [editingFormStatus, setEditingFormStatus] = useState(null);
  const [editingRejectionComment, setEditingRejectionComment] = useState('');
  const [formState, setFormState] = useState(() => createEmptyFormState(user?.fullName || ''));
  const [studentSearch, setStudentSearch] = useState('');
  const [signatureDataUrl, setSignatureDataUrl] = useState('');
  const [savingDraft, setSavingDraft] = useState(false);
  const [submittingForm, setSubmittingForm] = useState(false);
  const [confirmSubmitOpen, setConfirmSubmitOpen] = useState(false);
  const [closingFormTarget, setClosingFormTarget] = useState(null);
  const [closingFormBusy, setClosingFormBusy] = useState(false);

  const [selectedForm, setSelectedForm] = useState(null);

  const loadWorkspace = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewData, formList, sectionList, studentList, responseList] = await Promise.all([
        fetchFacultyOverview(),
        fetchFacultyConsentForms(),
        fetchFacultySections(),
        fetchFacultyStudents(),
        fetchFacultyConsentResponses(),
      ]);
      setOverview(overviewData);
      setForms(formList);
      setSections(sectionList);
      setStudents(studentList);
      setResponseSummaries(responseList);
      setFormState((prev) =>
        prev.adviserName ? prev : { ...prev, adviserName: overviewData?.fullName || user?.fullName || '' }
      );
    } catch (err) {
      setError(extractApiError(err, 'Failed to load Faculty dashboard.'));
    } finally {
      setLoading(false);
    }
  }, [user?.fullName]);

  useEffect(() => {
    loadWorkspace();
  }, [loadWorkspace]);

  const counts = useMemo(() => {
    return {
      total: forms.length,
      drafts: forms.filter((f) => f.status === 'DRAFT').length,
      pending: forms.filter((f) => f.status === 'PENDING_PRESIDENT' || f.status === 'PENDING_DIRECTOR').length,
      approved: forms.filter((f) => f.status === 'APPROVED_FOR_PARENTS').length,
      rejected: forms.filter((f) => f.status === 'REJECTED').length,
    };
  }, [forms]);

  const filteredForms = useMemo(() => {
    switch (activeTab) {
      case 'drafts':
        return forms.filter((f) => f.status === 'DRAFT');
      case 'pending':
        return forms.filter((f) => f.status === 'PENDING_PRESIDENT' || f.status === 'PENDING_DIRECTOR');
      case 'approved':
        return forms.filter((f) => f.status === 'APPROVED_FOR_PARENTS');
      case 'rejected':
        return forms.filter((f) => f.status === 'REJECTED');
      default:
        return forms;
    }
  }, [forms, activeTab]);

  const filteredStudents = useMemo(() => {
    const query = studentSearch.trim().toLowerCase();
    if (!query) return students;
    return students.filter(
      (s) =>
        s.fullName?.toLowerCase().includes(query) ||
        s.studentNumber?.toLowerCase().includes(query) ||
        s.sectionName?.toLowerCase().includes(query) ||
        s.departmentCollege?.toLowerCase().includes(query)
    );
  }, [students, studentSearch]);

  const resolvedStudentCount = useMemo(() => {
    const idSet = new Set(formState.studentIds);
    if (formState.sectionIds.length > 0) {
      const secSet = new Set(formState.sectionIds);
      students.forEach((stu) => {
        if (secSet.has(stu.sectionId)) {
          idSet.add(stu.studentId);
        }
      });
    }
    return idSet.size;
  }, [formState.studentIds, formState.sectionIds, students]);

  const resetEditor = () => {
    setEditingFormId(null);
    setEditingFormStatus(null);
    setEditingRejectionComment('');
    setFormState(createEmptyFormState(overview?.fullName || user?.fullName || ''));
    setSignatureDataUrl('');
    setStudentSearch('');
  };

  const handleStartEdit = (form) => {
    setError('');
    setFeedback('');
    setSelectedForm(null);
    setEditingFormId(form.id);
    setEditingFormStatus(form.status);
    setEditingRejectionComment(form.latestRejectionComment || '');
    setFormState({
      adviserName: form.adviserName || '',
      facultyInCharge: form.facultyInCharge || '',
      activityTitle: form.activityTitle || '',
      activityDescription: form.activityDescription || '',
      activityDate: form.activityDate || '',
      activityTime: form.activityTime || '',
      attire: form.attire || '',
      venue: form.venue || '',
      departmentCollege: form.departmentCollege || '',
      sectionIds: [],
      studentIds: (form.assignedStudents || []).map((s) => s.studentId),
    });
    setSignatureDataUrl('');
    setActiveTab('create');
  };

  const toggleSection = (sectionId) => {
    setFormState((prev) => {
      const exists = prev.sectionIds.includes(sectionId);
      return {
        ...prev,
        sectionIds: exists
          ? prev.sectionIds.filter((id) => id !== sectionId)
          : [...prev.sectionIds, sectionId],
      };
    });
  };

  const toggleStudent = (studentId) => {
    setFormState((prev) => {
      const exists = prev.studentIds.includes(studentId);
      return {
        ...prev,
        studentIds: exists
          ? prev.studentIds.filter((id) => id !== studentId)
          : [...prev.studentIds, studentId],
      };
    });
  };

  const validateFormFields = () => {
    if (
      !formState.adviserName.trim() ||
      !formState.facultyInCharge.trim() ||
      !formState.activityTitle.trim() ||
      !formState.activityDescription.trim() ||
      !formState.activityDate ||
      !formState.activityTime.trim() ||
      !formState.attire.trim() ||
      !formState.venue.trim() ||
      !formState.departmentCollege.trim()
    ) {
      return 'Please complete all required consent form fields.';
    }
    return '';
  };

  const buildPayload = () => ({
    adviserName: formState.adviserName.trim(),
    facultyInCharge: formState.facultyInCharge.trim(),
    activityTitle: formState.activityTitle.trim(),
    activityDescription: formState.activityDescription.trim(),
    activityDate: formState.activityDate,
    activityTime: formState.activityTime.trim(),
    attire: formState.attire.trim(),
    venue: formState.venue.trim(),
    departmentCollege: formState.departmentCollege.trim(),
    studentIds: formState.studentIds,
    sectionIds: formState.sectionIds,
  });

  const handleSaveDraft = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');

    const validationError = validateFormFields();
    if (validationError) {
      setError(validationError);
      return;
    }

    setSavingDraft(true);
    try {
      const payload = buildPayload();
      let saved;
      if (editingFormId) {
        saved = await updateConsentFormDraft(editingFormId, payload);
        setFeedback(`Consent form ${saved.controlNumber} updated.`);
      } else {
        saved = await createConsentFormDraft(payload);
        setFeedback(`Draft consent form ${saved.controlNumber} saved.`);
        setEditingFormId(saved.id);
        setEditingFormStatus(saved.status);
      }
      await loadWorkspace();
    } catch (err) {
      setError(extractApiError(err, 'Unable to save consent form draft.'));
    } finally {
      setSavingDraft(false);
    }
  };

  const requestSubmitConfirmation = () => {
    setError('');
    setFeedback('');

    const validationError = validateFormFields();
    if (validationError) {
      setError(validationError);
      return;
    }

    if (resolvedStudentCount === 0) {
      setError('Please assign at least one authorized student or academic section before submitting.');
      return;
    }

    if (!signatureDataUrl) {
      setError('Please draw your Faculty / Adviser electronic signature before submitting.');
      return;
    }

    setConfirmSubmitOpen(true);
  };

  const handleSubmitToPresident = async () => {
    setError('');
    setFeedback('');
    setSubmittingForm(true);
    try {
      const payload = buildPayload();
      let targetForm;
      if (editingFormId) {
        targetForm = await updateConsentFormDraft(editingFormId, payload);
      } else {
        targetForm = await createConsentFormDraft(payload);
      }
      const submitted = await submitConsentForm(targetForm.id, signatureDataUrl);
      setFeedback(
        `Consent form ${submitted.controlNumber} has been signed and submitted to the SDO Director.`
      );
      setConfirmSubmitOpen(false);
      resetEditor();
      setSelectedForm(submitted);
      setActiveTab('pending');
      await loadWorkspace();
    } catch (err) {
      setConfirmSubmitOpen(false);
      setError(extractApiError(err, 'Unable to submit consent form to the SDO Director.'));
    } finally {
      setSubmittingForm(false);
    }
  };

  const handleConfirmCloseForm = async () => {
    if (!closingFormTarget) return;
    setClosingFormBusy(true);
    setError('');
    setFeedback('');
    try {
      const closed = await closeConsentForm('/faculty', closingFormTarget.id);
      setFeedback(`Consent form ${closed.controlNumber} has been closed. No further student or parent submissions are allowed.`);
      setClosingFormTarget(null);
      if (selectedForm?.id === closed.id) setSelectedForm(closed);
      await loadWorkspace();
    } catch (err) {
      setClosingFormTarget(null);
      setError(extractApiError(err, 'Unable to close consent form.'));
    } finally {
      setClosingFormBusy(false);
    }
  };

  const isFormListTab =
    activeTab === 'my-forms' ||
    activeTab === 'drafts' ||
    activeTab === 'pending' ||
    activeTab === 'approved' ||
    activeTab === 'rejected';

  return (
    <DashboardLayout
      title={overview?.dashboard || 'Faculty Dashboard'}
      navItems={NAV_ITEMS}
      activeTab={activeTab}
      onSelectTab={(tab) => {
        setError('');
        setFeedback('');
        setSelectedForm(null);
        if (tab === 'create' && activeTab !== 'create') {
          resetEditor();
        }
        setActiveTab(tab);
      }}
    >
      <AlertMessage type="success" message={feedback} />
      <AlertMessage type="error" message={error} />

      {loading ? (
        <div className="card">
          <div className="loading-inline">
            <div className="spinner-sm" />
            <span>Loading Faculty workspace...</span>
          </div>
        </div>
      ) : (
        <>
          {activeTab === 'overview' && (
            <>
              <div className="stats-grid">
                <div className="stat-card">
                  <div className="stat-label">Total Consent Forms</div>
                  <div className="stat-value">{counts.total}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Drafts</div>
                  <div className="stat-value">{counts.drafts}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Pending Approval</div>
                  <div className="stat-value">{counts.pending}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Approved for Parents</div>
                  <div className="stat-value">{counts.approved}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Returned / Rejected</div>
                  <div className="stat-value">{counts.rejected}</div>
                </div>
              </div>

              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Welcome, {overview?.fullName || user?.fullName}</h2>
                  <span className="badge badge-info">{overview?.role || user?.role}</span>
                </div>
                <p style={{ margin: '0 0 14px', color: 'var(--ua-text-muted)' }}>
                  Create official University of the Assumption Parent Consent Slips, assign authorized
                  students or sections, sign electronically as Faculty / Adviser, and track SDO Director
                  &amp; Presidential approval.
                  approval and SDO Director acknowledgment.
                </p>
                <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => {
                      resetEditor();
                      setActiveTab('create');
                    }}
                  >
                    Create New Consent Form
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setActiveTab('my-forms')}
                  >
                    View My Consent Forms
                  </button>
                </div>
              </div>
            </>
          )}

          {activeTab === 'create' && (
            <div className="card">
              <div className="card-header">
                <div>
                  <h2 className="card-title">
                    {editingFormId
                      ? editingFormStatus === 'REJECTED'
                        ? 'Revise & Resubmit Consent Form'
                        : 'Edit Draft Consent Form'
                      : 'Create Consent Form'}
                  </h2>
                  <p className="form-hint" style={{ margin: '4px 0 0' }}>
                    Complete the activity details, assign authorized students or sections, and save as a
                    draft or sign &amp; submit to the SDO Director.
                  </p>
                </div>
                {editingFormId && (
                  <button type="button" className="btn btn-outline btn-sm" onClick={resetEditor}>
                    New Blank Form
                  </button>
                )}
              </div>

              {editingFormStatus === 'REJECTED' && editingRejectionComment && (
                <div className="alert alert-error">
                  <strong>Rejection Remarks:</strong> {editingRejectionComment}
                </div>
              )}

              <form onSubmit={handleSaveDraft}>
                <div className="form-grid-2">
                  <div className="form-group">
                    <label className="form-label" htmlFor="activityTitle">Activity Title *</label>
                    <input
                      id="activityTitle"
                      className="form-input"
                      value={formState.activityTitle}
                      onChange={(e) => setFormState({ ...formState, activityTitle: e.target.value })}
                      placeholder="e.g., CCS Annual Tech Summit"
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="departmentCollege">Department / College *</label>
                    <select
                      id="departmentCollege"
                      className="form-input"
                      value={formState.departmentCollege}
                      onChange={(e) => setFormState({ ...formState, departmentCollege: e.target.value })}
                      required
                    >
                      <option value="">-- Select Department / College --</option>
                      {DEPARTMENT_COLLEGE_OPTIONS.map((dept) => (
                        <option key={dept} value={dept}>
                          {dept}
                        </option>
                      ))}
                      {formState.departmentCollege &&
                        !DEPARTMENT_COLLEGE_OPTIONS.includes(formState.departmentCollege) && (
                          <option value={formState.departmentCollege}>
                            {formState.departmentCollege}
                          </option>
                        )}
                    </select>
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="adviserName">Adviser Name *</label>
                    <input
                      id="adviserName"
                      className="form-input"
                      value={formState.adviserName}
                      onChange={(e) => setFormState({ ...formState, adviserName: e.target.value })}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="facultyInCharge">Faculty-in-Charge *</label>
                    <input
                      id="facultyInCharge"
                      className="form-input"
                      value={formState.facultyInCharge}
                      onChange={(e) => setFormState({ ...formState, facultyInCharge: e.target.value })}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="activityDate">Activity Date *</label>
                    <input
                      id="activityDate"
                      type="date"
                      className="form-input"
                      value={formState.activityDate}
                      onChange={(e) => setFormState({ ...formState, activityDate: e.target.value })}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="activityTime">Activity Time *</label>
                    <input
                      id="activityTime"
                      className="form-input"
                      value={formState.activityTime}
                      onChange={(e) => setFormState({ ...formState, activityTime: e.target.value })}
                      placeholder="e.g., 8:00 AM - 4:00 PM"
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="venue">Venue *</label>
                    <input
                      id="venue"
                      className="form-input"
                      value={formState.venue}
                      onChange={(e) => setFormState({ ...formState, venue: e.target.value })}
                      placeholder="e.g., UA Auditorium"
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="attire">Required Attire *</label>
                    <input
                      id="attire"
                      className="form-input"
                      value={formState.attire}
                      onChange={(e) => setFormState({ ...formState, attire: e.target.value })}
                      placeholder="e.g., Official UA Uniform"
                      required
                    />
                  </div>
                </div>

                <div className="form-group">
                  <label className="form-label" htmlFor="activityDescription">Activity Description *</label>
                  <textarea
                    id="activityDescription"
                    className="form-input"
                    rows={4}
                    value={formState.activityDescription}
                    onChange={(e) => setFormState({ ...formState, activityDescription: e.target.value })}
                    placeholder="Describe the purpose, itinerary, and safety reminders for parents..."
                    required
                  />
                </div>

                <div className="form-grid-2" style={{ marginTop: 12 }}>
                  <div>
                    <span className="form-label">Assign by Academic Section</span>
                    <div className="checkbox-list-box">
                      {sections.length === 0 ? (
                        <span className="form-hint">No active sections available.</span>
                      ) : (
                        sections.map((sec) => (
                          <label key={sec.id} className="checkbox-item">
                            <input
                              type="checkbox"
                              checked={formState.sectionIds.includes(sec.id)}
                              onChange={() => toggleSection(sec.id)}
                            />
                            <span>
                              {sec.departmentCollege} &bull; {sec.yearLevel} - {sec.sectionName}
                            </span>
                          </label>
                        ))
                      )}
                    </div>
                    <span className="form-hint">
                      Checking a section automatically includes all its authorized students.
                    </span>
                  </div>

                  <div>
                    <span className="form-label">
                      Assign Individual Students ({resolvedStudentCount} total selected)
                    </span>
                    <input
                      type="text"
                      className="form-input"
                      style={{ marginBottom: 8 }}
                      placeholder="Search by student number, name, or section..."
                      value={studentSearch}
                      onChange={(e) => setStudentSearch(e.target.value)}
                    />
                    <div className="checkbox-list-box">
                      {filteredStudents.length === 0 ? (
                        <span className="form-hint">No matching authorized students found.</span>
                      ) : (
                        filteredStudents.map((stu) => (
                          <label key={stu.studentId} className="checkbox-item">
                            <input
                              type="checkbox"
                              checked={formState.studentIds.includes(stu.studentId)}
                              onChange={() => toggleStudent(stu.studentId)}
                            />
                            <span>
                              {stu.studentNumber} &mdash; {stu.fullName} ({stu.yearLevel} - {stu.sectionName})
                            </span>
                          </label>
                        ))
                      )}
                    </div>
                  </div>
                </div>

                <div style={{ marginTop: 18 }}>
                  <SignaturePad
                    label="Faculty / Adviser Electronic Signature (required to submit)"
                    value={signatureDataUrl}
                    onChange={setSignatureDataUrl}
                  />
                </div>

                <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginTop: 16 }}>
                  <button
                    type="submit"
                    className="btn btn-outline"
                    disabled={savingDraft || submittingForm}
                  >
                    {savingDraft
                      ? 'Saving...'
                      : editingFormId
                        ? 'Save Changes'
                        : 'Save as Draft'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-primary"
                    disabled={savingDraft || submittingForm}
                    onClick={requestSubmitConfirmation}
                  >
                    {submittingForm
                      ? 'Submitting...'
                      : editingFormStatus === 'REJECTED'
                        ? 'Sign & Resubmit to SDO Director'
                        : 'Sign & Submit to SDO Director'}
                  </button>
                </div>
              </form>
            </div>
          )}

          {isFormListTab && (
            <>
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    {NAV_ITEMS.find((i) => i.key === activeTab)?.label || 'Consent Forms'}
                  </h2>
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => {
                      resetEditor();
                      setActiveTab('create');
                    }}
                  >
                    + New Consent Form
                  </button>
                </div>

                <div className="table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Control No.</th>
                        <th>Activity Title</th>
                        <th>Date</th>
                        <th>Students</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredForms.length === 0 ? (
                        <tr>
                          <td colSpan={6}>No consent forms in this category.</td>
                        </tr>
                      ) : (
                        filteredForms.map((form) => (
                          <tr key={form.id}>
                            <td><strong>{form.controlNumber}</strong></td>
                            <td>{form.activityTitle}</td>
                            <td>{form.activityDate}</td>
                            <td>{form.assignedStudents?.length || 0}</td>
                            <td>
                              <span className={`badge ${getStatusBadgeClass(form.status)}`}>
                                {form.status}
                              </span>
                            </td>
                            <td>
                              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  onClick={() => setSelectedForm(form)}
                                >
                                  View
                                </button>
                                {(form.status === 'DRAFT' || form.status === 'REJECTED') && (
                                  <button
                                    type="button"
                                    className="btn btn-secondary btn-sm"
                                    onClick={() => handleStartEdit(form)}
                                  >
                                    {form.status === 'REJECTED' ? 'Revise & Resubmit' : 'Edit / Submit'}
                                  </button>
                                )}
                                {(form.status === 'APPROVED_FOR_PARENTS' || form.status === 'CLOSED') && (
                                  <>
                                    <button
                                      type="button"
                                      className="btn btn-outline btn-sm"
                                      onClick={() =>
                                        previewConsentFormPdf('/faculty', form.id).catch((err) =>
                                          setError(extractApiError(err, 'Unable to preview PDF.'))
                                        )
                                      }
                                    >
                                      Preview
                                    </button>
                                    <button
                                      type="button"
                                      className="btn btn-outline btn-sm"
                                      onClick={() =>
                                        downloadConsentFormPdf('/faculty', form.id).catch((err) =>
                                          setError(extractApiError(err, 'Unable to download PDF.'))
                                        )
                                      }
                                    >
                                      PDF
                                    </button>
                                  </>
                                )}
                                {form.status === 'APPROVED_FOR_PARENTS' && (
                                  <button
                                    type="button"
                                    className="btn btn-danger btn-sm"
                                    onClick={() => setClosingFormTarget(form)}
                                  >
                                    Close
                                  </button>
                                )}
                              </div>
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>

              {selectedForm && (
                <ConsentFormDetailsCard
                  form={selectedForm}
                  onClose={() => setSelectedForm(null)}
                />
              )}
            </>
          )}

          {activeTab === 'responses' && (
            <>
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Student &amp; Parent Consent Responses</h2>
                </div>
                <div className="table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Control No.</th>
                        <th>Activity Title</th>
                        <th>Date</th>
                        <th>Assigned</th>
                        <th>Submitted</th>
                        <th>Pending</th>
                        <th>Allowed</th>
                        <th>Not Allowed</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {responseSummaries.length === 0 ? (
                        <tr>
                          <td colSpan={9}>
                            No approved consent forms released to students yet.
                          </td>
                        </tr>
                      ) : (
                        responseSummaries.map((summary) => (
                          <tr key={summary.formId}>
                            <td><strong>{summary.controlNumber}</strong></td>
                            <td>{summary.activityTitle}</td>
                            <td>{summary.activityDate}</td>
                            <td>{summary.totalAssigned}</td>
                            <td>{summary.submittedCount}</td>
                            <td>{summary.pendingCount}</td>
                            <td>
                              <span className="badge badge-success">{summary.allowedCount}</span>
                            </td>
                            <td>
                              <span className="badge badge-danger">{summary.notAllowedCount}</span>
                            </td>
                            <td>
                              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm"
                                  onClick={() => {
                                    setSelectedResponseForm(summary);
                                    setResponseFilter('ALL');
                                  }}
                                >
                                  Inspect
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  onClick={() =>
                                    previewConsentFormPdf('/faculty', summary.formId).catch((err) =>
                                      setError(extractApiError(err, 'Unable to preview PDF.'))
                                    )
                                  }
                                >
                                  Preview PDF
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  onClick={() =>
                                    downloadConsentFormPdf('/faculty', summary.formId).catch((err) =>
                                      setError(extractApiError(err, 'Unable to download PDF.'))
                                    )
                                  }
                                >
                                  Form PDF
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>

              {selectedResponseForm && (
                <div className="card">
                  <div className="card-header">
                    <div>
                      <h3 className="card-title">
                        {selectedResponseForm.activityTitle} ({selectedResponseForm.controlNumber})
                      </h3>
                      <p className="form-hint" style={{ margin: '4px 0 0' }}>
                        Submitted: {selectedResponseForm.submittedCount} / {selectedResponseForm.totalAssigned}
                      </p>
                    </div>
                    <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() =>
                          exportToCsv(
                            `responses-${selectedResponseForm.controlNumber}.csv`,
                            ['Student Number', 'Student Name', 'Section', 'Student Signed', 'Parent Decision', 'Parent / Guardian', 'Submitted At'],
                            (selectedResponseForm.responses || []).map((r) => [
                              r.studentNumber,
                              r.studentName,
                              r.sectionLabel,
                              r.studentSigned ? 'YES' : 'NO',
                              r.submitted ? r.decision : 'PENDING',
                              r.parentPrintedName || '',
                              r.submittedAt ? new Date(r.submittedAt).toLocaleString() : '',
                            ])
                          )
                        }
                      >
                        Export CSV
                      </button>
                      <select
                        className="form-select"
                        style={{ width: 'auto' }}
                        value={responseFilter}
                        onChange={(e) => setResponseFilter(e.target.value)}
                      >
                        <option value="ALL">All Students</option>
                        <option value="SUBMITTED">Submitted</option>
                        <option value="PENDING">Pending</option>
                        <option value="ALLOWED">Allowed</option>
                        <option value="NOT_ALLOWED">Not Allowed</option>
                      </select>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => setSelectedResponseForm(null)}
                      >
                        Close
                      </button>
                    </div>
                  </div>

                  <div className="table-wrapper">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Student No.</th>
                          <th>Student Name</th>
                          <th>Section</th>
                          <th>Student Sig</th>
                          <th>Parent Decision</th>
                          <th>Parent / Guardian</th>
                          <th>Submitted At</th>
                          <th>PDF</th>
                        </tr>
                      </thead>
                      <tbody>
                        {(selectedResponseForm.responses || [])
                          .filter((r) => {
                            if (responseFilter === 'SUBMITTED') return r.submitted;
                            if (responseFilter === 'PENDING') return !r.submitted;
                            if (responseFilter === 'ALLOWED') return r.decision === 'ALLOWED';
                            if (responseFilter === 'NOT_ALLOWED') return r.decision === 'NOT_ALLOWED';
                            return true;
                          })
                          .map((r) => (
                            <tr key={r.studentId}>
                              <td>{r.studentNumber}</td>
                              <td>{r.studentName}</td>
                              <td>{r.sectionLabel}</td>
                              <td>
                                {r.studentSigned ? (
                                  <span className="badge badge-success">SIGNED</span>
                                ) : (
                                  <span className="badge badge-warning">PENDING</span>
                                )}
                              </td>
                              <td>
                                {r.submitted ? (
                                  <span className={`badge ${getStatusBadgeClass(r.decision)}`}>
                                    {r.decision.replace('_', ' ')}
                                  </span>
                                ) : (
                                  <span className="badge badge-warning">PENDING</span>
                                )}
                              </td>
                              <td>{r.parentPrintedName || '—'}</td>
                              <td>
                                {r.submittedAt ? new Date(r.submittedAt).toLocaleString() : '—'}
                              </td>
                              <td>
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  onClick={() =>
                                    downloadConsentFormPdf(
                                      '/faculty',
                                      selectedResponseForm.formId,
                                      r.studentId
                                    ).catch((err) =>
                                      setError(extractApiError(err, 'Unable to download student PDF.'))
                                    )
                                  }
                                >
                                  Slip PDF
                                </button>
                              </td>
                            </tr>
                          ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </>
          )}

          {activeTab === 'profile' && <ProfileSection user={user} />}
        </>
      )}

      <ConfirmDialog
        open={confirmSubmitOpen}
        title="Submit Consent Form to SDO Director"
        message={`Sign and submit "${formState.activityTitle.trim()}" (${resolvedStudentCount} assigned student${resolvedStudentCount === 1 ? '' : 's'}) for SDO Director review?`}
        confirmLabel="Yes, Sign & Submit"
        busy={submittingForm}
        onConfirm={handleSubmitToPresident}
        onCancel={() => setConfirmSubmitOpen(false)}
      />

      <ConfirmDialog
        open={Boolean(closingFormTarget)}
        title="Close Consent Form"
        message={`Close "${closingFormTarget?.activityTitle}" (${closingFormTarget?.controlNumber})? Students and parents will no longer be able to submit new signatures or responses.`}
        confirmLabel="Yes, Close Form"
        variant="danger"
        busy={closingFormBusy}
        onConfirm={handleConfirmCloseForm}
        onCancel={() => setClosingFormTarget(null)}
      />
    </DashboardLayout>
  );
}
