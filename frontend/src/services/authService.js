import api from './api';

export async function loginUser(payload) {
  const { data } = await api.post('/auth/login', payload);
  return data;
}

export async function registerStudent(payload) {
  const { data } = await api.post('/auth/register/student', payload);
  return data;
}

export async function verifyEmailOtp(payload) {
  const { data } = await api.post('/auth/verify-email', payload);
  return data;
}

export async function resendOtp(payload) {
  const { data } = await api.post('/auth/resend-otp', payload);
  return data;
}

export async function forgotPassword(payload) {
  const { data } = await api.post('/auth/forgot-password', payload);
  return data;
}

export async function resetPassword(payload) {
  const { data } = await api.post('/auth/reset-password', payload);
  return data;
}

export async function logoutUser() {
  const { data } = await api.post('/auth/logout');
  return data;
}

export async function fetchCurrentUser() {
  const { data } = await api.get('/auth/me');
  return data;
}
