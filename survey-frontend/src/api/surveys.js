import api from './axios'

export const surveyApi = {
  list: (params) => api.get('/surveys', { params }),
  get: (id) => api.get(`/surveys/${id}`),
  mySubmission: (id) => api.get(`/surveys/${id}/my-submission`),
  submit: (id, data) => api.post(`/surveys/${id}/submissions`, data),
  mySubmissions: (params) => api.get('/my-submissions', { params })
}
