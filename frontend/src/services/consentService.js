import api from './api';

// Faculty APIs
export async function fetchFacultySections() {
  const { data } = await api.get('/faculty/sections');
  return data;
}

export async function fetchFacultyStudents() {
  const { data } = await api.get('/faculty/students');
  return data;
}

export async function fetchFacultyConsentForms(status) {
  const { data } = await api.get('/faculty/consent-forms', {
    params: status ? { status } : undefined,
  });
  return data;
}

export async function createConsentFormDraft(payload) {
  const { data } = await api.post('/faculty/consent-forms', payload);
  return data;
}

export async function updateConsentFormDraft(formId, payload) {
  const { data } = await api.put(`/faculty/consent-forms/${formId}`, payload);
  return data;
}

export async function submitConsentForm(formId, signatureDataUrl) {
  const { data } = await api.post(`/faculty/consent-forms/${formId}/submit`, { signatureDataUrl });
  return data;
}

// President APIs
export async function fetchPresidentConsentForms(status) {
  const { data } = await api.get('/president/consent-forms', {
    params: status ? { status } : undefined,
  });
  return data;
}

export async function submitPresidentDecision(formId, payload) {
  const { data } = await api.post(`/president/consent-forms/${formId}/decision`, payload);
  return data;
}

// Director APIs
export async function fetchDirectorConsentForms(status) {
  const { data } = await api.get('/director/consent-forms', {
    params: status ? { status } : undefined,
  });
  return data;
}

export async function acknowledgeConsentFormAsDirector(formId, payload) {
  const { data } = await api.post(`/director/consent-forms/${formId}/acknowledge`, payload);
  return data;
}

export async function submitDirectorDecision(formId, payload) {
  const { data } = await api.post(`/director/consent-forms/${formId}/decision`, payload);
  return data;
}

// Student & Parent/Guardian APIs
export async function fetchStudentApprovedConsentForms() {
  const { data } = await api.get('/student/consent-forms');
  return data;
}

export async function fetchStudentConsentItems() {
  const { data } = await api.get('/student/consent-forms/items');
  return data;
}

export async function submitStudentSignature(formId, payload) {
  const { data } = await api.post(`/student/consent-forms/${formId}/student-signature`, payload);
  return data;
}

export async function submitParentConsentResponse(formId, payload) {
  const { data } = await api.post(`/student/consent-forms/${formId}/parent-response`, payload);
  return data;
}

// Faculty Response Monitoring
export async function fetchFacultyConsentResponses() {
  const { data } = await api.get('/faculty/consent-responses');
  return data;
}

// Director Reports & Audit Logs
export async function fetchDirectorReportsSummary() {
  const { data } = await api.get('/director/consent-forms/reports');
  return data;
}

export async function fetchDirectorAuditLogs(actionType) {
  const { data } = await api.get('/director/consent-forms/audit-logs', {
    params: actionType ? { actionType } : undefined,
  });
  return data;
}

// Close Form (Faculty or Director)
export async function closeConsentForm(roleBasePath, formId) {
  const { data } = await api.post(`${roleBasePath}/consent-forms/${formId}/close`);
  return data;
}

// PDF Preview & Download (Student, Faculty, Director)
export async function previewConsentFormPdf(roleBasePath, formId, studentId) {
  const response = await api.get(`${roleBasePath}/consent-forms/${formId}/pdf`, {
    params: studentId ? { studentId } : undefined,
    responseType: 'blob',
  });
  const blobUrl = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
  window.open(blobUrl, '_blank', 'noopener,noreferrer');
  setTimeout(() => window.URL.revokeObjectURL(blobUrl), 60000);
}

export async function downloadConsentFormPdf(roleBasePath, formId, studentId) {
  const response = await api.get(`${roleBasePath}/consent-forms/${formId}/pdf`, {
    params: studentId ? { studentId } : undefined,
    responseType: 'blob',
  });
  const blobUrl = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
  const link = document.createElement('a');
  link.href = blobUrl;
  link.setAttribute(
    'download',
    studentId ? `ua-consent-form-${formId}-student-${studentId}.pdf` : `ua-consent-form-${formId}.pdf`
  );
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(blobUrl);
}
