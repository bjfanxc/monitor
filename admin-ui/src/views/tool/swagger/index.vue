<script setup lang="ts">
import { ref } from 'vue'
import iFrame from '@/components/iFrame/index.vue'

defineOptions({ name: 'Swagger' })

const url = ref(import.meta.env.VITE_APP_BASE_API + '/swagger-ui/index.html')
</script>

<template>
  <iFrame :src="url" />
</template>
