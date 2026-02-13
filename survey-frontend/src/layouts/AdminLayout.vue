<template>
  <div class="layout">
    <AppNavbar />
    <div class="admin-wrapper">
      <aside class="admin-sidebar">
        <nav>
          <router-link to="/admin" class="sidebar-link" exact-active-class="active">
            <i class="pi pi-home"></i> Dashboard
          </router-link>
          <router-link to="/admin/surveys" class="sidebar-link" active-class="active">
            <i class="pi pi-list"></i> Surveys
          </router-link>
        </nav>
      </aside>
      <main class="admin-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import AppNavbar from '@/components/common/AppNavbar.vue'
</script>

<style scoped>
.admin-wrapper {
  display: flex;
  min-height: calc(100vh - 60px);
}

.admin-sidebar {
  width: 220px;
  background: white;
  border-right: 1px solid #e2e8f0;
  padding: 1rem 0;
  flex-shrink: 0;
}

.sidebar-link {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.75rem 1.25rem;
  color: #475569;
  text-decoration: none;
  font-size: 0.9rem;
  transition: background 0.15s;
}

.sidebar-link:hover {
  background: #f1f5f9;
  text-decoration: none;
}

.sidebar-link.active {
  background: #eef2ff;
  color: #6366f1;
  font-weight: 600;
}

.admin-content {
  flex: 1;
  padding: 1.5rem 2rem;
  max-width: 1000px;
}

@media (max-width: 768px) {
  .admin-wrapper {
    flex-direction: column;
  }

  .admin-sidebar {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid #e2e8f0;
    display: flex;
    overflow-x: auto;
  }

  .admin-sidebar nav {
    display: flex;
  }

  .admin-content {
    padding: 1rem;
  }
}
</style>
