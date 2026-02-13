<template>
  <div class="auth-page">
    <div class="auth-background">
      <div class="auth-shape auth-shape-1"></div>
      <div class="auth-shape auth-shape-2"></div>
      <div class="auth-shape auth-shape-3"></div>
    </div>

    <div class="auth-card">
      <div class="auth-header">
        <div class="auth-logo">
          <i class="pi pi-user-plus"></i>
        </div>
        <h1>Create Account</h1>
        <p class="auth-subtitle">Join us and start creating surveys</p>
      </div>

      <form @submit.prevent="handleRegister" class="auth-form">
        <div class="form-group">
          <label for="username">
            <i class="pi pi-user"></i>
            Username
          </label>
          <InputText
            id="username"
            v-model="form.username"
            placeholder="Choose a username"
            class="w-full auth-input"
            :class="{ 'p-invalid': errors.username }"
          />
          <small v-if="errors.username" class="form-error">
            <i class="pi pi-exclamation-circle"></i>
            {{ errors.username }}
          </small>
        </div>

        <div class="form-group">
          <label for="email">
            <i class="pi pi-envelope"></i>
            Email
          </label>
          <InputText
            id="email"
            v-model="form.email"
            placeholder="your@email.com"
            class="w-full auth-input"
            :class="{ 'p-invalid': errors.email }"
          />
          <small v-if="errors.email" class="form-error">
            <i class="pi pi-exclamation-circle"></i>
            {{ errors.email }}
          </small>
        </div>

        <div class="form-group">
          <label for="password">
            <i class="pi pi-lock"></i>
            Password
          </label>
          <Password
            id="password"
            v-model="form.password"
            placeholder="Min. 8 characters"
            class="w-full auth-input"
            toggleMask
            :class="{ 'p-invalid': errors.password }"
          >
            <template #header>
              <h6>Pick a password</h6>
            </template>
            <template #footer>
              <hr class="my-2" />
              <p class="mt-2 text-sm">Requirements:</p>
              <ul class="password-hints">
                <li :class="{ valid: form.password.length >= 8 }">
                  <i :class="form.password.length >= 8 ? 'pi pi-check' : 'pi pi-circle'"></i>
                  At least 8 characters
                </li>
                <li :class="{ valid: /[A-Z]/.test(form.password) }">
                  <i :class="/[A-Z]/.test(form.password) ? 'pi pi-check' : 'pi pi-circle'"></i>
                  One uppercase letter
                </li>
                <li :class="{ valid: /[0-9]/.test(form.password) }">
                  <i :class="/[0-9]/.test(form.password) ? 'pi pi-check' : 'pi pi-circle'"></i>
                  One number
                </li>
              </ul>
            </template>
          </Password>
          <small v-if="errors.password" class="form-error">
            <i class="pi pi-exclamation-circle"></i>
            {{ errors.password }}
          </small>
        </div>

        <div v-if="serverError" class="server-error">
          <i class="pi pi-times-circle"></i>
          {{ serverError }}
        </div>

        <Button
          type="submit"
          label="Create Account"
          icon="pi pi-user-plus"
          class="w-full auth-button"
          :loading="loading"
        />
      </form>

      <div class="auth-footer">
        <p>Already have an account?</p>
        <router-link to="/login" class="auth-link">
          Sign In
          <i class="pi pi-arrow-right"></i>
        </router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import InputText from 'primevue/inputtext'
import Password from 'primevue/password'
import Button from 'primevue/button'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const form = reactive({ username: '', email: '', password: '' })
const errors = reactive({})
const serverError = ref('')
const loading = ref(false)

async function handleRegister() {
  Object.keys(errors).forEach(k => delete errors[k])
  serverError.value = ''

  if (!form.username || form.username.length < 3) errors.username = 'Username must be at least 3 characters'
  if (!form.email || !form.email.includes('@')) errors.email = 'Valid email is required'
  if (!form.password || form.password.length < 8) errors.password = 'Password must be at least 8 characters'
  if (Object.keys(errors).length) return

  loading.value = true
  try {
    await auth.register(form)
    router.push('/surveys')
  } catch (err) {
    const data = err.response?.data
    if (data?.fieldErrors) {
      Object.assign(errors, data.fieldErrors)
    } else {
      serverError.value = data?.message || 'Registration failed. Please try again.'
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem;
  position: relative;
  overflow: hidden;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.auth-background {
  position: absolute;
  inset: 0;
  overflow: hidden;
}

.auth-shape {
  position: absolute;
  border-radius: 50%;
  opacity: 0.1;
  background: white;
}

.auth-shape-1 {
  width: 400px;
  height: 400px;
  top: -100px;
  right: -100px;
}

.auth-shape-2 {
  width: 300px;
  height: 300px;
  bottom: -50px;
  left: -50px;
}

.auth-shape-3 {
  width: 200px;
  height: 200px;
  top: 50%;
  left: 10%;
}

.auth-card {
  background: white;
  border-radius: 24px;
  box-shadow: 0 25px 50px -12px rgba(0, 0, 0, 0.25);
  padding: 3rem;
  width: 100%;
  max-width: 440px;
  position: relative;
  z-index: 1;
}

.auth-header {
  text-align: center;
  margin-bottom: 2rem;
}

.auth-logo {
  width: 70px;
  height: 70px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 1.5rem;
  box-shadow: 0 10px 30px rgba(102, 126, 234, 0.4);
}

.auth-logo i {
  font-size: 2rem;
  color: white;
}

.auth-header h1 {
  font-size: 1.75rem;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 0.5rem;
}

.auth-subtitle {
  color: #64748b;
  font-size: 0.95rem;
}

.auth-form {
  margin-bottom: 1.5rem;
}

.auth-form .form-group {
  margin-bottom: 1.25rem;
}

.auth-form label {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-weight: 600;
  margin-bottom: 0.5rem;
  font-size: 0.875rem;
  color: #475569;
}

.auth-form label i {
  font-size: 0.875rem;
  color: #667eea;
}

.auth-input :deep(input),
.auth-input :deep(.p-password-input) {
  padding: 0.875rem 1rem;
  border-radius: 12px;
  border: 2px solid #e2e8f0;
  font-size: 1rem;
  transition: all 0.2s ease;
}

.auth-input :deep(input:focus),
.auth-input :deep(.p-password-input:focus) {
  border-color: #667eea;
  box-shadow: 0 0 0 4px rgba(102, 126, 234, 0.1);
}

.auth-input :deep(.p-invalid input),
.auth-input :deep(.p-invalid .p-password-input) {
  border-color: #ef4444;
}

.form-error {
  display: flex;
  align-items: center;
  gap: 0.375rem;
  color: #ef4444;
  font-size: 0.8rem;
  margin-top: 0.5rem;
}

.server-error {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.875rem 1rem;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 12px;
  color: #dc2626;
  font-size: 0.875rem;
  margin-bottom: 1.5rem;
}

.auth-button {
  padding: 0.875rem 1.5rem;
  border-radius: 12px;
  font-size: 1rem;
  font-weight: 600;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border: none;
  box-shadow: 0 10px 30px rgba(102, 126, 234, 0.4);
  transition: all 0.3s ease;
}

.auth-button:hover {
  transform: translateY(-2px);
  box-shadow: 0 15px 35px rgba(102, 126, 234, 0.5);
}

.auth-footer {
  text-align: center;
  padding-top: 1.5rem;
  border-top: 1px solid #e2e8f0;
}

.auth-footer p {
  color: #64748b;
  font-size: 0.9rem;
  margin-bottom: 0.5rem;
}

.auth-link {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  color: #667eea;
  font-weight: 600;
  text-decoration: none;
  transition: all 0.2s ease;
}

.auth-link:hover {
  color: #764ba2;
  text-decoration: none;
}

.auth-link i {
  font-size: 0.75rem;
  transition: transform 0.2s ease;
}

.auth-link:hover i {
  transform: translateX(4px);
}

.password-hints {
  list-style: none;
  padding: 0;
  margin: 0.5rem 0 0 0;
}

.password-hints li {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.8rem;
  color: #64748b;
  padding: 0.25rem 0;
}

.password-hints li.valid {
  color: #22c55e;
}

.password-hints li i {
  font-size: 0.7rem;
}

:deep(.p-password) {
  width: 100%;
}

:deep(.p-password-input) {
  width: 100%;
}

@media (max-width: 480px) {
  .auth-card {
    padding: 2rem 1.5rem;
    border-radius: 20px;
  }

  .auth-logo {
    width: 60px;
    height: 60px;
  }

  .auth-header h1 {
    font-size: 1.5rem;
  }
}
</style>
