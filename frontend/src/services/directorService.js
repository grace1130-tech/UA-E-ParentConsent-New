import api from './api';

export async function fetchDirectorOverview() {
  const { data } = await api.get('/director/overview');
  return data;
}

export async function fetchFacultyList() {
  const { data } = await api.get('/director/faculty');
  return data;
}

export async function createFacultyAccount(payload) {
  const { data } = await api.post('/director/faculty', payload);
  return data;
}

export async function fetchSections() {
  const { data } = await api.get('/director/sections');
  return data;
}

export async function createSection(payload) {
  const { data } = await api.post('/director/sections', payload);
  return data;
}

export async function fetchStudentRecords() {
  const { data } = await api.get('/director/students');
  return data;
}

export async function createStudentRecord(payload) {
  const { data } = await api.post('/director/students', payload);
  return data;
}

export async function updateManagedAccountStatus(userId, accountStatus) {
  const { data } = await api.patch(`/director/accounts/${userId}/status`, { accountStatus });
  return data;
}

export async function resendFacultyOtp(userId) {
  const { data } = await api.post(`/director/faculty/${userId}/resend-otp`);
  return data;
}
