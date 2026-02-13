<template>
  <div>
    <!-- Single Choice -->
    <div v-if="question.type === 'SINGLE_CHOICE'">
      <div v-for="opt in question.options" :key="opt.id" class="field-radiobutton">
        <RadioButton :inputId="'opt-' + opt.id" :value="opt.id"
                     :modelValue="modelValue"
                     @update:modelValue="$emit('update:modelValue', $event)" />
        <label :for="'opt-' + opt.id" class="ml-radio">{{ opt.text }}</label>
      </div>
    </div>

    <!-- Multiple Choice -->
    <div v-else-if="question.type === 'MULTIPLE_CHOICE'">
      <div v-for="opt in question.options" :key="opt.id" class="field-checkbox">
        <Checkbox :inputId="'opt-' + opt.id" :value="opt.id"
                  :modelValue="modelValue"
                  @update:modelValue="$emit('update:modelValue', $event)" />
        <label :for="'opt-' + opt.id" class="ml-radio">{{ opt.text }}</label>
      </div>
    </div>

    <!-- Free Text -->
    <div v-else>
      <Textarea :modelValue="modelValue"
                @update:modelValue="$emit('update:modelValue', $event)"
                rows="3" class="w-full" placeholder="Type your answer..." />
    </div>
  </div>
</template>

<script setup>
import RadioButton from 'primevue/radiobutton'
import Checkbox from 'primevue/checkbox'
import Textarea from 'primevue/textarea'

defineProps({
  question: { type: Object, required: true },
  modelValue: { default: null }
})

defineEmits(['update:modelValue'])
</script>

<style scoped>
.field-radiobutton,
.field-checkbox {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.4rem 0;
}

.ml-radio {
  cursor: pointer;
  font-size: 0.9rem;
}
</style>
