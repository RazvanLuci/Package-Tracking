<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api, errorMessage } from '../api'
import { notify, loadReference } from '../store'

const props = defineProps({ endpoint: String, config: Object })

const items = ref([])
const loading = ref(false)
const dialog = ref(false)
const editingId = ref(null)
const form = ref(null)
const model = reactive({})
const required = (v) => (v !== null && v !== '' && v !== undefined) || 'Câmp obligatoriu'

const headers = computed(() => [
  ...props.config.fields.map((f) => ({ title: f.label, key: f.key })),
  { title: 'Acțiuni', key: 'actions', sortable: false }
])

async function load() {
  loading.value = true
  try {
    items.value = (await api.get('/' + props.endpoint)).data
  } catch (e) {
    notify(errorMessage(e), 'error')
  } finally {
    loading.value = false
  }
}
onMounted(load)

function blank() {
  const o = {}
  for (const f of props.config.fields) o[f.key] = f.default ?? (f.type === 'bool' ? false : '')
  return o
}
function openCreate() {
  editingId.value = null
  Object.assign(model, blank())
  dialog.value = true
}
function openEdit(item) {
  editingId.value = item.id
  Object.assign(model, blank(), item)
  dialog.value = true
}
async function save() {
  const { valid } = await form.value.validate()
  if (!valid) return
  const body = { ...model }
  for (const f of props.config.fields) if (f.type === 'number') body[f.key] = Number(body[f.key])
  try {
    if (editingId.value) await api.put(`/${props.endpoint}/${editingId.value}`, body)
    else await api.post('/' + props.endpoint, body)
    dialog.value = false
    notify('Salvat')
    await Promise.all([load(), loadReference()])
  } catch (e) {
    notify(errorMessage(e), 'error')
  }
}
async function remove(item) {
  if (!confirm('Ștergi înregistrarea?')) return
  try {
    await api.delete(`/${props.endpoint}/${item.id}`)
    notify('Șters')
    await Promise.all([load(), loadReference()])
  } catch (e) {
    notify(errorMessage(e), 'error')
  }
}

// courier workload (complex endpoint)
const wl = ref(null)
const wlDialog = ref(false)
async function showWorkload(item) {
  try {
    wl.value = (await api.get(`/couriers/${item.id}/workload`)).data
    wlDialog.value = true
  } catch (e) {
    notify(errorMessage(e), 'error')
  }
}
</script>

<template>
  <v-card>
    <v-card-title class="d-flex align-center">
      <v-icon :icon="config.icon" class="mr-2" />{{ config.title }}
      <v-spacer />
      <v-btn color="primary" prepend-icon="mdi-plus" @click="openCreate">Adaugă</v-btn>
    </v-card-title>
    <v-data-table :headers="headers" :items="items" :loading="loading" hover>
      <template v-for="f in config.fields.filter((x) => x.type === 'bool')" :key="f.key" #[`item.${f.key}`]="{ item }">
        <v-icon :icon="item[f.key] ? 'mdi-check-circle' : 'mdi-close-circle'" :color="item[f.key] ? 'success' : 'grey'" />
      </template>
      <template #item.actions="{ item }">
        <v-btn v-if="config.workload" size="small" icon="mdi-clipboard-list" variant="text" title="Încărcare curier" @click="showWorkload(item)" />
        <v-btn size="small" icon="mdi-pencil" variant="text" @click="openEdit(item)" />
        <v-btn size="small" icon="mdi-delete" variant="text" color="error" @click="remove(item)" />
      </template>
    </v-data-table>
  </v-card>

  <v-dialog v-model="dialog" max-width="520">
    <v-card :title="editingId ? 'Modifică' : 'Adaugă'">
      <v-card-text>
        <v-form ref="form" @submit.prevent="save">
          <template v-for="f in config.fields" :key="f.key">
            <v-select v-if="f.type === 'select'" v-model="model[f.key]" :items="f.items" :label="f.label" :rules="f.required ? [required] : []" />
            <v-switch v-else-if="f.type === 'bool'" v-model="model[f.key]" :label="f.label" color="primary" />
            <v-text-field v-else v-model="model[f.key]" :type="f.type === 'number' ? 'number' : 'text'" :label="f.label" :rules="f.required ? [required] : []" />
          </template>
        </v-form>
      </v-card-text>
      <v-card-actions>
        <v-spacer /><v-btn variant="text" @click="dialog = false">Renunță</v-btn><v-btn color="primary" @click="save">Salvează</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>

  <v-dialog v-model="wlDialog" max-width="560">
    <v-card v-if="wl" :title="'Încărcare: ' + wl.courierName">
      <v-card-text>
        <div class="d-flex ga-2 mb-3">
          <v-chip color="primary">Active: {{ wl.activeDeliveries }}</v-chip>
          <v-chip color="success">Finalizate: {{ wl.completedDeliveries }}</v-chip>
          <v-chip color="error">Eșuate: {{ wl.failedDeliveries }}</v-chip>
          <v-chip>{{ wl.activeWeightKg }} kg</v-chip>
        </div>
        <v-list v-if="wl.activeParcels.length" density="compact">
          <v-list-item v-for="p in wl.activeParcels" :key="p.id" :title="p.trackingNumber" :subtitle="p.description + ' → ' + p.destinationCity" />
        </v-list>
        <div v-else class="text-medium-emphasis">Nicio livrare activă.</div>
      </v-card-text>
      <v-card-actions><v-spacer /><v-btn variant="text" @click="wlDialog = false">Închide</v-btn></v-card-actions>
    </v-card>
  </v-dialog>
</template>
