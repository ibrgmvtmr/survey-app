<template>
  <div>
    <LoadingSpinner v-if="loading" />

    <div v-else-if="survey">
      <div class="page-header flex-between">
        <div>
          <router-link to="/admin/surveys" class="text-sm text-muted">
            <i class="pi pi-arrow-left"></i> Back to Surveys
          </router-link>
          <h1 class="mt-1">
            <i :class="survey.surveyType === 'TEST' ? 'pi pi-check-square' : 'pi pi-list'"
               :style="{ color: survey.surveyType === 'TEST' ? '#8b5cf6' : '#667eea', marginRight: '0.5rem' }"></i>
            {{ survey.title }}
          </h1>
          <div class="flex gap-1 mt-1">
            <span :class="['badge', 'badge-' + survey.status.toLowerCase()]">{{ survey.status }}</span>
            <span :class="['badge', survey.surveyType === 'TEST' ? 'badge-test' : 'badge-survey']">
              {{ survey.surveyType }}
            </span>
          </div>
        </div>
        <div class="flex gap-1">
          <Button v-if="survey.status === 'DRAFT'"
                  label="Publish" icon="pi pi-play" severity="success"
                  @click="publish" :disabled="survey.questions.length === 0" />
        </div>
      </div>

      <!-- Survey details -->
      <div class="card mb-2">
        <h3 class="mb-1">Survey Details</h3>
        <div class="form-group">
          <label>Title</label>
          <InputText v-model="editForm.title" class="w-full"
                     :disabled="survey.status !== 'DRAFT'" />
        </div>
        <div class="form-group">
          <label>Description</label>
          <Textarea v-model="editForm.description" class="w-full" rows="2"
                    :disabled="survey.status !== 'DRAFT'" />
        </div>
        <Button v-if="survey.status === 'DRAFT'"
                label="Save Details" icon="pi pi-save" size="small"
                @click="saveDetails" :loading="saving" />
      </div>

      <!-- Questions -->
      <div class="card mb-2">
        <div class="flex-between mb-2">
          <h3>Questions ({{ survey.questions.length }})</h3>
          <Button v-if="survey.status === 'DRAFT'"
                  label="Add Question" icon="pi pi-plus" size="small"
                  @click="openAddQuestion" />
        </div>

        <EmptyState v-if="survey.questions.length === 0"
                    icon="pi pi-question-circle"
                    title="No questions yet"
                    message="Add questions to build your survey." />

        <div v-for="(q, idx) in survey.questions" :key="q.id" class="question-item">
          <div class="flex-between">
            <div>
              <strong>{{ idx + 1 }}. {{ q.text }}</strong>
              <span class="text-sm text-muted ml-1">({{ formatType(q.type) }})</span>
              <span v-if="q.required" class="text-sm" style="color: #ef4444;"> *required</span>
            </div>
            <div v-if="survey.status === 'DRAFT'" class="flex gap-1">
              <Button icon="pi pi-pencil" text size="small" @click="openEditQuestion(q)" />
              <Button icon="pi pi-trash" text size="small" severity="danger"
                      @click="deleteQuestion(q.id)" />
            </div>
          </div>
          <div v-if="q.options && q.options.length" class="mt-1">
            <div v-for="opt in q.options" :key="opt.id" class="option-display"
                 :class="{ 'correct-option': opt.correct && survey.surveyType === 'TEST' }">
              <i v-if="opt.correct && survey.surveyType === 'TEST'"
                 class="pi pi-check-circle" style="color: #22c55e;"></i>
              <span>{{ opt.text }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Add/Edit Question Dialog -->
    <Dialog v-model:visible="showQuestionDialog"
            :header="editingQuestion ? 'Edit Question' : 'Add Question'"
            :style="{ width: '600px' }" modal>
      <div class="form-group">
        <label>Question Text</label>
        <InputText v-model="questionForm.text" class="w-full" placeholder="Enter question" />
      </div>
      <div class="form-group">
        <label>Type</label>
        <Dropdown v-model="questionForm.type" :options="questionTypes"
                  optionLabel="label" optionValue="value" class="w-full" />
      </div>
      <div class="form-group">
        <div class="flex-center gap-1">
          <Checkbox v-model="questionForm.required" :binary="true" inputId="qreq" />
          <label for="qreq">Required</label>
        </div>
      </div>

      <!-- Options for choice questions -->
      <div v-if="questionForm.type !== 'FREE_TEXT'" class="form-group">
        <label>
          Options
          <span v-if="survey?.surveyType === 'TEST'" class="correct-hint">
            (mark correct answers for scoring)
          </span>
        </label>
        <div v-for="(opt, idx) in questionForm.options" :key="idx"
             class="option-row">
          <div v-if="survey?.surveyType === 'TEST'" class="correct-checkbox">
            <Checkbox
              v-model="opt.correct"
              :binary="true"
              :inputId="'opt-correct-' + idx"
              v-tooltip="'Mark as correct answer'"
            />
          </div>
          <InputText v-model="opt.text" class="w-full" :placeholder="'Option ' + (idx + 1)" />
          <Button icon="pi pi-times" text severity="danger" size="small"
                  @click="questionForm.options.splice(idx, 1)" />
        </div>
        <Button label="Add Option" icon="pi pi-plus" text size="small"
                @click="questionForm.options.push({ text: '', sortOrder: questionForm.options.length, correct: false })" />
      </div>

      <template #footer>
        <Button label="Cancel" severity="secondary" text @click="showQuestionDialog = false" />
        <Button :label="editingQuestion ? 'Update' : 'Add'" icon="pi pi-check"
                @click="saveQuestion" :loading="savingQuestion" />
      </template>
    </Dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import Dropdown from 'primevue/dropdown'
import Checkbox from 'primevue/checkbox'
import Tooltip from 'primevue/tooltip'
import { adminApi } from '@/api/admin'

const vTooltip = Tooltip
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const route = useRoute()
const toast = useToast()

const survey = ref(null)
const loading = ref(true)
const saving = ref(false)
const savingQuestion = ref(false)
const showQuestionDialog = ref(false)
const editingQuestion = ref(null)

const editForm = reactive({ title: '', description: '' })

const questionForm = reactive({
  text: '',
  type: 'SINGLE_CHOICE',
  required: true,
  options: []
})

const questionTypes = [
  { label: 'Single Choice', value: 'SINGLE_CHOICE' },
  { label: 'Multiple Choice', value: 'MULTIPLE_CHOICE' },
  { label: 'Free Text', value: 'FREE_TEXT' }
]

async function loadSurvey() {
  loading.value = true
  try {
    const { data } = await adminApi.getSurvey(route.params.id)
    survey.value = data
    editForm.title = data.title
    editForm.description = data.description || ''
  } finally {
    loading.value = false
  }
}

async function saveDetails() {
  saving.value = true
  try {
    const { data } = await adminApi.updateSurvey(route.params.id, editForm)
    survey.value.title = data.title
    survey.value.description = data.description
    toast.add({ severity: 'success', summary: 'Survey updated', life: 3000 })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Update failed', detail: err.response?.data?.message, life: 5000 })
  } finally {
    saving.value = false
  }
}

async function publish() {
  try {
    await adminApi.changeStatus(route.params.id, { status: 'PUBLISHED' })
    survey.value.status = 'PUBLISHED'
    toast.add({ severity: 'success', summary: 'Survey published!', life: 3000 })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Publish failed', detail: err.response?.data?.message, life: 5000 })
  }
}

function openAddQuestion() {
  editingQuestion.value = null
  questionForm.text = ''
  questionForm.type = 'SINGLE_CHOICE'
  questionForm.required = true
  questionForm.options = [
    { text: '', sortOrder: 0, correct: false },
    { text: '', sortOrder: 1, correct: false }
  ]
  showQuestionDialog.value = true
}

function openEditQuestion(q) {
  editingQuestion.value = q
  questionForm.text = q.text
  questionForm.type = q.type
  questionForm.required = q.required
  questionForm.options = q.options ? q.options.map((o, i) => ({
    id: o.id,
    text: o.text,
    sortOrder: i,
    correct: o.correct || false
  })) : []
  showQuestionDialog.value = true
}

async function saveQuestion() {
  if (!questionForm.text.trim()) {
    toast.add({ severity: 'warn', summary: 'Question text is required', life: 3000 })
    return
  }

  const payload = {
    text: questionForm.text,
    type: questionForm.type,
    required: questionForm.required,
    sortOrder: editingQuestion.value ? editingQuestion.value.sortOrder : survey.value.questions.length,
    options: questionForm.type !== 'FREE_TEXT'
      ? questionForm.options.filter(o => o.text.trim()).map((o, i) => ({
          text: o.text,
          sortOrder: i,
          correct: o.correct || false
        }))
      : []
  }

  if (questionForm.type !== 'FREE_TEXT' && payload.options.length === 0) {
    toast.add({ severity: 'warn', summary: 'Add at least one option', life: 3000 })
    return
  }

  savingQuestion.value = true
  try {
    if (editingQuestion.value) {
      await adminApi.updateQuestion(route.params.id, editingQuestion.value.id, payload)
    } else {
      await adminApi.addQuestion(route.params.id, payload)
    }
    showQuestionDialog.value = false
    toast.add({ severity: 'success', summary: editingQuestion.value ? 'Question updated' : 'Question added', life: 3000 })
    loadSurvey()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Failed', detail: err.response?.data?.message, life: 5000 })
  } finally {
    savingQuestion.value = false
  }
}

async function deleteQuestion(questionId) {
  try {
    await adminApi.deleteQuestion(route.params.id, questionId)
    toast.add({ severity: 'success', summary: 'Question deleted', life: 3000 })
    loadSurvey()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Delete failed', life: 3000 })
  }
}

function formatType(type) {
  return type.replace('_', ' ').toLowerCase()
}

onMounted(loadSurvey)
</script>

<style scoped>
.question-item {
  padding: 1rem;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  margin-bottom: 0.75rem;
  background: #fafbfc;
}

.ml-1 { margin-left: 0.5rem; }

.option-display {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.25rem 0 0.25rem 1rem;
  font-size: 0.9rem;
  color: #64748b;
}

.correct-option {
  color: #166534;
  font-weight: 500;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.5rem;
}

.correct-checkbox {
  flex-shrink: 0;
}

.correct-hint {
  font-size: 0.75rem;
  color: #8b5cf6;
  font-weight: 400;
  margin-left: 0.5rem;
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
