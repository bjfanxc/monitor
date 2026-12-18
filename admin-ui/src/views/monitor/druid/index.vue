<template>
  <IFrame :src="druidUrl" />
</template>

<script setup lang="ts">
import IFrame from '@/components/iFrame/index.vue'

defineOptions({ name: 'MonitorDruid' })

const druidUrl = `${import.meta.env.VITE_APP_BASE_API ?? ''}/druid/login.html`
</script>
