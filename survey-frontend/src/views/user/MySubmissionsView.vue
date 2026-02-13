<template>
  <div>
    <div class="page-header">
      <h1>My Submissions</h1>
      <p>Surveys you have completed</p>
    </div>

    <LoadingSpinner v-if="loading" />

    <EmptyState v-else-if="submissions.length === 0"
                icon="pi pi-send"
                title="No submissions yet"
                message="Complete a survey and it will appear here." />

    <DataTable v-else :value="submissions" responsiveLayout="scroll" stripedRows>
      <Column field="surveyTitle" header="Survey" />
      <Column field="submittedAt" header="Submitted">
        <template #body="{ data }">
          {{ formatDate(data.submittedAt) }}
        </template>
      </Column>
      <Column header="">
        <template #body="{ data }">
          <router-link :to="`/surveys/${data.surveyId}`">
            <Button label="View" icon="pi pi-eye" text size="small" />
          </router-link>
        </template>
      </Column>
    </DataTable>

    <Paginator v-if="totalPages > 1"
               :rows="10" :totalRecords="totalRecords"
               :first="page * 10"
               @page="onPage" class="mt-2" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Paginator from 'primevue/paginator'
import Button from 'primevue/button'
import { surveyApi } from '@/api/surveys'
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const submissions = ref([])
const loading = ref(true)
const page = ref(0)
const totalRecords = ref(0)
const totalPages = ref(0)

async function loadSubmissions() {
  loading.value = true
  try {
    const { data } = await surveyApi.mySubmissions({ page: page.value, size: 10 })
    submissions.value = data.content
    totalRecords.value = data.totalElements
    totalPages.value = data.totalPages
  } finally {
    loading.value = false
  }
}

function onPage(event) {
  page.value = event.page
  loadSubmissions()
}

function formatDate(iso) {
  return new Date(iso).toLocaleDateString('en-US', {
    year: 'numeric', month: 'short', day: 'numeric',
    hour: '2-digit', minute: '2-digit'
  })
}

onMounted(loadSubmissions)
</script>
