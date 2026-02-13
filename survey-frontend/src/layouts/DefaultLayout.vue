<template>
  <div class="layout">
    <AppNavbar />
    <main class="container" style="padding-top: 1.5rem; padding-bottom: 2rem;">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import AppNavbar from '@/components/common/AppNavbar.vue'
</script>
