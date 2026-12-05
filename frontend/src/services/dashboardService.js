import api from './api';

export async function fetchPresidentOverview() {
  const { data } = await api.get('/president/overview');
  return data;
}

export async function fetchFacultyOverview() {
  const { data } = await api.get('/faculty/overview');
  return data;
}

export async function fetchStudentOverview() {
  const { data } = await api.get('/student/overview');
  return data;
}
