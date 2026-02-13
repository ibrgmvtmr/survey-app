<template>
  <div class="survey-list-page fade-in">
    <div class="page-header">
      <div>
        <h1>
          <i class="pi pi-list" style="color: #6366f1;"></i>
          Available Surveys
        </h1>
        <p>Browse and take published surveys</p>
      </div>
    </div>

    <div class="search-bar mb-3">
      <div class="search-input-wrapper">
        <i class="pi pi-search search-icon"></i>
        <InputText v-model="search" placeholder="Search surveys..."
                   class="search-input"
                   @input="debouncedLoad" />
      </div>
    </div>

    <LoadingSpinner v-if="loading" message="Loading surveys..." />

    <EmptyState v-else-if="surveys.length === 0"
                icon="pi pi-clipboard"
                title="No surveys available"
                message="Check back later for new surveys." />

    <div v-else class="grid-2">
      <SurveyCard v-for="survey in surveys" :key="survey.id" :survey="survey" />
    </div>

    <div class="mt-3 flex-center" v-if="totalPages > 1">
      <Paginator :rows="pageSize" :totalRecords="totalRecords"
                 :first="page * pageSize"
                 @page="onPage" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import InputText from 'primevue/inputtext'
import Paginator from 'primevue/paginator'
import { surveyApi } from '@/api/surveys'
import SurveyCard from '@/components/survey/SurveyCard.vue'
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const surveys = ref([])
const loading = ref(false)
const search = ref('')
const page = ref(0)
const pageSize = 10
const totalRecords = ref(0)
const totalPages = ref(0)

let debounceTimer = null

async function loadSurveys() {
  loading.value = true
  try {
    const { data } = await surveyApi.list({ search: search.value, page: page.value, size: pageSize })
    surveys.value = data.content
    totalRecords.value = data.totalElements
    totalPages.value = data.totalPages
  } catch {
    surveys.value = []
  } finally {
    loading.value = false
  }
}

function debouncedLoad() {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    page.value = 0
    loadSurveys()
  }, 300)
}

function onPage(event) {
  page.value = event.page
  loadSurveys()
}

onMounted(loadSurveys)
</script>

<style scoped>
.search-bar {
  max-width: 400px;
}

.search-input-wrapper {
  position: relative;
  width: 100%;
}

.search-icon {
  position: absolute;
  left: 1rem;
  top: 50%;
  transform: translateY(-50%);
  color: #94a3b8;
  font-size: 0.95rem;
  z-index: 1;
  pointer-events: none;
}

.search-input {
  width: 100%;
  padding-left: 2.75rem !important;
}
</style>

