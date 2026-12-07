export const ROLES = {
  DIRECTOR: 'DIRECTOR',
  PRESIDENT: 'PRESIDENT',
  FACULTY: 'FACULTY',
  STUDENT: 'STUDENT',
};

export function getDashboardPathForRole(role) {
  switch (role) {
    case ROLES.DIRECTOR:
      return '/director';
    case ROLES.PRESIDENT:
      return '/president';
    case ROLES.FACULTY:
      return '/faculty';
    case ROLES.STUDENT:
      return '/student';
    default:
      return '/login';
  }
}

export function getRoleLabel(role) {
  switch (role) {
    case ROLES.DIRECTOR:
      return 'Director, Student Discipline Office';
    case ROLES.PRESIDENT:
      return 'University President';
    case ROLES.FACULTY:
      return 'Faculty / Adviser';
    case ROLES.STUDENT:
      return 'Student';
    default:
      return role || 'User';
  }
}

export function getStatusBadgeClass(status) {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED_FOR_PARENTS':
    case 'ALLOWED':
      return 'badge-success';
    case 'PENDING_VERIFICATION':
    case 'PENDING_APPROVAL':
    case 'PENDING_PRESIDENT':
    case 'PENDING_DIRECTOR':
      return 'badge-warning';
    case 'SUSPENDED':
    case 'LOCKED':
    case 'REJECTED':
    case 'NOT_ALLOWED':
      return 'badge-danger';
    default:
      return 'badge-info';
  }
}

export function validatePasswordStrength(password) {
  if (!password || password.length < 8) {
    return 'Password must be at least 8 characters long.';
  }
  if (!/[a-z]/.test(password) || !/[A-Z]/.test(password) || !/\d/.test(password)) {
    return 'Password must include uppercase, lowercase, and a number.';
  }
  return '';
}

export function extractApiError(error, fallback = 'An unexpected error occurred.') {
  const data = error?.response?.data;
  if (data?.fieldErrors) {
    const firstFieldMessage = Object.values(data.fieldErrors)[0];
    if (firstFieldMessage) {
      return firstFieldMessage;
    }
  }
  return data?.message || error?.message || fallback;
}
