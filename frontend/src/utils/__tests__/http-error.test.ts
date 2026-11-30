import { describe, expect, it } from 'vitest'
import {
  getResponseMessage,
  getResponseStatus,
  isRecordBusyError,
  RECORD_BUSY_MESSAGE,
  saveFailureMessage,
} from '@/utils/http-error'

const busyError = { response: { status: 503, data: { code: 'RECORD_BUSY' } } }

describe('http error utilities', () => {
  it('returns numeric response status from error-like records', () => {
    expect(getResponseStatus({ response: { status: 403 } })).toBe(403)
  })

  it('ignores missing or non-numeric response status values', () => {
    expect(getResponseStatus(null)).toBeUndefined()
    expect(getResponseStatus({})).toBeUndefined()
    expect(getResponseStatus({ response: { status: '403' } })).toBeUndefined()
  })

  it('returns a trimmed response message', () => {
    expect(
      getResponseMessage({ response: { data: { message: ' Invalid schedule order. ' } } }),
    ).toBe('Invalid schedule order.')
  })

  it('ignores missing, blank, or non-string response messages', () => {
    expect(getResponseMessage(null)).toBeUndefined()
    expect(getResponseMessage({ response: { data: { message: '   ' } } })).toBeUndefined()
    expect(getResponseMessage({ response: { data: { message: ['Invalid'] } } })).toBeUndefined()
  })

  it('recognises only a 503 that names a busy record', () => {
    expect(isRecordBusyError(busyError)).toBe(true)
    expect(isRecordBusyError({ response: { status: 503, data: { title: 'Busy' } } })).toBe(false)
    expect(isRecordBusyError({ response: { status: 409, data: { code: 'RECORD_BUSY' } } })).toBe(
      false,
    )
    expect(isRecordBusyError(new Error('connection lost'))).toBe(false)
  })

  it('gives the busy message for a busy record and the fallback otherwise', () => {
    expect(saveFailureMessage(busyError, 'Unable to save shipping.')).toBe(RECORD_BUSY_MESSAGE)
    expect(saveFailureMessage({ response: { status: 503 } }, 'Unable to save shipping.')).toBe(
      'Unable to save shipping.',
    )
  })
})
