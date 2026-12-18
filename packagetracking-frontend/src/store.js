import { reactive } from 'vue'
import { Client } from '@stomp/stompjs'
import { api, API_URL } from './api'

/** Shared state: reference data, live notification feed and snackbar. */
export const store = reactive({
  customers: [],
  warehouses: [],
  couriers: [],
  vehicles: [],
  feed: [],
  connected: false,
  unread: 0,
  snackbar: { show: false, text: '', color: 'success' },
  refreshTick: 0
})

export function notify(text, color = 'success') {
  store.snackbar.text = text
  store.snackbar.color = color
  store.snackbar.show = true
}

export async function loadReference() {
  const [c, w, k, v] = await Promise.all([
    api.get('/customers'), api.get('/warehouses'), api.get('/couriers'), api.get('/vehicles')
  ])
  store.customers = c.data
  store.warehouses = w.data
  store.couriers = k.data
  store.vehicles = v.data
}

export async function loadFeed() {
  const { data } = await api.get('/notifications')
  store.feed = data
}

let client = null

/** Server push: every change of a parcel arrives here without polling. */
export function connectLive() {
  if (client) return
  client = new Client({
    brokerURL: API_URL.replace(/^http/, 'ws') + '/ws',
    reconnectDelay: 4000,
    onConnect: () => {
      store.connected = true
      client.subscribe('/topic/parcels', (msg) => {
        const e = JSON.parse(msg.body)
        store.feed.unshift({ id: Date.now(), trackingNumber: e.trackingNumber, type: e.type, message: e.message, createdAt: e.timestamp })
        store.feed = store.feed.slice(0, 50)
        store.unread++
        store.refreshTick++
        notify(e.message, e.type === 'OVERDUE' ? 'warning' : 'info')
      })
    },
    onWebSocketClose: () => { store.connected = false },
    onStompError: () => { store.connected = false }
  })
  client.activate()
}
