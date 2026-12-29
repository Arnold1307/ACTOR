import axios, { AxiosInstance, AxiosError } from 'axios'

let instance: AxiosInstance = buildInstance('http://localhost:8080')

const RETRY_DELAYS_MS = [1000, 2000, 4000]

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function buildInstance(baseURL: string): AxiosInstance {
  const client = axios.create({
    baseURL: `${baseURL}/api/v1`,
    timeout: 30000,
    headers: { 'Content-Type': 'application/json' },
  })

  client.interceptors.request.use(async (config) => {
    const token = await window.electron.getAuthToken()
    if (token) config.headers.Authorization = `Bearer ${token}`
    return config
  })

  client.interceptors.response.use(
    (res) => res,
    async (err: AxiosError) => {
      if (err.response?.status === 401) {
        await window.electron.setAuthToken(null)
        window.location.reload()
        return Promise.reject(err)
      }

      // Retry on network errors (no response) — backend may not be ready yet
      const isNetworkError = !err.response && err.code !== 'ECONNABORTED'
      const retryCount: number = (err.config as any)?._retryCount ?? 0
      if (isNetworkError && retryCount < RETRY_DELAYS_MS.length) {
        await sleep(RETRY_DELAYS_MS[retryCount])
        const retryConfig = { ...err.config, _retryCount: retryCount + 1 }
        return client(retryConfig)
      }

      return Promise.reject(err)
    }
  )

  return client
}

export function initApiClient(baseURL: string): void {
  instance = buildInstance(baseURL)
}

export function getApiClient(): AxiosInstance {
  return instance
}
