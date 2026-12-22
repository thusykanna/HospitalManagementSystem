import { describe, expect, it, vi } from 'vitest'
import { requestJson } from './client'

function isHospitalList(value: unknown): value is { hospitalId: string }[] {
  return Array.isArray(value) && value.every(item => typeof item?.hospitalId === 'string')
}

describe('requestJson', () => {
  it('returns validated data and forwards the cancellation signal', async () => {
    const hospitals = [{ hospitalId: 'demo-hospital' }]
    const fetchMock = vi.fn().mockResolvedValue(Response.json(hospitals))
    vi.stubGlobal('fetch', fetchMock)
    const { signal } = new AbortController()

    const data = await requestJson('/api/public/hospitals', isHospitalList, { signal })

    expect(data[0]?.hospitalId).toBe('demo-hospital')
    expect(fetchMock).toHaveBeenCalledWith('/api/public/hospitals', expect.objectContaining({ signal }))
  })

  it('preserves a problem code but uses the HTTP status and safe display text', async () => {
    const response = Response.json(
      { status: 400, code: 'ONLINE_CAPACITY_FULL', detail: 'Private error detail' },
      { status: 409, headers: { 'Content-Type': 'application/problem+json' } },
    )
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response))

    const request = requestJson('/api/appointments', isAppointment, {
      method: 'POST',
      body: { hospitalId: 'demo', sessionId: 'morning' },
    })

    await expect(request).rejects.toMatchObject({
      status: 409, code: 'ONLINE_CAPACITY_FULL', message: expect.not.stringContaining('Private'),
    })
    const init = vi.mocked(fetch).mock.calls[0]?.[1]
    expect(new Headers(init?.headers).get('Content-Type')).toBe('application/json')
    expect(JSON.parse(String(init?.body))).toEqual({ hospitalId: 'demo', sessionId: 'morning' })
  })

  it('rejects an empty 401 even if a caller would accept an empty success', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 401 })))
    const empty = (data: unknown): data is undefined => data === undefined
    await expect(requestJson('/api/auth/me', empty)).rejects.toMatchObject({ status: 401 })
  })

  it.each(['bad json', '{"hospitalId":123}', '[{"hospitalId":42}]'])(
    'rejects an unusable success response (%s)', async body => {
      vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(body)))
      await expect(requestJson('/api/public/hospitals', isHospitalList))
        .rejects.toMatchObject({ code: 'INVALID_RESPONSE' })
    },
  )

  it('keeps an abort distinct from a failed request', async () => {
    const abort = new DOMException('Cancelled', 'AbortError')
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(abort))
    await expect(requestJson('/api/public/hospitals', isHospitalList)).rejects.toBe(abort)
  })
})

function isAppointment(value: unknown): value is { appointmentId: string } {
  return !!value && typeof value === 'object' && 'appointmentId' in value
    && typeof value.appointmentId === 'string'
}
