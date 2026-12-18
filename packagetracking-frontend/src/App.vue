<script setup>
import { ref, onMounted } from 'vue'
import Dashboard from './views/Dashboard.vue'
import Parcels from './views/Parcels.vue'
import Track from './views/Track.vue'
import Crud from './views/Crud.vue'
import Notifications from './views/Notifications.vue'
import Chat from './views/Chat.vue'
import { store, connectLive, loadReference, loadFeed, notify } from './store'
import { errorMessage } from './api'

const page = ref('dashboard')
const menu = [
  { id: 'dashboard', title: 'Panou', icon: 'mdi-view-dashboard' },
  { id: 'parcels', title: 'Colete', icon: 'mdi-package-variant-closed' },
  { id: 'track', title: 'Urmărire colet', icon: 'mdi-map-marker-path' },
  { id: 'customers', title: 'Clienți', icon: 'mdi-account-group' },
  { id: 'couriers', title: 'Curieri', icon: 'mdi-bike-fast' },
  { id: 'vehicles', title: 'Vehicule', icon: 'mdi-truck' },
  { id: 'warehouses', title: 'Depozite', icon: 'mdi-warehouse' },
  { id: 'notifications', title: 'Notificări', icon: 'mdi-bell' },
  { id: 'chat', title: 'Asistent AI', icon: 'mdi-robot' }
]

const cfg = {
  customers: {
    title: 'Clienți', icon: 'mdi-account-group',
    fields: [
      { key: 'name', label: 'Nume', required: true },
      { key: 'email', label: 'Email', required: true },
      { key: 'phone', label: 'Telefon' },
      { key: 'address', label: 'Adresă', required: true },
      { key: 'city', label: 'Oraș', required: true }
    ]
  },
  couriers: {
    title: 'Curieri', icon: 'mdi-bike-fast', workload: true,
    fields: [
      { key: 'name', label: 'Nume', required: true },
      { key: 'phone', label: 'Telefon', required: true },
      { key: 'email', label: 'Email' },
      { key: 'status', label: 'Status', type: 'select', items: ['AVAILABLE', 'OFF_DUTY'], default: 'AVAILABLE', required: true }
    ]
  },
  vehicles: {
    title: 'Vehicule', icon: 'mdi-truck',
    fields: [
      { key: 'plateNumber', label: 'Număr înmatriculare', required: true },
      { key: 'type', label: 'Tip', type: 'select', items: ['BIKE', 'SCOOTER', 'VAN', 'TRUCK'], required: true },
      { key: 'capacityKg', label: 'Capacitate (kg)', type: 'number', required: true },
      { key: 'active', label: 'Activ', type: 'bool', default: true }
    ]
  },
  warehouses: {
    title: 'Depozite', icon: 'mdi-warehouse',
    fields: [
      { key: 'name', label: 'Nume', required: true },
      { key: 'city', label: 'Oraș', required: true },
      { key: 'address', label: 'Adresă', required: true }
    ]
  }
}

function open(id) {
  page.value = id
  if (id === 'notifications') store.unread = 0
}

onMounted(async () => {
  try {
    await Promise.all([loadReference(), loadFeed()])
  } catch (e) {
    notify('Nu mă pot conecta la server: ' + errorMessage(e), 'error')
  }
  connectLive()
})
</script>

<template>
  <v-app>
    <v-navigation-drawer permanent width="230">
      <v-list-item class="py-4" title="Package Tracking" subtitle="Livrări distribuite" prepend-icon="mdi-truck-fast" />
      <v-divider />
      <v-list nav density="comfortable">
        <v-list-item v-for="m in menu" :key="m.id" :prepend-icon="m.icon" :title="m.title"
                     :active="page === m.id" color="primary" @click="open(m.id)">
          <template v-if="m.id === 'notifications' && store.unread" #append>
            <v-badge color="error" :content="store.unread" inline />
          </template>
        </v-list-item>
      </v-list>
    </v-navigation-drawer>

    <v-app-bar flat border>
      <v-app-bar-title>{{ menu.find(m => m.id === page)?.title }}</v-app-bar-title>
      <v-chip :color="store.connected ? 'success' : 'error'" size="small" class="mr-4"
              :prepend-icon="store.connected ? 'mdi-lan-connect' : 'mdi-lan-disconnect'">
        {{ store.connected ? 'Live' : 'Deconectat' }}
      </v-chip>
    </v-app-bar>

    <v-main class="bg-grey-lighten-4">
      <v-container fluid class="pa-6">
        <Dashboard v-if="page === 'dashboard'" />
        <Parcels v-else-if="page === 'parcels'" />
        <Track v-else-if="page === 'track'" />
        <Notifications v-else-if="page === 'notifications'" />
        <Chat v-else-if="page === 'chat'" />
        <Crud v-else :key="page" :endpoint="page" :config="cfg[page]" />
      </v-container>
    </v-main>

    <v-snackbar v-model="store.snackbar.show" :color="store.snackbar.color" timeout="4500" location="top right">
      {{ store.snackbar.text }}
    </v-snackbar>
  </v-app>
</template>
