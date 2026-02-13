<template>
  <div>
    <LoadingSpinner v-if="loading" message="Loading survey..." />

    <div v-else-if="survey" class="survey-take">
      <div class="page-header">
        <h1>{{ survey.title }}</h1>
        <p v-if="survey.description">{{ survey.description }}</p>
      </div>

      <div v-if="survey.alreadySubmitted" class="card" style="background: #f0fdf4;">
        <div class="flex-center gap-1">
          <i class="pi pi-check-circle" style="color: #16a34a; font-size: 1.25rem;"></i>
          <span>You have already submitted this survey.</span>
        </div>
        <router-link to="/surveys" class="mt-1" style="display: inline-block;">
          <Button label="Back to Surveys" icon="pi pi-arrow-left" text size="small" />
        </router-link>
      </div>

      <form v-else @submit.prevent="handleSubmit">
        <div class="progress-bar">
          <div class="progress-bar-fill" :style="{ width: progressPercent + '%' }"></div>
        </div>
        <p class="text-sm text-muted mb-2">{{ progressPercent }}% complete</p>

        <div v-for="(question, idx) in survey.questions" :key="question.id"
             class="card mb-2">
          <h3 class="mb-1">
            {{ idx + 1 }}. {{ question.text }}
            <span v-if="question.required" style="color: #ef4444;">*</span>
          </h3>

          <QuestionRenderer
            :question="question"
            :modelValue="answers[question.id]"
            @update:modelValue="val => answers[question.id] = val"
          />
          <small v-if="errors[question.id]" class="form-error">
            {{ errors[question.id] }}
          </small>
        </div>

        <div class="mt-2">
          <Button type="submit" label="Submit Survey" icon="pi pi-check"
                  :loading="submitting" />
          <router-link to="/surveys" class="ml-2">
            <Button label="Cancel" severity="secondary" text />
          </router-link>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import { surveyApi } from '@/api/surveys'
import QuestionRenderer from '@/components/survey/QuestionRenderer.vue'
import LoadingSpinner from '@/components/common/LoadingSpinner.vue'

const route = useRoute()
const router = useRouter()
const toast = useToast()

const survey = ref(null)
const loading = ref(true)
const submitting = ref(false)
const answers = reactive({})
const errors = reactive({})

const progressPercent = computed(() => {
  if (!survey.value) return 0
  const total = survey.value.questions.length
  if (total === 0) return 100
  const answered = survey.value.questions.filter(q => {
    const val = answers[q.id]
    if (val === undefined || val === null || val === '') return false
    if (Array.isArray(val)) return val.length > 0
    return true
  }).length
  return Math.round((answered / total) * 100)
})

onMounted(async () => {
  try {
    const { data } = await surveyApi.get(route.params.id)
    survey.value = data
    // Initialize answers
    data.questions.forEach(q => {
      if (q.type === 'MULTIPLE_CHOICE') {
        answers[q.id] = []
      } else {
        answers[q.id] = null
      }
    })
  } catch {
    toast.add({ severity: 'error', summary: 'Failed to load survey', life: 3000 })
  } finally {
    loading.value = false
  }
})

async function handleSubmit() {
  // Clear errors
  Object.keys(errors).forEach(k => delete errors[k])

  // Validate required
  for (const q of survey.value.questions) {
    if (q.required) {
      const val = answers[q.id]
      const empty = val === null || val === undefined || val === '' ||
                    (Array.isArray(val) && val.length === 0)
      if (empty) {
        errors[q.id] = 'This question is required'
      }
    }
  }

  if (Object.keys(errors).length > 0) {
    toast.add({ severity: 'warn', summary: 'Please answer all required questions', life: 3000 })
    return
  }

  submitting.value = true
  try {
    const payload = {
      answers: survey.value.questions.map(q => {
        const entry = { questionId: q.id }
        if (q.type === 'FREE_TEXT') {
          entry.textValue = answers[q.id] || ''
        } else if (q.type === 'SINGLE_CHOICE') {
          entry.selectedOptionIds = answers[q.id] ? [answers[q.id]] : []
        } else {
          entry.selectedOptionIds = answers[q.id] || []
        }
        return entry
      })
    }
    await surveyApi.submit(route.params.id, payload)
    toast.add({ severity: 'success', summary: 'Survey submitted!', life: 3000 })
    router.push('/surveys')
  } catch (err) {
    if (err.response?.status === 409) {
      toast.add({ severity: 'warn', summary: 'Already submitted', life: 3000 })
    } else {
      toast.add({
        severity: 'error',
        summary: 'Submission failed',
        detail: err.response?.data?.message || '',
        life: 5000
      })
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.survey-take {
  max-width: 700px;
}
</style>
