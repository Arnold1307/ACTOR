import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AxiosError, type AxiosAdapter } from 'axios'
import { getApiClient, initApiClient } from '../client'

describe('API client authentication', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  beforeEach(() => {
    vi.clearAllMocks()
    initApiClient('http://localhost:8080')
    getApiClient().defaults.adapter = (async (config) => ({
      data: { ok: true },
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    })) as AxiosAdapter
  })

  it('loads the bearer token from the Electron IPC bridge for each request', async () => {
    vi.mocked(window.electron.getAuthToken).mockResolvedValue('test-jwt')

    const response = await getApiClient().get('/teams')

    expect(window.electron.getAuthToken).toHaveBeenCalledOnce()
    expect(response.config.headers.get('Authorization')).toBe('Bearer test-jwt')
  })

  it('does not send an authorization header when no token is stored', async () => {
    vi.mocked(window.electron.getAuthToken).mockResolvedValue(null)

    const response = await getApiClient().get('/teams')

    expect(response.config.headers.get('Authorization')).toBeUndefined()
  })

  it('retries network failures at most three times', async () => {
    vi.useFakeTimers()
    vi.mocked(window.electron.getAuthToken).mockResolvedValue(null)
    let attempts = 0
    getApiClient().defaults.adapter = (async (config) => {
      attempts += 1
      throw new AxiosError('Network Error', AxiosError.ERR_NETWORK, config)
    }) as AxiosAdapter

    const request = getApiClient().get('/teams')
    const rejected = expect(request).rejects.toMatchObject({ code: AxiosError.ERR_NETWORK })
    await vi.runAllTimersAsync()
    await rejected

    expect(attempts).toBe(4)
  })

  it('does not retry timeout failures', async () => {
    vi.useFakeTimers()
    vi.mocked(window.electron.getAuthToken).mockResolvedValue(null)
    let attempts = 0
    getApiClient().defaults.adapter = (async (config) => {
      attempts += 1
      throw new AxiosError('timeout', AxiosError.ECONNABORTED, config)
    }) as AxiosAdapter

    await expect(getApiClient().get('/teams'))
      .rejects.toMatchObject({ code: AxiosError.ECONNABORTED })

    expect(attempts).toBe(1)
  })
})
