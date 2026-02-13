<template>
  <div>
    <div class="page-header flex-between">
      <h1>Surveys & Tests</h1>
      <Button label="Create New" icon="pi pi-plus" @click="showCreateDialog = true" />
    </div>

    <div class="mb-2 flex gap-1">
      <Button v-for="s in statusFilters" :key="s.value"
              :label="s.label"
              :severity="filterStatus === s.value ? undefined : 'secondary'"
              :text="filterStatus !== s.value"
              size="small"
              @click="filterStatus = s.value; loadSurveys()" />
    </div>

    <LoadingSpinner v-if="loading" />

    <DataTable v-else :value="surveys" responsiveLayout="scroll" stripedRows>
      <Column field="title" header="Title">
        <template #body="{ data }">
          <div class="flex-center gap-1">
            <i :class="data.surveyType === 'TEST' ? 'pi pi-check-square' : 'pi pi-list'"
               :style="{ color: data.surveyType === 'TEST' ? '#8b5cf6' : '#667eea' }"></i>
            <span>{{ data.title }}</span>
          </div>
        </template>
      </Column>
      <Column field="surveyType" header="Type">
        <template #body="{ data }">
          <span :class="['badge', data.surveyType === 'TEST' ? 'badge-test' : 'badge-survey']">
            {{ data.surveyType }}
          </span>
        </template>
      </Column>
      <Column field="status" header="Status">
        <template #body="{ data }">
          <span :class="['badge', 'badge-' + data.status.toLowerCase()]">{{ data.status }}</span>
        </template>
      </Column>
      <Column field="questionCount" header="Questions" />
      <Column field="submissionCount" header="Responses" />
      <Column header="Actions" style="width: 260px">
        <template #body="{ data }">
          <div class="action-buttons">
            <router-link :to="`/admin/surveys/${data.id}/edit`">
              <Button icon="pi pi-pencil" text rounded
                      v-tooltip.top="{ value: 'Edit', showDelay: 300 }" />
            </router-link>
            <router-link :to="`/admin/surveys/${data.id}/results`">
              <Button icon="pi pi-chart-bar" text rounded
                      v-tooltip.top="{ value: 'Results', showDelay: 300 }" />
            </router-link>
            <Button icon="pi pi-download" text rounded
                    v-tooltip.top="{ value: 'Export CSV', showDelay: 300 }"
                    @click="exportCsv(data.id, data.title)" />
            <Button v-if="data.status === 'DRAFT'"
                    icon="pi pi-play" text rounded severity="success"
                    v-tooltip.top="{ value: 'Publish', showDelay: 300 }"
                    @click="changeStatus(data.id, 'PUBLISHED')" />
            <Button v-if="data.status === 'PUBLISHED'"
                    icon="pi pi-pause" text rounded severity="warning"
                    v-tooltip.top="{ value: 'Archive', showDelay: 300 }"
                    @click="changeStatus(data.id, 'ARCHIVED')" />
            <Button icon="pi pi-trash" text rounded severity="danger"
                    v-tooltip.top="{ value: 'Delete', showDelay: 300 }"
                    @click="confirmDelete(data)" />
          </div>
        </template>
      </Column>
    </DataTable>

    <Paginator v-if="totalPages > 1"
               :rows="10" :totalRecords="totalRecords"
               :first="page * 10" @page="onPage" class="mt-2" />

    <!-- Create Dialog -->
    <Dialog v-model:visible="showCreateDialog" header="Create Survey or Test"
            :style="{ width: '500px' }" modal>
      <div class="form-group">
        <label>Type</label>
        <div class="type-selector">
          <div
            class="type-option"
            :class="{ active: newSurvey.surveyType === 'SURVEY' }"
            @click="newSurvey.surveyType = 'SURVEY'"
          >
            <i class="pi pi-list"></i>
            <div>
              <strong>Survey</strong>
              <p>Collect feedback and opinions</p>
            </div>
          </div>
          <div
            class="type-option"
            :class="{ active: newSurvey.surveyType === 'TEST' }"
            @click="newSurvey.surveyType = 'TEST'"
          >
            <i class="pi pi-check-square"></i>
            <div>
              <strong>Test</strong>
              <p>Quiz with correct answers</p>
            </div>
          </div>
        </div>
      </div>
      <div class="form-group">
        <label>Title</label>
        <InputText v-model="newSurvey.title" class="w-full" placeholder="Enter title" />
      </div>
      <div class="form-group">
        <label>Description</label>
        <Textarea v-model="newSurvey.description" class="w-full" rows="3"
                  placeholder="Optional description" />
      </div>
      <template #footer>
        <Button label="Cancel" severity="secondary" text @click="showCreateDialog = false" />
        <Button label="Create" icon="pi pi-check" @click="createSurvey" :loading="creating" />
      </template>
    </Dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import { useConfirm } from 'primevue/useconfirm'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Paginator from 'primevue/paginator'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import Tooltip from 'primevue/tooltip'
import { adminApi } from '@/api/admin'
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'

const vTooltip = Tooltip

const router = useRouter()
const toast = useToast()
const confirm = useConfirm()

const surveys = ref([])
const loading = ref(true)
const page = ref(0)
const totalRecords = ref(0)
const totalPages = ref(0)
const filterStatus = ref(null)

const showCreateDialog = ref(false)
const creating = ref(false)
const newSurvey = reactive({ title: '', description: '', surveyType: 'SURVEY' })

const statusFilters = [
  { label: 'All', value: null },
  { label: 'Draft', value: 'DRAFT' },
  { label: 'Published', value: 'PUBLISHED' },
  { label: 'Archived', value: 'ARCHIVED' }
]

async function loadSurveys() {
  loading.value = true
  try {
    const params = { page: page.value, size: 10 }
    if (filterStatus.value) params.status = filterStatus.value
    const { data } = await adminApi.listSurveys(params)
    surveys.value = data.content
    totalRecords.value = data.totalElements
    totalPages.value = data.totalPages
  } finally {
    loading.value = false
  }
}

async function createSurvey() {
  if (!newSurvey.title.trim()) {
    toast.add({ severity: 'warn', summary: 'Title is required', life: 3000 })
    return
  }
  creating.value = true
  try {
    const { data } = await adminApi.createSurvey({
      title: newSurvey.title,
      description: newSurvey.description,
      surveyType: newSurvey.surveyType
    })
    showCreateDialog.value = false
    newSurvey.title = ''
    newSurvey.description = ''
    newSurvey.surveyType = 'SURVEY'
    router.push(`/admin/surveys/${data.id}/edit`)
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Failed to create', life: 3000 })
  } finally {
    creating.value = false
  }
}

async function changeStatus(id, status) {
  try {
    await adminApi.changeStatus(id, { status })
    toast.add({ severity: 'success', summary: `Survey ${status.toLowerCase()}`, life: 3000 })
    loadSurveys()
  } catch (err) {
    toast.add({
      severity: 'error',
      summary: 'Status change failed',
      detail: err.response?.data?.message || '',
      life: 5000
    })
  }
}

function confirmDelete(survey) {
  confirm.require({
    message: `Delete "${survey.title}"? This cannot be undone.`,
    header: 'Confirm Delete',
    icon: 'pi pi-exclamation-triangle',
    acceptClass: 'p-button-danger',
    accept: async () => {
      try {
        await adminApi.deleteSurvey(survey.id)
        toast.add({ severity: 'success', summary: 'Survey deleted', life: 3000 })
        loadSurveys()
      } catch {
        toast.add({ severity: 'error', summary: 'Delete failed', life: 3000 })
      }
    }
  })
}

function onPage(event) {
  page.value = event.page
  loadSurveys()
}

async function exportCsv(surveyId, surveyTitle) {
  try {
    const { data } = await adminApi.exportCsv(surveyId)
    const url = URL.createObjectURL(new Blob([data]))
    const link = document.createElement('a')
    link.href = url
    const safeName = surveyTitle.replace(/[^a-z0-9]/gi, '_').toLowerCase()
    link.download = `${safeName}-results.csv`
    link.click()
    URL.revokeObjectURL(url)
    toast.add({ severity: 'success', summary: 'CSV exported', life: 3000 })
  } catch {
    toast.add({ severity: 'error', summary: 'Export failed', life: 3000 })
  }
}

onMounted(loadSurveys)
</script>

<style scoped>
.action-buttons {
  display: flex;
  align-items: center;
  gap: 0.25rem;
}

.action-buttons .p-button {
  width: 2.25rem;
  height: 2.25rem;
}

.action-buttons .p-button .p-button-icon {
  font-size: 0.95rem;
}

.type-selector {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1rem;
  margin-top: 0.5rem;
}

.type-option {
  display: flex;
  align-items: flex-start;
  gap: 0.75rem;
  padding: 1rem;
  border: 2px solid #e2e8f0;
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.type-option:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
}

.type-option.active {
  border-color: #667eea;
  background: #f0f4ff;
}

.type-option i {
  font-size: 1.5rem;
  color: #64748b;
  margin-top: 0.125rem;
}

.type-option.active i {
  color: #667eea;
}

.type-option strong {
  display: block;
  font-size: 0.95rem;
  color: #1e293b;
  margin-bottom: 0.25rem;
}

.type-option p {
  font-size: 0.8rem;
  color: #64748b;
  margin: 0;
}

.badge-survey {
  background: #e0e7ff;
  color: #4338ca;
}

.badge-test {
  background: #ede9fe;
  color: #7c3aed;
}
</style>

