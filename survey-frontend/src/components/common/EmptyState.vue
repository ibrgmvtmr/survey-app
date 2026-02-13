<template>
  <div class="empty-state">
    <i :class="icon" style="font-size: 2.5rem; color: #94a3b8;"></i>
    <h3>{{ title }}</h3>
    <p class="text-muted text-sm">{{ message }}</p>
    <slot />
  </div>
</template>

<script setup>
defineProps({
  icon: { type: String, default: 'pi pi-inbox' },
  title: { type: String, default: 'Nothing here' },
  message: { type: String, default: '' }
})
</script>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.5rem;
  padding: 3rem;
  text-align: center;
}

.empty-state h3 {
  color: #475569;
  font-size: 1.1rem;
}
</style>
