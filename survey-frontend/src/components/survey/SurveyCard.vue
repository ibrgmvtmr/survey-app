<template>
  <div class="card survey-card">
    <div class="survey-card-header">
      <div class="survey-type-icon" :class="survey.surveyType === 'TEST' ? 'type-test' : 'type-survey'">
        <i :class="survey.surveyType === 'TEST' ? 'pi pi-check-square' : 'pi pi-list'"></i>
      </div>
      <div class="survey-badges">
        <span :class="['badge', survey.surveyType === 'TEST' ? 'badge-test' : 'badge-survey']">
          {{ survey.surveyType || 'SURVEY' }}
        </span>
      </div>
    </div>

    <h3 class="survey-title">{{ survey.title }}</h3>

    <p class="survey-description" v-if="survey.description">
      {{ truncate(survey.description, 100) }}
    </p>

    <div class="survey-meta">
      <span class="meta-item">
        <i class="pi pi-question-circle"></i>
        {{ survey.questionCount }} question{{ survey.questionCount !== 1 ? 's' : '' }}
      </span>
    </div>

    <div class="survey-card-footer">
      <router-link :to="`/surveys/${survey.id}`">
        <Button :label="survey.surveyType === 'TEST' ? 'Start Test' : 'Take Survey'"
                icon="pi pi-arrow-right" iconPos="right" class="w-full" />
      </router-link>
    </div>
  </div>
</template>

<script setup>
import Button from 'primevue/button'

defineProps({
  survey: { type: Object, required: true }
})

function truncate(text, len) {
  return text.length > len ? text.substring(0, len) + '...' : text
}
</script>

<style scoped>
.survey-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.survey-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 24px rgba(0, 0, 0, 0.12);
}

.survey-card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 1rem;
}

.survey-type-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.survey-type-icon i {
  font-size: 1.25rem;
}

.type-survey {
  background: linear-gradient(135deg, #e0e7ff 0%, #c7d2fe 100%);
}

.type-survey i {
  color: #4f46e5;
}

.type-test {
  background: linear-gradient(135deg, #ede9fe 0%, #ddd6fe 100%);
}

.type-test i {
  color: #7c3aed;
}

.survey-title {
  font-size: 1.125rem;
  font-weight: 600;
  color: #1e293b;
  margin-bottom: 0.5rem;
  line-height: 1.4;
}

.survey-description {
  color: #64748b;
  font-size: 0.875rem;
  line-height: 1.5;
  margin-bottom: 1rem;
  flex-grow: 1;
}

.survey-meta {
  display: flex;
  gap: 1rem;
  margin-bottom: 1rem;
  padding-top: 0.75rem;
  border-top: 1px solid #f1f5f9;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 0.375rem;
  font-size: 0.8rem;
  color: #64748b;
}

.meta-item i {
  font-size: 0.875rem;
  color: #94a3b8;
}

.survey-card-footer {
  margin-top: auto;
}
</style>
