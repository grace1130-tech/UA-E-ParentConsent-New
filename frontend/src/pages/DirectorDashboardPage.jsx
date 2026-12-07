import { useCallback, useEffect, useMemo, useState } from 'react';
import AlertMessage from '../components/AlertMessage';
import ConfirmDialog from '../components/ConfirmDialog';
import ConsentFormDetailsCard from '../components/ConsentFormDetailsCard';
import ProfileSection from '../components/ProfileSection';
import SignaturePad from '../components/SignaturePad';
import { useAuth } from '../context/AuthContext';
import DashboardLayout from '../layouts/DashboardLayout';
import {
  acknowledgeConsentFormAsDirector,
  closeConsentForm,
  downloadConsentFormPdf,
  fetchDirectorAuditLogs,
  fetchDirectorConsentForms,
  fetchDirectorReportsSummary,
  previewConsentFormPdf,
  submitDirectorDecision,
} from '../services/consentService';
import {
  createFacultyAccount,
  createSection,
  createStudentRecord,
  fetchDirectorOverview,
  fetchFacultyList,
  fetchSections,
  fetchStudentRecords,
  resendFacultyOtp,
  updateManagedAccountStatus,
} from '../services/directorService';
import { exportToCsv } from '../utils/csvUtils';
import { extractApiError, getStatusBadgeClass, validatePasswordStrength } from '../utils/roleUtils';

const NAV_ITEMS = [
  { key: 'overview', label: 'Dashboard Overview' },
  { key: 'students', label: 'Student Management' },
  { key: 'faculty', label: 'Faculty Management' },
  { key: 'monitoring', label: 'Consent Form Monitoring' },
  { key: 'approved', label: 'Approved Forms' },
  { key: 'rejected', label: 'Rejected Forms' },
  { key: 'parent-consent', label: 'Parent Consent Monitoring' },
  { key: 'reports', label: 'Reports & Audit Logs' },
  { key: 'profile', label: 'Profile' },
];

export default function DirectorDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');
  const [overview, setOverview] = useState(null);
  const [facultyList, setFacultyList] = useState([]);
  const [sections, setSections] = useState([]);
  const [students, setStudents] = useState([]);
  const [consentForms, setConsentForms] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [selectedForm, setSelectedForm] = useState(null);
  const [directorSignerName, setDirectorSignerName] = useState(user?.fullName || '');
  const [directorSignatureDataUrl, setDirectorSignatureDataUrl] = useState('');
  const [directorComments, setDirectorComments] = useState('');
  const [acknowledgingForm, setAcknowledgingForm] = useState(false);
  const [pendingDirectorDecision, setPendingDirectorDecision] = useState(null);

  const [reportsSummary, setReportsSummary] = useState(null);
  const [auditLogs, setAuditLogs] = useState([]);
  const [auditActionFilter, setAuditActionFilter] = useState('');
  const [auditSearch, setAuditSearch] = useState('');
  const [auditPage, setAuditPage] = useState(1);
  const [studentSearch, setStudentSearch] = useState('');
  const [studentPage, setStudentPage] = useState(1);
  const [selectedMonitorForm, setSelectedMonitorForm] = useState(null);
  const [monitorResponseFilter, setMonitorResponseFilter] = useState('ALL');
  const [resendingFacultyId, setResendingFacultyId] = useState(null);
  const [closingFormTarget, setClosingFormTarget] = useState(null);
  const [closingFormBusy, setClosingFormBusy] = useState(false);

  const [facultyForm, setFacultyForm] = useState({
    fullName: '',
    email: '',
    employeeId: '',
    departmentCollege: '',
    designation: 'Faculty Adviser',
    initialPassword: '',
  });
  const [submittingFaculty, setSubmittingFaculty] = useState(false);

  const [sectionForm, setSectionForm] = useState({
    departmentCollege: '',
    program: '',
    yearLevel: '',
    sectionName: '',
    academicYear: '2026-2027',
  });
  const [submittingSection, setSubmittingSection] = useState(false);

  const [studentForm, setStudentForm] = useState({
    studentNumber: '',
    officialEmail: '',
    firstName: '',
    middleName: '',
    lastName: '',
    sectionId: '',
    departmentCollege: '',
  });
  const [submittingStudent, setSubmittingStudent] = useState(false);

  const loadDirectorData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [
        overviewData,
        facultyData,
        sectionData,
        studentData,
        consentData,
        reportsData,
        auditData,
      ] = await Promise.all([
        fetchDirectorOverview(),
        fetchFacultyList(),
        fetchSections(),
        fetchStudentRecords(),
        fetchDirectorConsentForms(),
        fetchDirectorReportsSummary(),
        fetchDirectorAuditLogs(),
      ]);
      setOverview(overviewData);
      setDirectorSignerName((prev) => prev || overviewData?.fullName || user?.fullName || '');
      setFacultyList(facultyData);
      setSections(sectionData);
      setStudents(studentData);
      setConsentForms(consentData);
      setReportsSummary(reportsData);
      setAuditLogs(auditData);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load Director dashboard data.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDirectorData();
  }, [loadDirectorData]);

  const handleCreateFaculty = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');

    const pwError = validatePasswordStrength(facultyForm.initialPassword);
    if (pwError) {
      setError(pwError);
      return;
    }

    setSubmittingFaculty(true);
    try {
      const created = await createFacultyAccount(facultyForm);
      setFeedback(`Faculty account created for ${created.email}. They can now log in immediately.`);
      setFacultyForm({
        fullName: '',
        email: '',
        employeeId: '',
        departmentCollege: '',
        designation: 'Faculty Adviser',
        initialPassword: '',
      });
      await loadDirectorData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to create Faculty account.'));
    } finally {
      setSubmittingFaculty(false);
    }
  };

  const handleCreateSection = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    setSubmittingSection(true);
    try {
      const created = await createSection(sectionForm);
      setFeedback(`Section ${created.sectionName} (${created.yearLevel}) created.`);
      setSectionForm({
        departmentCollege: '',
        program: '',
        yearLevel: '',
        sectionName: '',
        academicYear: '2026-2027',
      });
      await loadDirectorData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to create academic section.'));
    } finally {
      setSubmittingSection(false);
    }
  };

  const handleCreateStudentRecord = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');

    if (!studentForm.sectionId) {
      setError('Please select an academic section for the student.');
      return;
    }

    setSubmittingStudent(true);
    try {
      const created = await createStudentRecord({
        ...studentForm,
        sectionId: Number(studentForm.sectionId),
      });
      setFeedback(`Authorized student record added for ${created.fullName} (${created.studentNumber}).`);
      setStudentForm({
        studentNumber: '',
        officialEmail: '',
        firstName: '',
        middleName: '',
        lastName: '',
        sectionId: '',
        departmentCollege: '',
      });
      await loadDirectorData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to create authorized student record.'));
    } finally {
      setSubmittingStudent(false);
    }
  };

  const handleToggleAccountStatus = async (userId, currentStatus) => {
    setError('');
    setFeedback('');
    const nextStatus = currentStatus === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    try {
      const updated = await updateManagedAccountStatus(userId, nextStatus);
      setFeedback(`Account ${updated.email} updated to ${updated.accountStatus}.`);
      await loadDirectorData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update account status.'));
    }
  };

  const handleResendFacultyOtp = async (userId) => {
    setError('');
    setFeedback('');
    setResendingFacultyId(userId);
    try {
      const res = await resendFacultyOtp(userId);
      setFeedback(res.message);
    } catch (err) {
      setError(extractApiError(err, 'Unable to resend verification OTP.'));
    } finally {
      setResendingFacultyId(null);
    }
  };

  const handleConfirmCloseForm = async () => {
    if (!closingFormTarget) return;
    setClosingFormBusy(true);
    setError('');
    setFeedback('');
    try {
      const closed = await closeConsentForm('/director', closingFormTarget.id);
      setFeedback(`Consent form ${closed.controlNumber} has been closed.`);
      setClosingFormTarget(null);
      if (selectedForm?.id === closed.id) setSelectedForm(closed);
      await loadDirectorData();
    } catch (err) {
      setClosingFormTarget(null);
      setError(extractApiError(err, 'Unable to close consent form.'));
    } finally {
      setClosingFormBusy(false);
    }
  };

  const PAGE_SIZE = 10;

  const filteredStudents = useMemo(() => {
    const q = studentSearch.trim().toLowerCase();
    if (!q) return students;
    return students.filter(
      (s) =>
        s.studentNumber?.toLowerCase().includes(q) ||
        s.fullName?.toLowerCase().includes(q) ||
        s.officialEmail?.toLowerCase().includes(q) ||
        s.sectionName?.toLowerCase().includes(q)
    );
  }, [students, studentSearch]);

  const totalStudentPages = Math.max(1, Math.ceil(filteredStudents.length / PAGE_SIZE));
  const pagedStudents = useMemo(() => {
    const safePage = Math.min(studentPage, totalStudentPages);
    const start = (safePage - 1) * PAGE_SIZE;
    return filteredStudents.slice(start, start + PAGE_SIZE);
  }, [filteredStudents, studentPage, totalStudentPages]);

  const filteredAuditLogs = useMemo(() => {
    const q = auditSearch.trim().toLowerCase();
    if (!q) return auditLogs;
    return auditLogs.filter(
      (l) =>
        l.actorEmail?.toLowerCase().includes(q) ||
        l.details?.toLowerCase().includes(q) ||
        l.actionType?.toLowerCase().includes(q) ||
        l.ipAddress?.toLowerCase().includes(q)
    );
  }, [auditLogs, auditSearch]);

  const totalAuditPages = Math.max(1, Math.ceil(filteredAuditLogs.length / PAGE_SIZE));
  const pagedAuditLogs = useMemo(() => {
    const safePage = Math.min(auditPage, totalAuditPages);
    const start = (safePage - 1) * PAGE_SIZE;
    return filteredAuditLogs.slice(start, start + PAGE_SIZE);
  }, [filteredAuditLogs, auditPage, totalAuditPages]);

  const pendingDirectorCount = useMemo(
    () => consentForms.filter((f) => f.status === 'PENDING_DIRECTOR').length,
    [consentForms]
  );

  const visibleConsentForms = useMemo(() => {
    if (activeTab === 'approved') {
      return consentForms.filter(
        (f) =>
          f.status === 'PENDING_PRESIDENT' ||
          f.status === 'APPROVED_FOR_PARENTS' ||
          f.status === 'CLOSED'
      );
    }
    if (activeTab === 'rejected') {
      return consentForms.filter((f) => f.status === 'REJECTED');
    }
    return consentForms;
  }, [consentForms, activeTab]);

  const handleSelectConsentForm = (form) => {
    setError('');
    setFeedback('');
    setSelectedForm(form);
    setDirectorSignerName((prev) => prev || overview?.fullName || user?.fullName || '');
    setDirectorSignatureDataUrl('');
    setDirectorComments('');
  };

  const requestDirectorDecisionConfirm = (approved) => {
    if (!selectedForm) return;
    setError('');
    setFeedback('');

    const trimmedComments = directorComments.trim();
    const trimmedSignerName = directorSignerName.trim();
    if (approved && !trimmedSignerName) {
      setError('Please enter your name to be displayed on the PDF.');
      return;
    }
    if (approved && !directorSignatureDataUrl) {
      setError('Your electronic signature is required to record the "Noted by" acknowledgment.');
      return;
    }
    if (!approved && !trimmedComments) {
      setError('Rejection comments are required when returning a consent form to Faculty.');
      return;
    }
    setPendingDirectorDecision(approved);
  };

  const handleDirectorDecision = async () => {
    if (!selectedForm || pendingDirectorDecision === null) return;
    const approved = pendingDirectorDecision;
    const trimmedComments = directorComments.trim();
    const trimmedSignerName = directorSignerName.trim();

    setAcknowledgingForm(true);
    try {
      const updated = approved
        ? await acknowledgeConsentFormAsDirector(selectedForm.id, {
            approved: true,
            signerName: trimmedSignerName,
            signatureDataUrl: directorSignatureDataUrl,
            comments: trimmedComments || null,
          })
        : await submitDirectorDecision(selectedForm.id, {
            approved: false,
            comments: trimmedComments,
          });
      setFeedback(
        approved
          ? `Consent form ${updated.controlNumber} has been acknowledged ("Noted by" SDO Director) and forwarded to the University President for final approval.`
          : `Consent form ${updated.controlNumber} rejected and returned to Faculty for revision.`
      );
      setSelectedForm(updated);
      setDirectorSignatureDataUrl('');
      setDirectorComments('');
      setPendingDirectorDecision(null);
      await loadDirectorData();
    } catch (err) {
      setPendingDirectorDecision(null);
      setError(extractApiError(err, 'Unable to submit Director decision.'));
    } finally {
      setAcknowledgingForm(false);
    }
  };

  return (
    <DashboardLayout
      title={overview?.dashboard || 'Director Dashboard'}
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

      {loading && (
        <div className="card">
          <div className="loading-inline">
            <div className="spinner-sm" />
            <span>Loading Director workspace...</span>
          </div>
        </div>
      )}

      {!loading && activeTab === 'overview' && (
        <>
          <div className="stats-grid">
            <div className="stat-card">
              <div className="stat-label">Authorized Faculty Accounts</div>
              <div className="stat-value">{facultyList.length}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Authorized Student Records</div>
              <div className="stat-value">{students.length}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Active Academic Sections</div>
              <div className="stat-value">{sections.length}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Verified Student Accounts</div>
              <div className="stat-value">{students.filter((s) => s.emailVerified).length}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Awaiting SDO &ldquo;Noted by&rdquo;</div>
              <div className="stat-value">{pendingDirectorCount}</div>
            </div>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Student Discipline Office Control Center</h2>
              <span className="badge badge-info">{overview?.role || user?.role}</span>
            </div>
            <p style={{ margin: '0 0 14px', color: 'var(--ua-text-muted)' }}>
              Manage authorized student records, academic sections, and Faculty accounts, and
              provide the SDO Director &ldquo;Noted by&rdquo; electronic acknowledgment for
              University President-approved consent forms.
            </p>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setActiveTab('monitoring')}
            >
              Open Consent Form Monitoring ({pendingDirectorCount} Pending Acknowledgment)
            </button>
          </div>
        </>
      )}

      {!loading && activeTab === 'faculty' && (
        <>
          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Create Faculty / Adviser Account</h2>
            </div>
            <form onSubmit={handleCreateFaculty}>
              <div className="form-grid-2">
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-name">Full Name</label>
                  <input
                    id="fac-name"
                    type="text"
                    className="form-input"
                    value={facultyForm.fullName}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, fullName: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-email">Official University Email</label>
                  <input
                    id="fac-email"
                    type="email"
                    className="form-input"
                    placeholder="faculty@ua.edu.ph"
                    value={facultyForm.email}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, email: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-empid">Employee ID</label>
                  <input
                    id="fac-empid"
                    type="text"
                    className="form-input"
                    value={facultyForm.employeeId}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, employeeId: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-dept">Department / College</label>
                  <input
                    id="fac-dept"
                    type="text"
                    className="form-input"
                    value={facultyForm.departmentCollege}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, departmentCollege: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-desig">Designation</label>
                  <input
                    id="fac-desig"
                    type="text"
                    className="form-input"
                    value={facultyForm.designation}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, designation: e.target.value }))}
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="fac-pass">Temporary Initial Password</label>
                  <input
                    id="fac-pass"
                    type="password"
                    className="form-input"
                    placeholder="8+ chars with A-Z, a-z, 0-9"
                    value={facultyForm.initialPassword}
                    onChange={(e) => setFacultyForm((p) => ({ ...p, initialPassword: e.target.value }))}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn btn-primary" disabled={submittingFaculty}>
                {submittingFaculty ? 'Creating Faculty Account...' : 'Create Faculty Account'}
              </button>
            </form>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Faculty Accounts</h2>
            </div>
            <div className="table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Employee ID</th>
                    <th>Full Name</th>
                    <th>Email</th>
                    <th>Department</th>
                    <th>Email Verified</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {facultyList.length === 0 ? (
                    <tr>
                      <td colSpan={7}>No faculty accounts created yet.</td>
                    </tr>
                  ) : (
                    facultyList.map((f) => (
                      <tr key={f.facultyId}>
                        <td>{f.employeeId}</td>
                        <td>{f.fullName}</td>
                        <td>{f.email}</td>
                        <td>{f.departmentCollege}</td>
                        <td>{f.emailVerified ? 'Yes' : 'No'}</td>
                        <td>
                          <span className={`badge ${getStatusBadgeClass(f.accountStatus)}`}>
                            {f.accountStatus}
                          </span>
                        </td>
                        <td>
                          {f.emailVerified ? (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => handleToggleAccountStatus(f.userId, f.accountStatus)}
                            >
                              {f.accountStatus === 'ACTIVE' ? 'Suspend' : 'Activate'}
                            </button>
                          ) : (
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              disabled={resendingFacultyId === f.userId}
                              onClick={() => handleResendFacultyOtp(f.userId)}
                            >
                              {resendingFacultyId === f.userId ? 'Sending...' : 'Resend OTP'}
                            </button>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      {!loading && activeTab === 'students' && (
        <>
          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Add Academic Section</h2>
            </div>
            <form onSubmit={handleCreateSection}>
              <div className="form-grid-2">
                <div className="form-group">
                  <label className="form-label" htmlFor="sec-dept">Department / College</label>
                  <input
                    id="sec-dept"
                    type="text"
                    className="form-input"
                    placeholder="e.g. College of Computing Studies"
                    value={sectionForm.departmentCollege}
                    onChange={(e) => setSectionForm((p) => ({ ...p, departmentCollege: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="sec-program">Program</label>
                  <input
                    id="sec-program"
                    type="text"
                    className="form-input"
                    placeholder="e.g. BSIT"
                    value={sectionForm.program}
                    onChange={(e) => setSectionForm((p) => ({ ...p, program: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="sec-year">Year Level</label>
                  <input
                    id="sec-year"
                    type="text"
                    className="form-input"
                    placeholder="e.g. 3rd Year"
                    value={sectionForm.yearLevel}
                    onChange={(e) => setSectionForm((p) => ({ ...p, yearLevel: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="sec-name">Section Name</label>
                  <input
                    id="sec-name"
                    type="text"
                    className="form-input"
                    placeholder="e.g. IT-3A"
                    value={sectionForm.sectionName}
                    onChange={(e) => setSectionForm((p) => ({ ...p, sectionName: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="sec-ay">Academic Year</label>
                  <input
                    id="sec-ay"
                    type="text"
                    className="form-input"
                    value={sectionForm.academicYear}
                    onChange={(e) => setSectionForm((p) => ({ ...p, academicYear: e.target.value }))}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn btn-secondary" disabled={submittingSection}>
                {submittingSection ? 'Saving Section...' : 'Add Section'}
              </button>
            </form>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Authorize Student Record</h2>
            </div>
            <form onSubmit={handleCreateStudentRecord}>
              <div className="form-grid-2">
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-num">Student Number</label>
                  <input
                    id="stu-num"
                    type="text"
                    className="form-input"
                    value={studentForm.studentNumber}
                    onChange={(e) => setStudentForm((p) => ({ ...p, studentNumber: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-email">Official University Email</label>
                  <input
                    id="stu-email"
                    type="email"
                    className="form-input"
                    placeholder="student@ua.edu.ph"
                    value={studentForm.officialEmail}
                    onChange={(e) => setStudentForm((p) => ({ ...p, officialEmail: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-fname">First Name</label>
                  <input
                    id="stu-fname"
                    type="text"
                    className="form-input"
                    value={studentForm.firstName}
                    onChange={(e) => setStudentForm((p) => ({ ...p, firstName: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-mname">Middle Name (Optional)</label>
                  <input
                    id="stu-mname"
                    type="text"
                    className="form-input"
                    value={studentForm.middleName}
                    onChange={(e) => setStudentForm((p) => ({ ...p, middleName: e.target.value }))}
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-lname">Last Name</label>
                  <input
                    id="stu-lname"
                    type="text"
                    className="form-input"
                    value={studentForm.lastName}
                    onChange={(e) => setStudentForm((p) => ({ ...p, lastName: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-section">Academic Section</label>
                  <select
                    id="stu-section"
                    className="form-select"
                    value={studentForm.sectionId}
                    onChange={(e) => setStudentForm((p) => ({ ...p, sectionId: e.target.value }))}
                    required
                  >
                    <option value="">Select section...</option>
                    {sections.map((sec) => (
                      <option key={sec.id} value={sec.id}>
                        {sec.departmentCollege} - {sec.yearLevel} {sec.sectionName} ({sec.academicYear})
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="stu-dept">Department / College</label>
                  <input
                    id="stu-dept"
                    type="text"
                    className="form-input"
                    value={studentForm.departmentCollege}
                    onChange={(e) => setStudentForm((p) => ({ ...p, departmentCollege: e.target.value }))}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn btn-primary" disabled={submittingStudent}>
                {submittingStudent ? 'Adding Student Record...' : 'Add Authorized Student'}
              </button>
            </form>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Authorized Student Records ({filteredStudents.length})</h2>
              <input
                type="text"
                className="form-input"
                style={{ maxWidth: 280 }}
                placeholder="Search student no., name, email..."
                value={studentSearch}
                onChange={(e) => {
                  setStudentSearch(e.target.value);
                  setStudentPage(1);
                }}
              />
            </div>
            <div className="table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Student Number</th>
                    <th>Full Name</th>
                    <th>Official Email</th>
                    <th>Year &amp; Section</th>
                    <th>Account Claimed</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {pagedStudents.length === 0 ? (
                    <tr>
                      <td colSpan={7}>No authorized student records match your search.</td>
                    </tr>
                  ) : (
                    pagedStudents.map((s) => (
                      <tr key={s.studentId}>
                        <td>{s.studentNumber}</td>
                        <td>{s.fullName}</td>
                        <td>{s.officialEmail}</td>
                        <td>{s.yearLevel} - {s.sectionName}</td>
                        <td>{s.accountClaimed ? 'Yes' : 'Not yet'}</td>
                        <td>
                          {s.accountStatus ? (
                            <span className={`badge ${getStatusBadgeClass(s.accountStatus)}`}>
                              {s.accountStatus}
                            </span>
                          ) : (
                            <span className="badge badge-info">Unclaimed</span>
                          )}
                        </td>
                        <td>
                          {s.userId && s.emailVerified && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => handleToggleAccountStatus(s.userId, s.accountStatus)}
                            >
                              {s.accountStatus === 'ACTIVE' ? 'Suspend' : 'Activate'}
                            </button>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
            {totalStudentPages > 1 && (
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 12 }}>
                <span className="form-hint">Page {Math.min(studentPage, totalStudentPages)} of {totalStudentPages}</span>
                <div style={{ display: 'flex', gap: 8 }}>
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    disabled={studentPage <= 1}
                    onClick={() => setStudentPage((p) => Math.max(1, p - 1))}
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    disabled={studentPage >= totalStudentPages}
                    onClick={() => setStudentPage((p) => Math.min(totalStudentPages, p + 1))}
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        </>
      )}

      {!loading &&
        (activeTab === 'monitoring' ||
          activeTab === 'approved' ||
          activeTab === 'rejected') && (
          <>
            <div className="card">
              <div className="card-header">
                <h2 className="card-title">
                  {activeTab === 'monitoring'
                    ? 'Consent Form Monitoring & SDO Acknowledgment'
                    : activeTab === 'approved'
                      ? 'Approved & Acknowledged Consent Forms'
                      : 'Rejected Consent Forms'}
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
                      <th>Noted Date</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {visibleConsentForms.length === 0 ? (
                      <tr>
                        <td colSpan={8}>No consent forms found in this category.</td>
                      </tr>
                    ) : (
                      visibleConsentForms.map((form) => (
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
                            {form.directorNotedAt
                              ? new Date(form.directorNotedAt).toLocaleDateString()
                              : '—'}
                          </td>
                          <td>
                            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                              <button
                                type="button"
                                className={
                                  form.status === 'PENDING_DIRECTOR'
                                    ? 'btn btn-primary btn-sm'
                                    : 'btn btn-outline btn-sm'
                                }
                                onClick={() => handleSelectConsentForm(form)}
                              >
                                {form.status === 'PENDING_DIRECTOR'
                                  ? 'Acknowledge (Noted by)'
                                  : 'View Details'}
                              </button>
                              {(form.status === 'APPROVED_FOR_PARENTS' || form.status === 'CLOSED') && (
                                <button
                                  type="button"
                                  className="btn btn-outline btn-sm"
                                  onClick={() =>
                                    previewConsentFormPdf('/director', form.id).catch((err) =>
                                      setError(extractApiError(err, 'Unable to preview PDF.'))
                                    )
                                  }
                                >
                                  Preview PDF
                                </button>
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
              <>
                <ConsentFormDetailsCard
                  form={selectedForm}
                  onClose={() => setSelectedForm(null)}
                />

                {selectedForm.status === 'PENDING_DIRECTOR' && (
                  <div className="card">
                    <div className="card-header">
                      <div>
                        <h3 className="card-title">
                          SDO Director Decision &amp; &ldquo;Noted by&rdquo; Signature
                        </h3>
                        <p className="form-hint" style={{ margin: '4px 0 0' }}>
                          Review this Faculty-submitted consent form. Recording your &ldquo;Noted
                          by&rdquo; signature forwards it to the University President for final
                          approval, or you may reject it with comments to return it to Faculty.
                        </p>
                      </div>
                    </div>

                    <div className="form-group">
                      <label className="form-label" htmlFor="directorSignerName">
                        SDO Director Full Name (Displayed on PDF) *
                      </label>
                      <input
                        id="directorSignerName"
                        type="text"
                        className="form-input"
                        value={directorSignerName}
                        onChange={(e) => setDirectorSignerName(e.target.value)}
                        placeholder="Enter full name to appear on the PDF"
                        required
                      />
                    </div>

                    <div className="form-group">
                      <label className="form-label" htmlFor="directorComments">
                        Remarks / Comments (Optional for approval, required if rejecting)
                      </label>
                      <textarea
                        id="directorComments"
                        className="form-input"
                        rows={3}
                        value={directorComments}
                        onChange={(e) => setDirectorComments(e.target.value)}
                        placeholder="Enter acknowledgment remarks or clear instructions for revision if rejecting..."
                      />
                    </div>

                    <SignaturePad
                      label="SDO Director Electronic Signature (Required for Approval)"
                      value={directorSignatureDataUrl}
                      onChange={setDirectorSignatureDataUrl}
                    />

                    <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginTop: 14 }}>
                      <button
                        type="button"
                        className="btn btn-primary"
                        disabled={acknowledgingForm}
                        onClick={() => requestDirectorDecisionConfirm(true)}
                      >
                        {acknowledgingForm ? 'Processing...' : 'Sign & Acknowledge (Noted by)'}
                      </button>
                      <button
                        type="button"
                        className="btn btn-danger"
                        disabled={acknowledgingForm}
                        onClick={() => requestDirectorDecisionConfirm(false)}
                      >
                        {acknowledgingForm ? 'Processing...' : 'Reject with Comments'}
                      </button>
                    </div>
                  </div>
                )}
              </>
            )}
          </>
        )}

      {!loading && activeTab === 'parent-consent' && (
        <>
          <div className="stats-grid">
            <div className="stat-card">
              <div className="stat-label">Total Assigned Slips</div>
              <div className="stat-value">{reportsSummary?.totalAssignedSlips ?? 0}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Submitted Responses</div>
              <div className="stat-value">{reportsSummary?.submittedResponses ?? 0}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Pending Responses</div>
              <div className="stat-value">{reportsSummary?.pendingResponses ?? 0}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Allowed / Not Allowed</div>
              <div className="stat-value">
                {reportsSummary?.allowedCount ?? 0} / {reportsSummary?.notAllowedCount ?? 0}
              </div>
            </div>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">Parent / Guardian Consent Monitoring</h2>
            </div>
            <div className="table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Control No.</th>
                    <th>Activity Title</th>
                    <th>Department</th>
                    <th>Assigned</th>
                    <th>Submitted</th>
                    <th>Pending</th>
                    <th>Allowed</th>
                    <th>Not Allowed</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {(reportsSummary?.formSummaries || []).length === 0 ? (
                    <tr>
                      <td colSpan={9}>No approved consent forms released to students yet.</td>
                    </tr>
                  ) : (
                    reportsSummary.formSummaries.map((summary) => (
                      <tr key={summary.formId}>
                        <td><strong>{summary.controlNumber}</strong></td>
                        <td>{summary.activityTitle}</td>
                        <td>{summary.departmentCollege}</td>
                        <td>{summary.totalAssigned}</td>
                        <td>{summary.submittedCount}</td>
                        <td>{summary.pendingCount}</td>
                        <td><span className="badge badge-success">{summary.allowedCount}</span></td>
                        <td><span className="badge badge-danger">{summary.notAllowedCount}</span></td>
                        <td>
                          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                            <button
                              type="button"
                              className="btn btn-primary btn-sm"
                              onClick={() => {
                                setSelectedMonitorForm(summary);
                                setMonitorResponseFilter('ALL');
                              }}
                            >
                              Inspect
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() =>
                                downloadConsentFormPdf('/director', summary.formId).catch((err) =>
                                  setError(extractApiError(err, 'Unable to download PDF.'))
                                )
                              }
                            >
                              PDF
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

          {selectedMonitorForm && (
            <div className="card">
              <div className="card-header">
                <h3 className="card-title">
                  {selectedMonitorForm.activityTitle} ({selectedMonitorForm.controlNumber})
                </h3>
                <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() =>
                      exportToCsv(
                        `director-responses-${selectedMonitorForm.controlNumber}.csv`,
                        ['Student Number', 'Student Name', 'Section', 'Student Signed', 'Parent Decision', 'Parent / Guardian', 'Submitted At'],
                        (selectedMonitorForm.responses || []).map((r) => [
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
                    value={monitorResponseFilter}
                    onChange={(e) => setMonitorResponseFilter(e.target.value)}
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
                    onClick={() => setSelectedMonitorForm(null)}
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
                    {(selectedMonitorForm.responses || [])
                      .filter((r) => {
                        if (monitorResponseFilter === 'SUBMITTED') return r.submitted;
                        if (monitorResponseFilter === 'PENDING') return !r.submitted;
                        if (monitorResponseFilter === 'ALLOWED') return r.decision === 'ALLOWED';
                        if (monitorResponseFilter === 'NOT_ALLOWED') return r.decision === 'NOT_ALLOWED';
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
                                  '/director',
                                  selectedMonitorForm.formId,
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

      {!loading && activeTab === 'reports' && (
        <>
          <div className="stats-grid">
            <div className="stat-card">
              <div className="stat-label">Total Consent Forms</div>
              <div className="stat-value">{reportsSummary?.totalForms ?? 0}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Approved for Parents</div>
              <div className="stat-value">{reportsSummary?.approvedForParentsForms ?? 0}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Completion Rate</div>
              <div className="stat-value">{reportsSummary?.completionRatePercent ?? 0}%</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Audit Log Entries</div>
              <div className="stat-value">{auditLogs.length}</div>
            </div>
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">System Audit Logs ({filteredAuditLogs.length})</h2>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
                <input
                  type="text"
                  className="form-input"
                  style={{ width: 210 }}
                  placeholder="Search actor, details, IP..."
                  value={auditSearch}
                  onChange={(e) => {
                    setAuditSearch(e.target.value);
                    setAuditPage(1);
                  }}
                />
                <select
                  className="form-select"
                  style={{ width: 'auto' }}
                  value={auditActionFilter}
                  onChange={async (e) => {
                    const nextFilter = e.target.value;
                    setAuditActionFilter(nextFilter);
                    setAuditPage(1);
                    try {
                      const filtered = await fetchDirectorAuditLogs(nextFilter || undefined);
                      setAuditLogs(filtered);
                    } catch (err) {
                      setError(extractApiError(err, 'Unable to filter audit logs.'));
                    }
                  }}
                >
                  <option value="">All Actions</option>
                  <option value="STUDENT_SIGNATURE_SUBMITTED">STUDENT_SIGNATURE_SUBMITTED</option>
                  <option value="PARENT_CONSENT_SUBMITTED">PARENT_CONSENT_SUBMITTED</option>
                  <option value="CONSENT_FORM_CREATED">CONSENT_FORM_CREATED</option>
                  <option value="CONSENT_FORM_SUBMITTED">CONSENT_FORM_SUBMITTED</option>
                  <option value="PRESIDENT_APPROVED">PRESIDENT_APPROVED</option>
                  <option value="PRESIDENT_REJECTED">PRESIDENT_REJECTED</option>
                  <option value="DIRECTOR_NOTED">DIRECTOR_NOTED</option>
                  <option value="DIRECTOR_REJECTED">DIRECTOR_REJECTED</option>
                  <option value="LOGIN_SUCCESS">LOGIN_SUCCESS</option>
                  <option value="LOGIN_FAILED">LOGIN_FAILED</option>
                </select>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() =>
                    exportToCsv(
                      'ua-audit-logs.csv',
                      ['Timestamp', 'Action', 'Actor Email', 'Role', 'Details', 'IP Address'],
                      filteredAuditLogs.map((l) => [
                        new Date(l.createdAt).toLocaleString(),
                        l.actionType,
                        l.actorEmail || '',
                        l.actorRole || '',
                        l.details || '',
                        l.ipAddress || '',
                      ])
                    )
                  }
                >
                  Export CSV
                </button>
              </div>
            </div>

            <div className="table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Action</th>
                    <th>Actor</th>
                    <th>Role</th>
                    <th>Details</th>
                    <th>IP</th>
                  </tr>
                </thead>
                <tbody>
                  {pagedAuditLogs.length === 0 ? (
                    <tr>
                      <td colSpan={6}>No audit log records match this filter.</td>
                    </tr>
                  ) : (
                    pagedAuditLogs.map((log) => (
                      <tr key={log.id}>
                        <td>{new Date(log.createdAt).toLocaleString()}</td>
                        <td><span className="badge badge-info">{log.actionType}</span></td>
                        <td>{log.actorEmail || '—'}</td>
                        <td>{log.actorRole || '—'}</td>
                        <td>{log.details}</td>
                        <td>{log.ipAddress || '—'}</td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
            {totalAuditPages > 1 && (
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 12 }}>
                <span className="form-hint">Page {Math.min(auditPage, totalAuditPages)} of {totalAuditPages}</span>
                <div style={{ display: 'flex', gap: 8 }}>
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    disabled={auditPage <= 1}
                    onClick={() => setAuditPage((p) => Math.max(1, p - 1))}
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    disabled={auditPage >= totalAuditPages}
                    onClick={() => setAuditPage((p) => Math.min(totalAuditPages, p + 1))}
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        </>
      )}

      {!loading && activeTab === 'profile' && <ProfileSection user={user} />}

      <ConfirmDialog
        open={pendingDirectorDecision !== null}
        title={pendingDirectorDecision ? 'Confirm SDO Director Acknowledgment' : 'Confirm Consent Form Rejection'}
        message={
          pendingDirectorDecision
            ? `Acknowledge ("Noted by") and electronically sign "${selectedForm?.activityTitle}" (${selectedForm?.controlNumber})? It will be forwarded to the University President for final approval.`
            : `Reject "${selectedForm?.activityTitle}" (${selectedForm?.controlNumber}) and return it to Faculty for revision?`
        }
        confirmLabel={pendingDirectorDecision ? 'Yes, Sign & Acknowledge' : 'Yes, Reject Form'}
        variant={pendingDirectorDecision ? 'primary' : 'danger'}
        busy={acknowledgingForm}
        onConfirm={handleDirectorDecision}
        onCancel={() => setPendingDirectorDecision(null)}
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
