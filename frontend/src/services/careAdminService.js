import api from './api.js';

// ---- Hospitals ----

export async function fetchHospitals() {
  const { data } = await api.get('/admin/hospitals');
  return data;
}

export async function createHospital(payload) {
  const { data } = await api.post('/admin/hospitals', payload);
  return data;
}

export async function updateHospital(id, payload) {
  const { data } = await api.put(`/admin/hospitals/${id}`, payload);
  return data;
}

export async function setHospitalEnabled(id, enabled) {
  const { data } = await api.patch(`/admin/hospitals/${id}/enabled`, { enabled });
  return data;
}

// ---- Branches ----

export async function fetchAllBranches() {
  const { data } = await api.get('/admin/branches');
  return data;
}

export async function fetchBranches(hospitalId) {
  const { data } = await api.get(`/admin/hospitals/${hospitalId}/branches`);
  return data;
}

export async function createBranch(hospitalId, payload) {
  const { data } = await api.post(`/admin/hospitals/${hospitalId}/branches`, payload);
  return data;
}

export async function updateBranch(id, payload) {
  const { data } = await api.put(`/admin/branches/${id}`, payload);
  return data;
}

export async function setBranchEnabled(id, enabled) {
  const { data } = await api.patch(`/admin/branches/${id}/enabled`, { enabled });
  return data;
}

// ---- Departments ----

export async function fetchDepartments(branchId) {
  const { data } = await api.get('/admin/departments', { params: { branchId } });
  return data;
}

export async function createDepartment(branchId, payload) {
  const { data } = await api.post(`/admin/branches/${branchId}/departments`, payload);
  return data;
}

export async function updateDepartment(id, payload) {
  const { data } = await api.put(`/admin/departments/${id}`, payload);
  return data;
}

export async function setDepartmentEnabled(id, enabled) {
  const { data } = await api.patch(`/admin/departments/${id}/enabled`, { enabled });
  return data;
}

// ---- Doctors ----

export async function fetchDoctors({ departmentId, query, page = 0, size = 10 } = {}) {
  const params = { page, size };
  if (departmentId) {
    params.departmentId = departmentId;
  }
  if (query && query.trim()) {
    params.query = query.trim();
  }
  const { data } = await api.get('/admin/doctors', { params });
  return data;
}

export async function fetchDoctor(id) {
  const { data } = await api.get(`/admin/doctors/${id}`);
  return data;
}

export async function createDoctor(payload) {
  const { data } = await api.post('/admin/doctors', payload);
  return data;
}

export async function updateDoctor(id, payload) {
  const { data } = await api.put(`/admin/doctors/${id}`, payload);
  return data;
}

export async function setDoctorEnabled(id, enabled) {
  const { data } = await api.patch(`/admin/doctors/${id}/enabled`, { enabled });
  return data;
}

export async function deleteDoctor(id) {
  await api.delete(`/admin/doctors/${id}`);
}

// ---- Doctor schedules ----

export async function fetchSchedules(doctorId) {
  const { data } = await api.get(`/admin/doctors/${doctorId}/schedules`);
  return data;
}

export async function createSchedule(doctorId, payload) {
  const { data } = await api.post(`/admin/doctors/${doctorId}/schedules`, payload);
  return data;
}

export async function updateSchedule(id, payload) {
  const { data } = await api.put(`/admin/schedules/${id}`, payload);
  return data;
}

export async function deleteSchedule(id) {
  await api.delete(`/admin/schedules/${id}`);
}
