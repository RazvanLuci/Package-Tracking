<script setup>
import { ref, watch } from 'vue'
import { api, STATUS, errorMessage, fmt, fmtDate } from '../api'
import { store } from '../store'

const code = ref('')
const view = ref(null)
const error = ref('')
const loading = ref(false)

async function search() {
  if (!code.value.trim()) return
  loading.value = true
  error.value = ''
  try {
    view.value = (await api.get('/packages/track/' + encodeURIComponent(code.value.trim()))).data
  } catch (e) {
    view.value = null
    error.value = errorMessage(e)
  } finally {
    loading.value = false
  }
}
// the timeline updates itself when the server pushes a change
watch(() => store.refreshTick, () => view.value && search())
</script>

<template>
  <v-card class="mb-4">
    <v-card-text>
      <v-form @submit.prevent="search">
        <v-text-field v-model="code" label="Cod de urmărire (ex: PT-AB12CD34)" prepend-inner-icon="mdi-magnify"
                      append-inner-icon="mdi-arrow-right" hide-details @click:append-inner="search" :loading="loading" />
      </v-form>
      <v-alert v-if="error" type="warning" class="mt-4" variant="tonal">{{ error }}</v-alert>
    </v-card-text>
  </v-card>

  <v-row v-if="view">
    <v-col cols="12" md="5">
      <v-card>
        <v-card-title class="d-flex align-center">
          {{ view.parcel.trackingNumber }}
          <v-spacer />
          <v-chip :color="STATUS[view.parcel.status].color">{{ STATUS[view.parcel.status].label }}</v-chip>
        </v-card-title>
        <v-card-text>
          <v-progress-linear :model-value="view.progress" :color="STATUS[view.parcel.status].color" height="10" rounded class="mb-4" />
          <div class="mb-1"><strong>{{ view.parcel.description }}</strong> · {{ view.parcel.weightKg }} kg</div>
          <div>De la: {{ view.parcel.senderName }}</div>
          <div>Către: {{ view.parcel.recipientName }}, {{ view.parcel.destinationCity }}</div>
          <div>Estimat: {{ fmtDate(view.parcel.expectedDelivery) }}
            <v-chip v-if="view.parcel.overdue" color="error" size="x-small" class="ml-1">întârziat</v-chip></div>
          <div>Plată: {{ view.parcel.paid ? 'achitat' : 'neachitat' }} ({{ Number(view.parcel.price).toFixed(2) }} RON)</div>
          <v-divider class="my-3" />
          <div v-if="view.delivery">
            <v-icon icon="mdi-bike-fast" size="small" /> {{ view.delivery.courierName }} · {{ view.delivery.courierPhone }}<br />
            <v-icon icon="mdi-truck" size="small" /> {{ view.delivery.vehiclePlate }}
          </div>
          <div v-else class="text-medium-emphasis">Încă neatribuit unui curier.</div>
        </v-card-text>
      </v-card>
    </v-col>
    <v-col cols="12" md="7">
      <v-card title="Istoric">
        <v-card-text>
          <v-timeline density="compact" side="end" align="start">
            <v-timeline-item v-for="e in [...view.timeline].reverse()" :key="e.id" :dot-color="STATUS[e.status].color" size="small">
              <div class="font-weight-medium">{{ STATUS[e.status].label }}</div>
              <div class="text-caption">{{ fmt(e.occurredAt) }}<span v-if="e.location"> · {{ e.location }}</span></div>
              <div v-if="e.note" class="text-body-2">{{ e.note }}</div>
            </v-timeline-item>
          </v-timeline>
        </v-card-text>
      </v-card>
    </v-col>
  </v-row>
</template>
