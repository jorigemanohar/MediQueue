import api from './api.js';

export async function fetchCatalogHospitals() {
  const { data } = await api.get('/catalog/hospitals');
  return data;
}

export async function fetchCatalogBranches(hospitalId) {
  const { data } = await api.get(`/catalog/hospitals/${hospitalId}/branches`);
  return data;
}

export async function fetchCatalogDepartments(branchId) {
  const { data } = await api.get(`/catalog/branches/${branchId}/departments`);
  return data;
}

export async function fetchCatalogDoctors(departmentId) {
  const { data } = await api.get(`/catalog/departments/${departmentId}/doctors`);
  return data;
}

export async function fetchCatalogDoctorDetail(doctorId) {
  const { data } = await api.get(`/catalog/doctors/${doctorId}`);
  return data;
}

export async function fetchDoctorSlots(doctorId, date) {
  const { data } = await api.get(`/catalog/doctors/${doctorId}/slots`, { params: { date } });
  return data;
}
