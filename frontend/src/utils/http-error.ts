import { isRecord } from './record'

export const getResponseStatus = (error: unknown): number | undefined => {
  if (!isRecord(error) || !isRecord(error.response)) {
    return undefined
  }

  const { status } = error.response
  return typeof status === 'number' ? status : undefined
}

/**
 * True only when the server rejected the request (4xx). A 5xx can come from a proxy after the
 * server committed the work, so it leaves the outcome as unknown as a lost response does.
 */
export const isClientErrorResponse = (error: unknown): boolean => {
  const status = getResponseStatus(error)
  return status !== undefined && status >= 400 && status < 500
}

export const getResponseMessage = (error: unknown): string | undefined => {
  if (!isRecord(error) || !isRecord(error.response) || !isRecord(error.response.data)) {
    return undefined
  }

  const { message } = error.response.data
  return typeof message === 'string' && message.trim() ? message.trim() : undefined
}

export const RECORD_BUSY_MESSAGE =
  'An earlier change to this record is still saving. Wait a few minutes, then try again.'

// An earlier create may still commit, so a retry from this page could add a second permit.
export const PERMIT_CREATE_BUSY_MESSAGE =
  "An earlier change to this exemption is still saving, so this permit wasn't created. Wait a few minutes, then reload this exemption and check the Permits tab before trying again."

/** A save the server turned away, unapplied, because another save on the record is still running. */
export const isRecordBusyError = (error: unknown): boolean =>
  getResponseStatus(error) === 503 &&
  isRecord(error) &&
  isRecord(error.response) &&
  isRecord(error.response.data) &&
  error.response.data.code === 'RECORD_BUSY'

export const saveFailureMessage = (error: unknown, fallback: string): string =>
  isRecordBusyError(error) ? RECORD_BUSY_MESSAGE : fallback
