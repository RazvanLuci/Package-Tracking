import axios from 'axios'

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export const api = axios.create({ baseURL: API_URL + '/api' })

/** Readable message from a failed request (the server sends {message}). */
export function errorMessage(e) {
  return e?.response?.data?.message || e?.message || 'Eroare necunoscută'
}

export const STATUS = {
  CREATED: { label: 'Creat', color: 'grey' },
  ASSIGNED: { label: 'Atribuit', color: 'blue' },
  IN_TRANSIT: { label: 'În tranzit', color: 'indigo' },
  OUT_FOR_DELIVERY: { label: 'În livrare', color: 'orange' },
  DELIVERED: { label: 'Livrat', color: 'green' },
  FAILED: { label: 'Eșuat', color: 'red' },
  CANCELLED: { label: 'Anulat', color: 'blue-grey' }
}

export const NEXT_STATUS = {
  CREATED: ['CANCELLED'],
  ASSIGNED: ['IN_TRANSIT', 'CANCELLED'],
  IN_TRANSIT: ['OUT_FOR_DELIVERY'],
  OUT_FOR_DELIVERY: ['DELIVERED', 'FAILED'],
  FAILED: ['CANCELLED'],
  DELIVERED: [],
  CANCELLED: []
}

export const fmt = (d) => (d ? new Date(d).toLocaleString('ro-RO', { dateStyle: 'short', timeStyle: 'short' }) : '-')
export const fmtDate = (d) => (d ? new Date(d).toLocaleDateString('ro-RO') : '-')
