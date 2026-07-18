import axios, { AxiosError } from 'axios'
import type { ApiErrorBody } from '../types'
import {
  getExpectedUserId,
  reportSessionConflict,
  SessionIdentityError,
  SESSION_CONFLICT_MESSAGE,
} from './sessionIdentity'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  withCredentials: true,
  withXSRFToken: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  headers: { Accept: 'application/json' },
})

let csrfPromise: Promise<void> | null = null

api.interceptors.request.use((config) => {
  const expectedUserId = getExpectedUserId()
  const method = config.method?.toUpperCase() || 'GET'
  if (expectedUserId && !['GET', 'HEAD', 'OPTIONS'].includes(method) && !isSessionTransition(config.url)) {
    config.headers.set('X-Expected-User-Id', String(expectedUserId))
  }
  return config
})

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
  (response) => {
    const expectedUserId = getExpectedUserId()
    const actualUserId = Number(response.headers['x-authenticated-user-id'])
    if (expectedUserId
      && Number.isSafeInteger(actualUserId)
      && actualUserId > 0
      && actualUserId !== expectedUserId
      && !isSessionBootstrap(response.config.url)
      && !isSessionTransition(response.config.url)) {
      const error = new SessionIdentityError()
      reportSessionConflict(error.message)
      return Promise.reject(error)
    }
    return response
  },
  async (error: AxiosError<ApiErrorBody>) => {
    if (error.response?.data?.code === 'SESSION_USER_MISMATCH') {
      reportSessionConflict(error.response.data.message || SESSION_CONFLICT_MESSAGE)
    }
    if (error.response?.status === 403 && error.response.data?.code !== 'ACCESS_DENIED') {
      csrfPromise = null
    }
    return Promise.reject(error)
  },
)

function isSessionBootstrap(url?: string) {
  return url?.split('?')[0] === '/auth/me'
}

function isSessionTransition(url?: string) {
  const path = url?.split('?')[0]
  return path === '/auth/login'
    || path === '/auth/signup'
    || path === '/auth/password/reset/request'
    || path === '/auth/password/reset/confirm'
}
