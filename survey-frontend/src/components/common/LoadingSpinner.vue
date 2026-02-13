<template>
  <div class="loading-container">
    <ProgressSpinner style="width: 50px; height: 50px" strokeWidth="4" />
    <p v-if="message" class="text-muted mt-1">{{ message }}</p>
  </div>
</template>

<script setup>
import ProgressSpinner from 'primevue/progressspinner'

defineProps({
  message: { type: String, default: '' }
})
</script>

<style scoped>
.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 3rem;
}
</style>
