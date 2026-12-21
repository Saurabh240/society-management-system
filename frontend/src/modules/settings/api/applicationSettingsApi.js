import api from "../../../api/httpClient";

const unwrap = (res) => res.data?.data ?? res.data;

export const getApplicationSettings = (category) =>
  api.get(`/api/v1/application-settings/${category}`).then(unwrap);

export const saveApplicationSettings = (category, payload) =>
  api.put(`/api/v1/application-settings/${category}`, payload).then(unwrap);
