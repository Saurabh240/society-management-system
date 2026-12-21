import httpClient from "../../api/httpClient";

const unwrap = (r) => r.data?.data ?? r.data;
const base = "/api/v1/notes-files";

export const getNotes = (type, id) => httpClient.get(`${base}/${type}/${id}/notes`).then(unwrap);
export const addNote = (type, id, text) => httpClient.post(`${base}/${type}/${id}/notes`, { text }).then(unwrap);
export const deleteNote = (noteId) => httpClient.delete(`${base}/notes/${noteId}`);

export const getFiles = (type, id) => httpClient.get(`${base}/${type}/${id}/files`).then(unwrap);
export const uploadFile = (type, id, file) => {
  const fd = new FormData();
  fd.append("file", file);
  return httpClient.post(`${base}/${type}/${id}/files`, fd, { headers: { "Content-Type": "multipart/form-data" } }).then(unwrap);
};
export const deleteFile = (fileId) => httpClient.delete(`${base}/files/${fileId}`);
export const fetchFileBlob = (fileId) =>
  httpClient.get(`${base}/files/${fileId}/download`, { responseType: "blob" });
