import type {
  ApplicationClientData,
  ApplicationClientLocation,
} from '@/service/application-client-lookup-service'
import type { ApplicationCodeOption } from '@/service/provincial-application-items-service'
import type { SearchOption } from '@/service/search-options-service'
import {
  atMostOneDecimalFieldError,
  firstValidationError,
  maxNumericValueFieldError,
  numericFieldError,
  requiredFieldError,
} from '@/pages/shared/create-form-utils'

const CLIENT_NUMBER_PATTERN = /^\d{1,8}$/

export const CLIENT_LOOKUP_UNAVAILABLE_MESSAGE =
  'Client details could not be retrieved. Existing selections were preserved. Please try again.'

const comparableClientNumber = (value: string): string => {
  const normalized = value.trim()
  return CLIENT_NUMBER_PATTERN.test(normalized) ? normalized.padStart(8, '0') : normalized
}

export const clientLookupNumbersMatch = (left: string, right: string): boolean =>
  comparableClientNumber(left) === comparableClientNumber(right)

/** A client location as one comparable key, blank until both parts are chosen. */
export const clientLocationKey = (clientNumber: string, locationCode: string): string => {
  const normalizedLocationCode = locationCode.trim()
  return clientNumber.trim() && normalizedLocationCode
    ? `${comparableClientNumber(clientNumber)}|${normalizedLocationCode}`
    : ''
}

export const isSelectableClientLocation = (location: ApplicationClientLocation): boolean =>
  location.locationCode !== '0'

/** A scale row's cascade split code as its scale type: C (coast), I (interior) or "-". */
export const displayScaleType = (cascadeSplitCode: string): string => {
  switch (cascadeSplitCode.trim().toUpperCase()) {
    case 'W':
      return 'C'
    case 'E':
      return 'I'
    default:
      return '-'
  }
}

/** A client as "NAME (ACRONYM) · number"; the number stands alone until the name loads. */
export const clientDisplayName = (
  clientData: Pick<ApplicationClientData, 'companyName' | 'clientAcronym'> | null,
  clientNumber: string,
): string => {
  const name = clientData?.companyName?.trim() ?? ''
  const acronym = clientData?.clientAcronym?.trim() ?? ''
  const number = clientNumber.trim()
  const label = name && acronym ? `${name} (${acronym})` : name
  return label && number ? `${label} · ${number}` : label || number
}

export const clientLocationLabel = (
  locationCode: string,
  locationName: string,
  resolvedLocationName = '',
): string => {
  const code = locationCode.trim()
  const optionName = locationName.trim()
  const name =
    !optionName || optionName === code ? resolvedLocationName.trim() || optionName : optionName
  if (!code) {
    return name
  }
  if (!name || name === code || name.startsWith(`${code} - `)) {
    return name || code
  }
  return `${code} - ${name}`
}

export const resolveClientLocationCode = (
  locations: ApplicationClientLocation[],
  currentCode: string,
): string => {
  const normalizedCurrentCode = currentCode.trim()
  if (
    normalizedCurrentCode &&
    locations.some(
      (location) =>
        isSelectableClientLocation(location) && location.locationCode === normalizedCurrentCode,
    )
  ) {
    return normalizedCurrentCode
  }

  const selectedLocation = locations.find(
    (location) => isSelectableClientLocation(location) && location.selected,
  )
  if (selectedLocation) {
    return selectedLocation.locationCode
  }

  return locations.find(isSelectableClientLocation)?.locationCode ?? ''
}

export const productTypeRequiresLogDetails = (productTypeCode: string): boolean =>
  productTypeCode.trim().toUpperCase() === 'H'

export const averageLogVolumeFieldError = (value: string): string | undefined =>
  firstValidationError(
    () => requiredFieldError(value, 'Average log volume'),
    () => {
      const parsed = Number(value.trim())
      return value.trim() && Number.isFinite(parsed) && parsed < 0
        ? 'Average log volume must be greater than or equal to 0.'
        : null
    },
    () => numericFieldError(value, 'Average log volume'),
    () => maxNumericValueFieldError(value, 99.9, 'Average log volume'),
    () => atMostOneDecimalFieldError(value, 'Average log volume'),
  )

export const isAgentApplicant = (applicantTypeCode: string): boolean => applicantTypeCode === 'A'

export const codeOptionLabel = (option: ApplicationCodeOption): string =>
  option.description && option.description !== option.code
    ? `${option.code} - ${option.description}`
    : option.code

export const toSearchOption = (option: ApplicationCodeOption): SearchOption => ({
  value: option.code,
  label: codeOptionLabel(option),
})

export const toApplicationCodeOption = (option: SearchOption): ApplicationCodeOption => ({
  code: option.value,
  description: option.label,
})
