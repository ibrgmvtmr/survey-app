<template>
  <header class="navbar">
    <div class="navbar-inner container">
      <router-link to="/surveys" class="navbar-brand">
        <i class="pi pi-chart-bar"></i>
        <span>Survey App</span>
      </router-link>
      <nav class="navbar-links" v-if="auth.isLoggedIn">
        <router-link to="/surveys" class="nav-link">
          <i class="pi pi-list"></i>
          <span>Surveys</span>
        </router-link>
        <router-link to="/my-submissions" class="nav-link">
          <i class="pi pi-check-square"></i>
          <span>My Submissions</span>
        </router-link>
        <router-link v-if="auth.isAdmin" to="/admin" class="nav-link nav-link-admin">
          <i class="pi pi-cog"></i>
          <span>Admin</span>
        </router-link>
      </nav>
      <div class="navbar-right" v-if="auth.isLoggedIn">
        <div class="user-info">
          <i class="pi pi-user"></i>
          <span>{{ auth.user?.username }}</span>
        </div>
        <Button label="Logout" icon="pi pi-sign-out" severity="secondary"
                text size="small" @click="auth.logout()" />
      </div>
    </div>
  </header>
</template>

<script setup>
import Button from 'primevue/button'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<style scoped>
.navbar {
  background: white;
  border-bottom: 1px solid #e2e8f0;
  height: 64px;
  display: flex;
  align-items: center;
  position: sticky;
  top: 0;
  z-index: 100;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
}

.navbar-inner {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 2.5rem;
}

.navbar-brand {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-weight: 700;
  font-size: 1.2rem;
  color: #6366f1;
  text-decoration: none;
  transition: opacity 0.2s;
}

.navbar-brand:hover {
  opacity: 0.8;
  text-decoration: none;
}

.navbar-brand i {
  font-size: 1.4rem;
}

.navbar-links {
  display: flex;
  gap: 0.5rem;
}

.nav-link {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  color: #64748b;
  text-decoration: none;
  font-size: 0.9rem;
  font-weight: 500;
  padding: 0.5rem 0.875rem;
  border-radius: 8px;
  transition: all 0.2s ease;
}

.nav-link i {
  font-size: 0.9rem;
}

.nav-link:hover {
  background: #f1f5f9;
  color: #475569;
  text-decoration: none;
}

.nav-link.router-link-active {
  background: #eef2ff;
  color: #6366f1;
}

.nav-link-admin.router-link-active {
  background: #fef3c7;
  color: #d97706;
}

.navbar-right {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 1rem;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  color: #64748b;
  font-size: 0.875rem;
  font-weight: 500;
  padding: 0.375rem 0.75rem;
  background: #f8fafc;
  border-radius: 20px;
}

.user-info i {
  font-size: 0.8rem;
}

@media (max-width: 768px) {
  .navbar-links {
    gap: 0.25rem;
  }

  .nav-link span {
    display: none;
  }

  .nav-link {
    padding: 0.5rem;
  }

  .nav-link i {
    font-size: 1.1rem;
  }

  .user-info span {
    display: none;
  }

  .navbar-brand span {
    display: none;
  }
}
</style>
