<template>
  <div class="dashboard fade-in">
    <div class="page-header">
      <h1>
        <i class="pi pi-chart-line" style="color: #6366f1;"></i>
        Dashboard
      </h1>
      <p>Overview of your surveys and tests</p>
    </div>

    <div class="grid-3">
      <div class="card stat-card">
        <div class="stat-icon stat-icon-primary">
          <i class="pi pi-list"></i>
        </div>
        <div class="stat-content">
          <p class="stat-value">{{ stats.totalSurveys }}</p>
          <p class="stat-label">Total Surveys</p>
        </div>
      </div>
      <div class="card stat-card">
        <div class="stat-icon stat-icon-success">
          <i class="pi pi-check-circle"></i>
        </div>
        <div class="stat-content">
          <p class="stat-value">{{ stats.published }}</p>
          <p class="stat-label">Published</p>
        </div>
      </div>
      <div class="card stat-card">
        <div class="stat-icon stat-icon-warning">
          <i class="pi pi-pencil"></i>
        </div>
        <div class="stat-content">
          <p class="stat-value">{{ stats.drafts }}</p>
          <p class="stat-label">Drafts</p>
        </div>
      </div>
    </div>

    <div class="mt-4">
      <router-link to="/admin/surveys">
        <Button label="Manage Surveys" icon="pi pi-arrow-right" iconPos="right" />
      </router-link>
    </div>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import Button from 'primevue/button'
import { adminApi } from '@/api/admin'

const stats = reactive({ totalSurveys: 0, published: 0, drafts: 0 })

onMounted(async () => {
  try {
    const { data } = await adminApi.listSurveys({ page: 0, size: 1 })
    stats.totalSurveys = data.totalElements

    const pub = await adminApi.listSurveys({ status: 'PUBLISHED', page: 0, size: 1 })
    stats.published = pub.data.totalElements

    const draft = await adminApi.listSurveys({ status: 'DRAFT', page: 0, size: 1 })
    stats.drafts = draft.data.totalElements
  } catch {
    // ignore
  }
})
</script>

<style scoped>
.dashboard {
  max-width: 900px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 1.25rem;
  padding: 1.5rem;
}

.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-icon i {
  font-size: 1.5rem;
}

.stat-icon-primary {
  background: linear-gradient(135deg, #eef2ff 0%, #e0e7ff 100%);
}

.stat-icon-primary i {
  color: #6366f1;
}

.stat-icon-success {
  background: linear-gradient(135deg, #dcfce7 0%, #bbf7d0 100%);
}

.stat-icon-success i {
  color: #16a34a;
}

.stat-icon-warning {
  background: linear-gradient(135deg, #fef3c7 0%, #fde68a 100%);
}

.stat-icon-warning i {
  color: #d97706;
}

.stat-content {
  flex: 1;
}

.stat-value {
  font-size: 2rem;
  font-weight: 700;
  color: #1e293b;
  line-height: 1.2;
}

.stat-label {
  color: #64748b;
  font-size: 0.875rem;
  margin-top: 0.25rem;
}
</style>
