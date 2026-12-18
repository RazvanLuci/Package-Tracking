<script setup>
import { ref, watch, onMounted, computed } from 'vue'
import { api, STATUS, errorMessage } from '../api'
import { store, notify } from '../store'

const stats = ref(null)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    stats.value = (await api.get('/stats')).data
  } catch (e) {
    notify(errorMessage(e), 'error')
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch(() => store.refreshTick, load) // live refresh when the server pushes an event

const statusRows = computed(() => {
  if (!stats.value) return []
  const max = Math.max(1, ...Object.values(stats.value.byStatus))
  return Object.entries(stats.value.byStatus).map(([k, v]) => ({ key: k, count: v, pct: (v / max) * 100 }))
})
const tiles = computed(() => !stats.value ? [] : [
  { title: 'Colete', value: stats.value.totalParcels, icon: 'mdi-package-variant-closed', color: 'primary' },
  { title: 'Livrate', value: stats.value.delivered, icon: 'mdi-check-circle', color: 'success' },
  { title: 'Întârziate', value: stats.value.overdue, icon: 'mdi-clock-alert', color: 'error' },
  { title: 'Încasări (RON)', value: Number(stats.value.revenue).toFixed(2), icon: 'mdi-cash', color: 'teal' },
  { title: 'Timp mediu livrare', value: stats.value.avgDeliveryHours != null ? stats.value.avgDeliveryHours + ' h' : '-', icon: 'mdi-timer-sand', color: 'indigo' }
])
</script>

<template>
  <div v-if="stats">
    <v-row>
      <v-col v-for="t in tiles" :key="t.title" cols="12" sm="6" md>
        <v-card>
          <v-card-text class="d-flex align-center ga-4">
            <v-avatar :color="t.color" variant="tonal" size="48"><v-icon :icon="t.icon" /></v-avatar>
            <div>
              <div class="text-h5 font-weight-bold">{{ t.value }}</div>
              <div class="text-caption text-medium-emphasis">{{ t.title }}</div>
            </div>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>

    <v-row>
      <v-col cols="12" md="6">
        <v-card title="Colete pe status">
          <v-card-text>
            <div v-for="r in statusRows" :key="r.key" class="mb-3">
              <div class="d-flex justify-space-between text-body-2">
                <span>{{ STATUS[r.key].label }}</span><strong>{{ r.count }}</strong>
              </div>
              <v-progress-linear :model-value="r.pct" :color="STATUS[r.key].color" height="8" rounded />
            </div>
          </v-card-text>
        </v-card>
      </v-col>
      <v-col cols="12" md="6">
        <v-card title="Livrări active per curier" class="mb-4">
          <v-card-text>
            <div v-if="!stats.courierLoad.length" class="text-medium-emphasis">Nicio livrare activă.</div>
            <div v-for="c in stats.courierLoad" :key="c.name" class="d-flex justify-space-between py-1">
              <span><v-icon icon="mdi-bike-fast" size="small" class="mr-2" />{{ c.name }}</span>
              <v-chip size="small">{{ c.count }}</v-chip>
            </div>
          </v-card-text>
        </v-card>
        <v-card title="Colete per depozit">
          <v-card-text>
            <div v-for="w in stats.parcelsPerWarehouse" :key="w.name" class="d-flex justify-space-between py-1">
              <span><v-icon icon="mdi-warehouse" size="small" class="mr-2" />{{ w.name }}</span>
              <v-chip size="small">{{ w.count }}</v-chip>
            </div>
          </v-card-text>
        </v-card>
      </v-col>
    </v-row>
  </div>
  <v-progress-circular v-else-if="loading" indeterminate />
</template>
