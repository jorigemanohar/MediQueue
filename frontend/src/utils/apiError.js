export function getErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (error?.response?.data?.message) {
    return error.response.data.message;
  }
  if (error?.code === 'ECONNABORTED') {
    return 'The request timed out. Please check your connection and try again.';
  }
  if (error?.request && !error?.response) {
    return 'Unable to reach the MediQueue server. Please make sure the backend is running.';
  }
  return fallback;
}

export function getFieldErrors(error) {
  return error?.response?.data?.fieldErrors || {};
}
