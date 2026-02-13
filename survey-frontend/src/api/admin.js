import api from './axios'

export const adminApi = {
  // Surveys
  listSurveys: (params) => api.get('/admin/surveys', { params }),
  createSurvey: (data) => api.post('/admin/surveys', data),
  getSurvey: (id) => api.get(`/admin/surveys/${id}`),
  updateSurvey: (id, data) => api.put(`/admin/surveys/${id}`, data),
  deleteSurvey: (id) => api.delete(`/admin/surveys/${id}`),
  changeStatus: (id, data) => api.patch(`/admin/surveys/${id}/status`, data),

  // Questions
  addQuestion: (surveyId, data) => api.post(`/admin/surveys/${surveyId}/questions`, data),
  updateQuestion: (surveyId, questionId, data) =>
    api.put(`/admin/surveys/${surveyId}/questions/${questionId}`, data),
  deleteQuestion: (surveyId, questionId) =>
    api.delete(`/admin/surveys/${surveyId}/questions/${questionId}`),
  reorderQuestions: (surveyId, data) =>
    api.put(`/admin/surveys/${surveyId}/questions/reorder`, data),

  // Results
  getResults: (surveyId) => api.get(`/admin/surveys/${surveyId}/results`),
  getSubmissions: (surveyId, params) =>
    api.get(`/admin/surveys/${surveyId}/results/submissions`, { params }),
  exportCsv: (surveyId) =>
    api.get(`/admin/surveys/${surveyId}/results/export`, { responseType: 'blob' })
}
