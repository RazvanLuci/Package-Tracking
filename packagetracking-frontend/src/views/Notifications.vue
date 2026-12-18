<script setup>
import { store } from '../store'
import { fmt } from '../api'

const icons = { STATUS: 'mdi-package-variant', PAYMENT: 'mdi-cash', OVERDUE: 'mdi-clock-alert' }
const colors = { STATUS: 'primary', PAYMENT: 'teal', OVERDUE: 'error' }
</script>

<template>
  <v-card title="Flux live de evenimente" subtitle="Primit de la server prin WebSocket, fără reîncărcare">
    <v-list lines="two">
      <v-list-item v-for="n in store.feed" :key="n.id" :title="n.message" :subtitle="fmt(n.createdAt) + ' · ' + n.trackingNumber">
        <template #prepend><v-avatar :color="colors[n.type]" variant="tonal"><v-icon :icon="icons[n.type]" /></v-avatar></template>
      </v-list-item>
      <v-list-item v-if="!store.feed.length" title="Nicio notificare încă." />
    </v-list>
  </v-card>
</template>
