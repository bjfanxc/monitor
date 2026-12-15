<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const pathParam = route.params.path
const redirectPath = Array.isArray(pathParam) ? pathParam.join('/') : (pathParam ?? '')
void router.replace({
  path: '/' + redirectPath,
  query: route.query,
})
</script>

<template>
  <div />
</template>
