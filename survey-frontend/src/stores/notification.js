import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useNotificationStore = defineStore('notification', () => {
  const toastRef = ref(null)

  function success(summary, detail = '') {
    toastRef.value?.add({ severity: 'success', summary, detail, life: 3000 })
  }

  function error(summary, detail = '') {
    toastRef.value?.add({ severity: 'error', summary, detail, life: 5000 })
  }

  function warn(summary, detail = '') {
    toastRef.value?.add({ severity: 'warn', summary, detail, life: 4000 })
  }

  return { toastRef, success, error, warn }
})
