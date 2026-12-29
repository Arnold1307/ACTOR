import { describe, it, expect, vi, beforeEach } from 'vitest'

const get = vi.fn()

vi.mock('../../shared/api/client', () => ({
  getApiClient: () => ({ get }),
}))

import { documentsApi } from '../documents'

describe('documentsApi.downloadFile', () => {
  beforeEach(() => {
    get.mockReset()
  })

  it('lädt die Datei authentifiziert über den Team-Endpunkt als Blob', async () => {
    const blob = new Blob(['%PDF-1.4'], { type: 'application/pdf' })
    get.mockResolvedValue({ data: blob })

    const result = await documentsApi.downloadFile('team-1', 'doc-9')

    expect(get).toHaveBeenCalledWith(
      '/teams/team-1/documents/doc-9/file',
      { responseType: 'blob' }
    )
    expect(result).toBe(blob)
  })
})
