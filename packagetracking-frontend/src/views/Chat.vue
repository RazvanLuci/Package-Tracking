<script setup>
import { ref, nextTick } from 'vue'
import { api, errorMessage } from '../api'

const messages = ref([{ from: 'bot', text: 'Salut! Întreabă-mă despre un colet (ex: „Unde este coletul PT-AB12CD34?”) sau despre situația generală a livrărilor.' }])
const input = ref('')
const busy = ref(false)
const box = ref(null)

async function send() {
  const text = input.value.trim()
  if (!text || busy.value) return
  messages.value.push({ from: 'me', text })
  input.value = ''
  busy.value = true
  try {
    const { data } = await api.post('/chat', { message: text })
    messages.value.push({ from: 'bot', text: data.answer, meta: data.aiAvailable ? 'model: ' + data.model : 'Ollama indisponibil — răspuns generat din datele aplicației' })
  } catch (e) {
    messages.value.push({ from: 'bot', text: errorMessage(e) })
  } finally {
    busy.value = false
    await nextTick()
    if (box.value) box.value.scrollTop = box.value.scrollHeight
  }
}
</script>

<template>
  <v-card title="Asistent AI" subtitle="Răspunde pe baza datelor reale din baza de date (model local Ollama)">
    <div ref="box" class="pa-4" style="height: 55vh; overflow-y: auto">
      <div v-for="(m, i) in messages" :key="i" class="d-flex mb-3" :class="m.from === 'me' ? 'justify-end' : 'justify-start'">
        <v-sheet :color="m.from === 'me' ? 'primary' : 'grey-lighten-3'" rounded="lg" class="pa-3" max-width="75%" style="white-space: pre-wrap">
          {{ m.text }}
          <div v-if="m.meta" class="text-caption text-medium-emphasis mt-1">{{ m.meta }}</div>
        </v-sheet>
      </div>
      <v-progress-circular v-if="busy" indeterminate size="20" />
    </div>
    <v-divider />
    <v-card-text>
      <v-text-field v-model="input" label="Întrebarea ta" hide-details append-inner-icon="mdi-send" @keyup.enter="send" @click:append-inner="send" />
    </v-card-text>
  </v-card>
</template>
