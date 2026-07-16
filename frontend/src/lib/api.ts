import axios, { AxiosError } from 'axios'
import type { ApiErrorBody } from '../types'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  withCredentials: true,
  withXSRFToken: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  headers: { Accept: 'application/json' },
})

let csrfPromise: Promise<void> | null = null

export function ensureCsrf() {
  if (!csrfPromise) {
    csrfPromise = api.get('/auth/csrf').then(() => undefined).catch((error) => {
      csrfPromise = null
      throw error
    })
  }
  return csrfPromise
}

export function errorMessage(error: unknown, fallback = '요청을 처리하지 못했습니다.') {
  if (axios.isAxiosError(error)) {
    const body = (error as AxiosError<ApiErrorBody>).response?.data
    return body?.message || fallback
  }
  return error instanceof Error ? error.message : fallback
}

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiErrorBody>) => {
    if (error.response?.status === 403 && error.response.data?.code !== 'ACCESS_DENIED') {
      csrfPromise = null
    }
    return Promise.reject(error)
  },
)
