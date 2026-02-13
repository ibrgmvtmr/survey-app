<template>
  <div>
    <LoadingSpinner v-if="loading" />

    <div v-else-if="results">
      <div class="page-header">
        <router-link to="/admin/surveys" class="text-sm text-muted">
          <i class="pi pi-arrow-left"></i> Back to Surveys
        </router-link>
        <h1 class="mt-1">Results: {{ results.surveyTitle }}</h1>
        <p>{{ results.totalSubmissions }} total submission{{ results.totalSubmissions !== 1 ? 's' : '' }}</p>
      </div>

      <!-- Tabs -->
      <div class="results-tabs mb-2">
        <Button
          :label="'Summary'"
          :severity="activeTab === 'summary' ? undefined : 'secondary'"
          :text="activeTab !== 'summary'"
          icon="pi pi-chart-bar"
          @click="activeTab = 'summary'"
        />
        <Button
          :label="'Individual Responses (' + results.totalSubmissions + ')'"
          :severity="activeTab === 'submissions' ? undefined : 'secondary'"
          :text="activeTab !== 'submissions'"
          icon="pi pi-users"
          @click="activeTab = 'submissions'; loadSubmissions()"
        />
      </div>

      <div class="mb-2">
        <Button label="Export CSV" icon="pi pi-download" severity="secondary"
                size="small" @click="exportCsv" />
      </div>

      <!-- Summary Tab -->
      <div v-if="activeTab === 'summary'">
        <EmptyState v-if="results.totalSubmissions === 0"
                    icon="pi pi-chart-bar"
                    title="No submissions yet"
                    message="Results will appear here once users submit responses." />

        <div v-for="q in results.questions" :key="q.questionId" class="card mb-2">
          <h3 class="mb-1">{{ q.questionText }}</h3>
          <span class="text-sm text-muted badge badge-draft">{{ formatType(q.questionType) }}</span>

          <!-- Choice results -->
          <div v-if="q.optionResults" class="mt-2">
            <div v-for="opt in q.optionResults" :key="opt.optionId" class="option-result mb-1">
              <div class="flex-between text-sm">
                <span>{{ opt.optionText }}</span>
                <span class="text-muted">{{ opt.count }} ({{ opt.percentage }}%)</span>
              </div>
              <div class="result-bar">
                <div class="result-bar-fill" :style="{ width: opt.percentage + '%' }"></div>
              </div>
            </div>
          </div>

          <!-- Text responses -->
          <div v-if="q.textResponses && q.textResponses.length" class="mt-2">
            <p class="text-sm text-muted mb-1">{{ q.totalTextResponses }} response{{ q.totalTextResponses !== 1 ? 's' : '' }}</p>
            <div v-for="(resp, idx) in q.textResponses" :key="idx"
                 class="text-response">
              {{ resp }}
            </div>
          </div>
        </div>
      </div>

      <!-- Submissions Tab -->
      <div v-if="activeTab === 'submissions'">
        <LoadingSpinner v-if="loadingSubmissions" />

        <EmptyState v-else-if="submissions.length === 0"
                    icon="pi pi-users"
                    title="No submissions yet"
                    message="Individual responses will appear here." />

        <div v-else>
          <div v-for="sub in submissions" :key="sub.id" class="submission-card card mb-2">
            <div class="submission-header flex-between">
              <div>
                <strong class="submission-user">
                  <i class="pi pi-user"></i>
                  {{ sub.username }}
                </strong>
                <span class="text-sm text-muted ml-1">{{ sub.userEmail }}</span>
              </div>
              <div class="flex-center gap-1">
                <span v-if="sub.score !== null" class="score-badge">
                  Score: {{ sub.score }}/{{ sub.maxScore }}
                  ({{ Math.round((sub.score / sub.maxScore) * 100) }}%)
                </span>
                <span class="text-sm text-muted">
                  {{ formatDate(sub.submittedAt) }}
                </span>
              </div>
            </div>

            <div class="submission-answers mt-2">
              <div v-for="answer in sub.answers" :key="answer.questionId" class="answer-item">
                <div class="answer-question">{{ answer.questionText }}</div>
                <div class="answer-value">
                  <template v-if="answer.selectedOptions && answer.selectedOptions.length">
                    <span v-for="opt in answer.selectedOptions" :key="opt.id"
                          class="selected-option"
                          :class="{ 'correct': opt.correct, 'incorrect': !opt.correct && results.surveyType === 'TEST' }">
                      {{ opt.text }}
                    </span>
                  </template>
                  <span v-else-if="answer.textValue" class="text-answer">
                    {{ answer.textValue }}
                  </span>
                  <span v-else class="text-muted">No answer</span>
                </div>
              </div>
            </div>
          </div>

          <Paginator v-if="totalSubmissions > 20"
                     :rows="20" :totalRecords="totalSubmissions"
                     :first="submissionPage * 20" @page="onSubmissionPage" class="mt-2" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Paginator from 'primevue/paginator'
import { adminApi } from '@/api/admin'
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const route = useRoute()
const toast = useToast()

const results = ref(null)
const loading = ref(true)
const activeTab = ref('summary')

const submissions = ref([])
const loadingSubmissions = ref(false)
const submissionPage = ref(0)
const totalSubmissions = ref(0)

async function loadResults() {
  loading.value = true
  try {
    const { data } = await adminApi.getResults(route.params.id)
    results.value = data
  } catch {
    toast.add({ severity: 'error', summary: 'Failed to load results', life: 3000 })
  } finally {
    loading.value = false
  }
}

async function loadSubmissions() {
  if (submissions.value.length > 0 && submissionPage.value === 0) return

  loadingSubmissions.value = true
  try {
    const { data } = await adminApi.getSubmissions(route.params.id, {
      page: submissionPage.value,
      size: 20
    })
    submissions.value = data.content
    totalSubmissions.value = data.totalElements
  } catch {
    toast.add({ severity: 'error', summary: 'Failed to load submissions', life: 3000 })
  } finally {
    loadingSubmissions.value = false
  }
}

function onSubmissionPage(event) {
  submissionPage.value = event.page
  loadSubmissions()
}

async function exportCsv() {
  try {
    const { data } = await adminApi.exportCsv(route.params.id)
    const url = URL.createObjectURL(new Blob([data]))
    const link = document.createElement('a')
    link.href = url
    link.download = `survey-${route.params.id}-results.csv`
    link.click()
    URL.revokeObjectURL(url)
  } catch {
    toast.add({ severity: 'error', summary: 'Export failed', life: 3000 })
  }
}

function formatType(type) {
  return type.replace('_', ' ').toLowerCase()
}

function formatDate(dateStr) {
  return new Date(dateStr).toLocaleString()
}

onMounted(loadResults)
</script>

<style scoped>
.results-tabs {
  display: flex;
  gap: 0.5rem;
}

.option-result {
  padding: 0.25rem 0;
}

.result-bar {
  height: 8px;
  background: #e2e8f0;
  border-radius: 4px;
  overflow: hidden;
  margin-top: 0.25rem;
}

.result-bar-fill {
  height: 100%;
  background: #6366f1;
  border-radius: 4px;
  transition: width 0.5s ease;
  min-width: 2px;
}

.text-response {
  padding: 0.5rem 0.75rem;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  margin-bottom: 0.375rem;
  font-size: 0.9rem;
}

.submission-card {
  border-left: 4px solid #6366f1;
}

.submission-header {
  padding-bottom: 0.75rem;
  border-bottom: 1px solid #e2e8f0;
}

.submission-user {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 1rem;
}

.score-badge {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  padding: 0.375rem 0.75rem;
  border-radius: 20px;
  font-size: 0.8rem;
  font-weight: 600;
}

.answer-item {
  padding: 0.75rem 0;
  border-bottom: 1px solid #f1f5f9;
}

.answer-item:last-child {
  border-bottom: none;
}

.answer-question {
  font-weight: 600;
  font-size: 0.9rem;
  color: #475569;
  margin-bottom: 0.5rem;
}

.answer-value {
  padding-left: 1rem;
}

.selected-option {
  display: inline-block;
  padding: 0.25rem 0.75rem;
  margin: 0.25rem 0.25rem 0.25rem 0;
  background: #e0e7ff;
  color: #4338ca;
  border-radius: 20px;
  font-size: 0.85rem;
}

.selected-option.correct {
  background: #dcfce7;
  color: #166534;
}

.selected-option.incorrect {
  background: #fef2f2;
  color: #dc2626;
}

.text-answer {
  font-style: italic;
  color: #64748b;
}

.ml-1 { margin-left: 0.5rem; }
</style>
