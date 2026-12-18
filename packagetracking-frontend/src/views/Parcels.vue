<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { api, STATUS, NEXT_STATUS, errorMessage, fmt, fmtDate } from '../api'
import { store, notify } from '../store'

const items = ref([])
const loading = ref(false)
const filters = reactive({ status: null, city: '', customerId: null, from: '', to: '' })
const onlyOverdue = ref(false)

const headers = [
  { title: 'Cod', key: 'trackingNumber' },
  { title: 'Descriere', key: 'description' },
  { title: 'Expeditor → Destinatar', key: 'route', sortable: false },
  { title: 'Oraș', key: 'destinationCity' },
  { title: 'Status', key: 'status' },
  { title: 'Curier', key: 'courierName' },
  { title: 'Preț', key: 'price' },
  { title: 'Plătit', key: 'paid' },
  { title: 'Estimat', key: 'expectedDelivery' },
  { title: 'Acțiuni', key: 'actions', sortable: false }
]

async function load() {
  loading.value = true
  try {
    if (onlyOverdue.value) {
      items.value = (await api.get('/packages/overdue')).data
    } else {
      const params = {}
      for (const [k, v] of Object.entries(filters)) if (v !== null && v !== '') params[k] = v
      items.value = (await api.get('/packages/search', { params })).data
    }
  } catch (e) {
    notify(errorMessage(e), 'error')
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch(() => store.refreshTick, load)
watch([filters, onlyOverdue], load, { deep: true })

function resetFilters() {
  Object.assign(filters, { status: null, city: '', customerId: null, from: '', to: '' })
  onlyOverdue.value = false
}

// ---------- create / edit
const form = ref(null)
const dialog = ref(false)
const editingId = ref(null)
const blank = () => ({ description: '', weightKg: 1, senderId: null, recipientId: null, originWarehouseId: null, destinationAddress: '', destinationCity: '', expectedDelivery: '' })
const model = reactive(blank())
const price = computed(() => (10 + (Number(model.weightKg) || 0) * 2.5).toFixed(2))
const required = (v) => (v !== null && v !== '' && v !== undefined) || 'Câmp obligatoriu'

function openCreate() {
  editingId.value = null
  Object.assign(model, blank())
  dialog.value = true
}
function openEdit(p) {
  editingId.value = p.id
  Object.assign(model, {
    description: p.description, weightKg: p.weightKg, senderId: p.senderId, recipientId: p.recipientId,
    originWarehouseId: p.originWarehouseId, destinationAddress: p.destinationAddress,
    destinationCity: p.destinationCity, expectedDelivery: p.expectedDelivery || ''
  })
  dialog.value = true
}
function pickRecipientAddress() {
  const c = store.customers.find((x) => x.id === model.recipientId)
  if (c && !model.destinationAddress) {
    model.destinationAddress = c.address
    model.destinationCity = c.city
  }
}
async function save() {
  const { valid } = await form.value.validate()
  if (!valid) return
  const body = { ...model, weightKg: Number(model.weightKg), expectedDelivery: model.expectedDelivery || null }
  try {
    if (editingId.value) await api.put('/packages/' + editingId.value, body)
    else await api.post('/packages', body)
    dialog.value = false
    notify(editingId.value ? 'Colet actualizat' : 'Colet creat')
    load()
  } catch (e) {
    notify(errorMessage(e), 'error')
  }
}

// ---------- actions
async function run(promise, okText) {
  try {
    await promise
    if (okText) notify(okText)
    load()
  } catch (e) {
    notify(errorMessage(e), 'error')
  }
}
const assign = (p) => run(api.post(`/packages/${p.id}/assign`, {}), 'Colet atribuit automat unui curier')
const setStatus = (p, s) => run(api.post(`/packages/${p.id}/status`, { status: s }), 'Status: ' + STATUS[s].label)
const remove = (p) => confirm(`Ștergi coletul ${p.trackingNumber}?`) && run(api.delete('/packages/' + p.id), 'Colet șters')

const payDialog = ref(false)
const payTarget = ref(null)
const payMethod = ref('CARD')
function openPay(p) { payTarget.value = p; payMethod.value = 'CARD'; payDialog.value = true }
async function pay() {
  await run(api.post(`/packages/${payTarget.value.id}/pay`, { method: payMethod.value }), 'Plată înregistrată')
  payDialog.value = false
}

const customerItems = computed(() => store.customers.map((c) => ({ title: `${c.name} (${c.city})`, value: c.id })))
const warehouseItems = computed(() => store.warehouses.map((w) => ({ title: w.name, value: w.id })))
const statusItems = Object.entries(STATUS).map(([value, s]) => ({ title: s.label, value }))
</script>

<template>
  <v-card>
    <v-card-title class="d-flex align-center">
      Colete
      <v-spacer />
      <v-btn color="primary" prepend-icon="mdi-plus" @click="openCreate">Colet nou</v-btn>
    </v-card-title>

    <v-card-text>
      <v-row dense>
        <v-col cols="12" sm="6" md="2"><v-select v-model="filters.status" :items="statusItems" label="Status" clearable hide-details :disabled="onlyOverdue" /></v-col>
        <v-col cols="12" sm="6" md="2"><v-text-field v-model="filters.city" label="Oraș destinație" clearable hide-details :disabled="onlyOverdue" /></v-col>
        <v-col cols="12" sm="6" md="3"><v-select v-model="filters.customerId" :items="customerItems" label="Client" clearable hide-details :disabled="onlyOverdue" /></v-col>
        <v-col cols="6" md="2"><v-text-field v-model="filters.from" type="date" label="De la" hide-details :disabled="onlyOverdue" /></v-col>
        <v-col cols="6" md="2"><v-text-field v-model="filters.to" type="date" label="Până la" hide-details :disabled="onlyOverdue" /></v-col>
        <v-col cols="12" md="1" class="d-flex align-center"><v-btn icon="mdi-filter-off" variant="text" title="Resetează" @click="resetFilters" /></v-col>
      </v-row>
      <v-switch v-model="onlyOverdue" color="error" label="Doar coletele întârziate" hide-details density="compact" />
    </v-card-text>

    <v-data-table :headers="headers" :items="items" :loading="loading" items-per-page="10" hover>
      <template #item.route="{ item }">{{ item.senderName }} → {{ item.recipientName }}</template>
      <template #item.status="{ item }">
        <v-chip :color="STATUS[item.status].color" size="small">{{ STATUS[item.status].label }}</v-chip>
        <v-icon v-if="item.overdue" icon="mdi-clock-alert" color="error" size="small" class="ml-1" title="Întârziat" />
      </template>
      <template #item.courierName="{ item }">{{ item.courierName || '-' }}</template>
      <template #item.price="{ item }">{{ Number(item.price).toFixed(2) }}</template>
      <template #item.paid="{ item }"><v-icon :icon="item.paid ? 'mdi-check-circle' : 'mdi-circle-outline'" :color="item.paid ? 'success' : 'grey'" /></template>
      <template #item.expectedDelivery="{ item }">{{ fmtDate(item.expectedDelivery) }}</template>
      <template #item.actions="{ item }">
        <div class="d-flex ga-1 flex-wrap py-1">
          <v-btn v-if="item.status === 'CREATED' || item.status === 'FAILED'" size="x-small" color="primary" @click="assign(item)">Atribuie</v-btn>
          <v-btn v-for="s in NEXT_STATUS[item.status]" :key="s" size="x-small" :color="STATUS[s].color" @click="setStatus(item, s)">{{ STATUS[s].label }}</v-btn>
          <v-btn v-if="!item.paid && item.status !== 'CANCELLED'" size="x-small" color="teal" @click="openPay(item)">Plătește</v-btn>
          <v-btn v-if="item.status === 'CREATED'" size="x-small" icon="mdi-pencil" variant="text" @click="openEdit(item)" />
          <v-btn v-if="item.status === 'CREATED' || item.status === 'CANCELLED'" size="x-small" icon="mdi-delete" variant="text" color="error" @click="remove(item)" />
        </div>
      </template>
    </v-data-table>
  </v-card>

  <v-dialog v-model="dialog" max-width="640">
    <v-card :title="editingId ? 'Modifică coletul' : 'Colet nou'">
      <v-card-text>
        <v-form ref="form" @submit.prevent="save">
          <v-text-field v-model="model.description" label="Descriere" :rules="[required]" />
          <v-row dense>
            <v-col cols="6"><v-text-field v-model="model.weightKg" type="number" min="0.1" step="0.1" label="Greutate (kg)" :rules="[required, (v) => v > 0 || 'Trebuie > 0']" /></v-col>
            <v-col cols="6"><v-text-field :model-value="price + ' RON'" label="Preț calculat" readonly /></v-col>
          </v-row>
          <v-select v-model="model.senderId" :items="customerItems" label="Expeditor" :rules="[required]" />
          <v-select v-model="model.recipientId" :items="customerItems" label="Destinatar" :rules="[required]" @update:model-value="pickRecipientAddress" />
          <v-select v-model="model.originWarehouseId" :items="warehouseItems" label="Depozit de plecare" :rules="[required]" />
          <v-text-field v-model="model.destinationAddress" label="Adresă destinație" :rules="[required]" />
          <v-row dense>
            <v-col cols="6"><v-text-field v-model="model.destinationCity" label="Oraș destinație" :rules="[required]" /></v-col>
            <v-col cols="6"><v-text-field v-model="model.expectedDelivery" type="date" label="Livrare estimată" hint="Gol = +3 zile" /></v-col>
          </v-row>
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer /><v-btn variant="text" @click="dialog = false">Renunță</v-btn><v-btn color="primary" @click="save">Salvează</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>

  <v-dialog v-model="payDialog" max-width="400">
    <v-card :title="'Plată ' + (payTarget?.trackingNumber || '')">
      <v-card-text>
        <div class="mb-4">Sumă de plată: <strong>{{ payTarget && Number(payTarget.price).toFixed(2) }} RON</strong></div>
        <v-select v-model="payMethod" :items="['CARD', 'CASH', 'TRANSFER']" label="Metodă de plată" />
      </v-card-text>
      <v-card-actions>
        <v-spacer /><v-btn variant="text" @click="payDialog = false">Renunță</v-btn><v-btn color="teal" @click="pay">Confirmă plata</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
