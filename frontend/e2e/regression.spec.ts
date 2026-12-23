import {
  expect,
  type APIResponse,
  type BrowserContext,
  type Locator,
  type Page,
  type Route,
  test,
} from '@playwright/test'
import { Result, type CarbonIconType } from '@carbon/icons-react'
import { createElement } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import {
  collectApiServerErrors,
  deleteWithCsrf,
  expectAccessiblePage,
  expectInvalidApplicationCreateValidation,
  fetchSessionCapabilities,
  getWithAuth,
  hasIdirCredentials,
  isSafeCredentialedRegressionBaseUrl,
  loginWithIdir,
  postReadOnlyReportWithCsrf,
  postWithCsrf,
  putWithCsrf,
  redactedTextSnippet,
} from './utils/regression-auth'
import { E2E_TIMEOUT_MS } from './playwright-config'
import { E2E_BASE_URL } from './utils'
import { redirectExternalLogoutToLoginShell } from './utils/logout'
import { FRONTEND_RECOVERY_TIMEOUT_MS, gotoWithRecovery } from './utils/navigation'
import {
  regressionSubmissionFile,
  regressionSubmissionVariants,
  resolveRegressionSubmission,
  type RegressionSubmissionVariant,
} from './utils/regression-fixtures'
import {
  businessDateParts,
  formatBusinessIsoDate,
  formatIsoDateLabel,
  formatIsoDateParts,
} from '../src/utils/date'

const sideNavSection = (name: string) =>
  `.csp-side-nav__section:has(.cds--side-nav__submenu .cds--side-nav__submenu-title:text-is("${name}"))`

const tableRowBackgrounds = (row: Locator): Promise<string[]> =>
  row.evaluate((element) =>
    Array.from(element.querySelectorAll('td'), (cell) => getComputedStyle(cell).backgroundColor),
  )

const exactSearchResultCountLabel = (total: number, resultName: string): string => {
  const formattedTotal = new Intl.NumberFormat('en-CA').format(total)
  return `${formattedTotal} ${resultName}${total === 1 ? '' : 's'} found`
}

const exactTextPattern = (text: string): RegExp =>
  new RegExp(`^${text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`)

// The value of a read-only record field: <dl><dt>label</dt><dd>value</dd></dl>.
const recordFieldValue = (scope: Locator, label: string): Locator =>
  scope
    .locator('dl.record-field')
    .filter({ has: scope.page().locator('dt', { hasText: exactTextPattern(label) }) })
    .locator('dd')

const carbonIconPathData = (icon: CarbonIconType): string[] =>
  Array.from(
    renderToStaticMarkup(createElement(icon)).matchAll(/\sd="([^"]+)"/g),
    (match) => match[1],
  )

const svgPathData = (svg: Locator): Promise<string[]> =>
  svg.evaluate((element) =>
    Array.from(element.querySelectorAll('path'), (path) => path.getAttribute('d') ?? ''),
  )

// A search with no results shows only its empty state. The count stays in a visually hidden
// toolbar for screen readers, and there is no pagination.
const expectOnlyEmptySearchState = async (page: Page, resultName: string): Promise<void> => {
  const results = page.getByRole('region', { name: 'Search results', exact: true })
  await expect(results.getByRole('heading', { name: 'No results found', exact: true })).toBeVisible(
    { timeout: 30_000 },
  )
  await expect(results.getByRole('table')).toHaveCount(0)
  const toolbar = results.locator('.legacy-search-table-toolbar')
  await expect(toolbar).toHaveClass(/(^|\s)cds--visually-hidden(\s|$)/)
  await expect(toolbar.locator('.legacy-search-result-count')).toHaveText(`0 ${resultName}s found`)
  expect(
    await toolbar.evaluate((element) => {
      const bounds = element.getBoundingClientRect()
      return bounds.width <= 1 && bounds.height <= 1
    }),
    `the ${resultName} count toolbar should not take visible space`,
  ).toBe(true)
  await expect(results.locator('.cds--pagination, .cds--pagination-skeleton')).toHaveCount(0)
}

// Aborts writes to the matching API paths, so a UI check that only validates or opens a dialog
// cannot save or send anything. Reads pass through; release the routes when the check is done.
const blockRegressionWrites = async (
  page: Page,
  patterns: string[],
): Promise<{ attemptedWrites: string[]; release: () => Promise<void> }> => {
  const attemptedWrites: string[] = []
  const blockWrites = async (route: Route): Promise<void> => {
    const request = route.request()
    if (['GET', 'HEAD', 'OPTIONS'].includes(request.method())) {
      await route.fallback()
      return
    }
    attemptedWrites.push(`${request.method()} ${new URL(request.url()).pathname}`)
    await route.abort()
  }
  for (const pattern of patterns) {
    await page.route(pattern, blockWrites)
  }
  return {
    attemptedWrites,
    release: async () => {
      for (const pattern of patterns) {
        await page.unroute(pattern, blockWrites)
      }
    },
  }
}

const expectFsptsUploadLayout = async (page: Page): Promise<void> => {
  const metrics = await page.evaluate(() => {
    const rect = (selector: string) => {
      const element = document.querySelector(selector)
      if (!element) {
        return null
      }
      const bounds = element.getBoundingClientRect()
      return {
        left: bounds.left,
        right: bounds.right,
        height: bounds.height,
      }
    }

    return {
      root: rect('.admin-upload-fspts-page'),
      header: rect('.admin-upload-fspts-header'),
      progress: rect('.admin-upload-fspts-header .admin-upload-progress'),
      content: rect('.admin-upload-fspts-content'),
      clientWidth: document.documentElement.clientWidth,
      scrollWidth: document.documentElement.scrollWidth,
    }
  })

  expect(metrics.root).not.toBeNull()
  expect(metrics.header).not.toBeNull()
  expect(metrics.progress).not.toBeNull()
  expect(metrics.content).not.toBeNull()

  const root = metrics.root!
  const header = metrics.header!
  const progress = metrics.progress!
  const content = metrics.content!

  expect(Math.abs(header.left - root.left)).toBeLessThanOrEqual(1)
  expect(Math.abs(header.right - root.right)).toBeLessThanOrEqual(1)
  expect(Math.abs(progress.left - root.left)).toBeLessThanOrEqual(1)
  expect(Math.abs(progress.right - root.right)).toBeLessThanOrEqual(1)
  expect(Math.abs(content.left - root.left)).toBeLessThanOrEqual(1)
  expect(Math.abs(content.right - root.right)).toBeLessThanOrEqual(1)
  expect(header.height).toBeLessThanOrEqual(220)
  expect(metrics.scrollWidth).toBe(metrics.clientWidth)
}

const asStringArray = (value: unknown): string[] =>
  Array.isArray(value) ? value.map((item) => String(item)) : []

const hasAdminRole = (roles: string[]): boolean =>
  roles.some((role) => role === 'ADMIN' || role === 'LEXIS_ADMIN')

const hasGrantedAction = (actions: string[], action: string): boolean => {
  const normalizedAction = action.toLowerCase().replace(/^\//, '')
  return actions.some((item) => item.toLowerCase().replace(/^\//, '') === normalizedAction)
}

const asRecordArray = (value: unknown): Record<string, unknown>[] =>
  Array.isArray(value)
    ? value.filter(
        (item): item is Record<string, unknown> =>
          Boolean(item) && typeof item === 'object' && !Array.isArray(item),
      )
    : []

const optionCode = (option: Record<string, unknown>): string => String(option.code ?? '').trim()
const optionName = (option: Record<string, unknown>): string => String(option.name ?? '').trim()

const safeUrlForLog = (rawUrl: string): string => {
  try {
    const url = new URL(rawUrl)
    return `${url.origin}${url.pathname}`
  } catch {
    return '[unparseable-url]'
  }
}

const isSharedTestRegressionBaseUrl = (rawUrl: string): boolean => {
  try {
    return new URL(rawUrl).hostname.toLowerCase() === 'nr-lexis-test.apps.gold.devops.gov.bc.ca'
  } catch {
    return false
  }
}

type ReviewStatusResponse = {
  updated?: boolean
  valid?: boolean
  statusCode?: string | null
  remark?: string | null
  message?: string | null
}

type EmailActionResponse = {
  success?: boolean
  message?: string | null
}

type ApplicationSubmissionResponse = {
  status?: string
  message?: string | null
  applicationNumber?: number | null
  packageNumber?: string | null
  scaleRows?: number
  errors?: unknown
}

type ApplicationPersistenceResponse = {
  valid?: boolean
  message?: string | null
  applicationNumber?: number | null
  errors?: unknown
  warnings?: unknown
}

type ApplicationSummaryResponse = {
  applicationNumber?: number | null
  applicationDate?: string | null
  termDays?: number | null
  receivedDate?: string | null
  applicationVolume?: number | null
  averageLogVolume?: number | null
  productLocation?: string | null
  exportScheduleId?: number | null
  agentClientNumber?: string | null
  agentClientLocationCode?: string | null
  ownerClientNumber?: string | null
  ownerClientLocationCode?: string | null
  exemptionReasonCode?: string | null
  applicationStatusCode?: string | null
  applicantTypeCode?: string | null
  orgUnitNumber?: number | null
  productTypeCode?: string | null
  jurisdictionCode?: string | null
  growthTypeCode?: string | null
  agentContactName?: string | null
  ownerContactName?: string | null
  oicIndicator?: string | null
}

type OfferPersistenceResponse = {
  success?: boolean
  message?: string | null
  applicationNumber?: number | null
  exportPurchaseOfferNumber?: number | null
  sendEmail?: boolean
  errors?: unknown
  warnings?: unknown
}

type ExemptionPreviewResponse = {
  valid?: boolean
  exemptionTypeCode?: string | null
  exemptionStatusCode?: string | null
  approvedVolume?: string | null
  expiryDate?: string | null
  applicationNumbers?: unknown
  errors?: unknown
}

type ExemptionPersistenceResponse = {
  success?: boolean
  message?: string | null
  exemptionNumber?: string | null
  errors?: unknown
  warnings?: unknown
}

type ExemptionApprovalResponse = {
  success?: boolean
  valid?: boolean
  errorMessage?: string | null
  errors?: unknown
  warnings?: unknown
}

type RelationshipMutationResponse = {
  success?: boolean
  message?: string | null
  errors?: unknown
  warnings?: unknown
}

type ExemptionApplicationsResponse = {
  applications?: unknown
}

type PermitMutationResponse = RelationshipMutationResponse & {
  permitNumber?: number | string | null
  permitStatus?: string | null
}

type ShippingReferenceOptionsResponse = {
  countries?: unknown
  transportTypes?: unknown
  ports?: unknown
}

type LexisUploadResponse = {
  uploadType?: string
  fileName?: string | null
  fileSize?: number
  status?: string
  message?: string | null
}

type RegressionUploadFile = {
  name: string
  mimeType: string
  buffer: Buffer
}

type PackageScaleResponse = {
  id?: string | null
  scaleId?: string | null
  scaleDetailId?: string | null
}

type DeleteResponse = {
  success?: boolean
}

type RemoveDocumentResponse = {
  success?: string
}

type RemarkPersistenceResponse = {
  status?: string
  message?: string | null
}

type ApplicationReviewSearchOptionsResponse = {
  productTypes?: unknown
  regions?: unknown
  reviewStatuses?: unknown
}

type ApplicationReviewSearchResponse = {
  results?: unknown
  total?: number
  page?: number
  size?: number
}

type ApplicationReviewPreviewResponse = {
  results?: unknown
  hasNext?: boolean
  page?: number
  size?: number
}

type SearchCountResponse = {
  total?: number
}

type SessionActionAccessResponse = {
  authenticated?: boolean
  action?: string
  granted?: boolean
}

type GenericSearchResponse = {
  results?: unknown
  total?: number
  page?: number
  size?: number
}

type AdminPolicyMutationResponse = {
  success?: boolean
  lexisFeePolicyId?: number | string | null
  lexisFILPolicyId?: number | string | null
  effectiveDate?: string | null
  orgUnitNo?: number | string | null
  percentIncrease?: number | string | null
  filPercent?: number | string | null
  entryUserId?: string | null
  entryTimestamp?: string | null
  updateUserId?: string | null
  updateTimestamp?: string | null
  errors?: unknown
}

type GenericOptionsResponse = Record<string, unknown>
type ReferenceDataResponse = unknown[]

type JsonWithStatus<T> = {
  status: number
  payload: T
}

type VersionedJson<T> = {
  payload: T
  version: string
}

type CleanupHandle = {
  complete: () => void
}

class RegressionCleanupStack {
  private readonly tasks: Array<{
    label: string
    active: boolean
    cleanup: () => Promise<void>
  }> = []

  defer(label: string, cleanup: () => Promise<void>): CleanupHandle {
    const task = { label, active: true, cleanup }
    this.tasks.push(task)
    return {
      complete: () => {
        task.active = false
      },
    }
  }

  async run(): Promise<Error[]> {
    const failures: Error[] = []
    for (const task of [...this.tasks].reverse()) {
      if (!task.active) {
        continue
      }
      try {
        await task.cleanup()
        task.active = false
      } catch (error) {
        failures.push(
          new Error(`${task.label}: ${error instanceof Error ? error.message : String(error)}`, {
            cause: error,
          }),
        )
      }
    }
    return failures
  }
}

const throwRegressionFailures = (summary: string, failures: Error[]): void => {
  if (failures.length === 0) {
    return
  }
  if (failures.length === 1) {
    throw failures[0]
  }

  const details = failures.map((failure, index) => `${index + 1}. ${failure.message}`).join('\n')
  throw new Error(`${summary}\n${details}`, {
    cause: new AggregateError(failures, summary),
  })
}

const missingApplicationNumber = '999999999'
const virusScanRejectionMessage =
  'File did not pass the security scan. Check it with your own antivirus software, or upload a different copy.'
const regressionClientEmail = 'lexis-regression@example.test'
const regressionEmailRemark = 'test 123'
const naturalResourceRegionCodes = ['1903', '1904', '1905', '1906', '1907', '1908', '1909', '1910']
const sessionExpiredEventName = 'lexis:session-expired'
const isoDatePattern = /^\d{4}-\d{2}-\d{2}$/
const landingSubtitle = 'Log Exemption Information System'
const advertisingListReportEndpoint = '/api/lexis/reports/biweeklyListing'
const recordVersionHeader = 'X-Lexis-Record-Version'
const regressionSpeciesCode = 'HE'
const offerSavedMessage = 'The purchase offer was saved successfully.'
const offerUpdatedMessage = 'The purchase offer was updated successfully.'
const offerEmailQueuedNotice =
  'An email notification is queued for the applicant and the regional office.'

// A save that queues an email without a warning says so after the save message.
const expectedOfferMessage = (result: OfferPersistenceResponse, message: string): string =>
  result.sendEmail && asStringArray(result.warnings).length === 0
    ? `${message} ${offerEmailQueuedNotice}`
    : message

const uniqueRegressionFutureDate = (salt = 0): string => {
  const rawSeed = process.env.GITHUB_RUN_ID ?? Date.now().toString()
  const parsedSeed = Number(rawSeed.slice(-8))
  const runSeed = Number.isFinite(parsedSeed) ? parsedSeed : Date.now()
  const parsedAttempt = Number(process.env.GITHUB_RUN_ATTEMPT ?? '1')
  const runAttempt = Number.isFinite(parsedAttempt) ? parsedAttempt : 1
  const date = new Date()
  const futureOffsetDays = 3_650 + ((runSeed + runAttempt * 97) % 3_650) + salt
  date.setUTCDate(date.getUTCDate() + futureOffsetDays)
  return formatBusinessIsoDate(date)
}

const legacyTenureReportDateRange = (): { fromDate: string; toDate: string } => {
  const today = businessDateParts()
  const previousMonth = new Date(Date.UTC(today.year, today.month - 1, 0))
  return {
    fromDate: formatIsoDateParts(today.year - 1, today.month, 1),
    toDate: formatIsoDateParts(
      previousMonth.getUTCFullYear(),
      previousMonth.getUTCMonth() + 1,
      previousMonth.getUTCDate(),
    ),
  }
}

const noDataRegressionReportDateRange = (): { fromDate: string; toDate: string } => {
  // Exercise deployed Oracle/Jasper rendering without exporting a broad set of TEST records.
  const futureDate = uniqueRegressionFutureDate(31)
  return { fromDate: futureDate, toDate: futureDate }
}

const expectNaturalResourceRegions = (value: unknown, source: string): void => {
  const regions = asRecordArray(value)
  const codes = regions.map(optionCode).sort()

  expect(codes, `${source} should expose only the eight natural resource regions`).toEqual(
    naturalResourceRegionCodes,
  )
  for (const region of regions) {
    expect(optionName(region), `${source} region names should be explicit`).toContain(
      'Natural Resource Region',
    )
  }
}

const expectFutureScheduleOptions = (
  schedules: Record<string, unknown>[],
  source: string,
): void => {
  const today = formatBusinessIsoDate()

  expect(
    schedules.length,
    `${source} should expose at least one future list date`,
  ).toBeGreaterThanOrEqual(1)

  for (const schedule of schedules) {
    const scheduleDate = optionName(schedule)
    expect(scheduleDate, `${source} schedule names should be ISO dates`).toMatch(isoDatePattern)
    expect(scheduleDate >= today, `${source} should not expose previous list dates`).toBe(true)
  }
}

const expectApplicationScheduleOptions = (value: unknown, source: string): void => {
  const schedules = asRecordArray(value)

  expect(
    schedules.length,
    `${source} should include blank plus dated schedules`,
  ).toBeGreaterThanOrEqual(2)
  const blankSchedule = schedules[schedules.length - 1]
  expect(optionCode(blankSchedule), `${source} last schedule option should be blank`).toBe('')
  expect(optionName(blankSchedule), `${source} last schedule option should be labeled Blank`).toBe(
    'Blank',
  )
  for (const schedule of schedules.filter((candidate) => optionCode(candidate))) {
    expect(optionName(schedule), `${source} schedule names should be ISO dates`).toMatch(
      isoDatePattern,
    )
  }
}

const expectReportScheduleOptions = (value: unknown, source: string): void => {
  const schedules = asRecordArray(value)
  const today = formatBusinessIsoDate()

  expect(schedules, `${source} should expose the current and next list boundaries`).toHaveLength(2)
  expect(
    schedules.every((schedule) => optionCode(schedule)),
    `${source} should expose dated schedules only`,
  ).toBe(true)
  const scheduleDates = schedules.map(optionName)
  for (const scheduleDate of scheduleDates) {
    expect(scheduleDate, `${source} schedule names should be ISO dates`).toMatch(isoDatePattern)
  }
  expect(
    scheduleDates[0] <= today,
    `${source} first boundary should start the current reporting period`,
  ).toBe(true)
  expect(
    scheduleDates[1] > today,
    `${source} second boundary should start the next reporting period`,
  ).toBe(true)
  expect(
    scheduleDates[0] < scheduleDates[1],
    `${source} schedule boundaries should be ascending`,
  ).toBe(true)
}

const expectLoginShell = async (page: Page, source: string): Promise<void> => {
  const baseOrigin = new URL(E2E_BASE_URL).origin

  try {
    await expect(page.getByRole('button', { name: /log in with idir/i })).toBeVisible({
      timeout: 60_000,
    })
  } catch (error) {
    const currentUrl = page.url()
    if (/loginproxy\.gov\.bc\.ca/i.test(currentUrl)) {
      throw new Error(
        `${source} did not return from LoginProxy to the LEXIS login shell: ${safeUrlForLog(currentUrl)}`,
      )
    }
    if (currentUrl.startsWith(`${baseOrigin}/unauthorized`)) {
      throw new Error(
        `${source} landed on the LEXIS unauthorized page: ${safeUrlForLog(currentUrl)}`,
      )
    }
    throw error
  }

  expect(new URL(page.url()).origin).toBe(baseOrigin)
  await expect(page.getByRole('button', { name: /log in with business bceid/i })).toBeVisible()
  await expect(page.getByRole('heading', { level: 1, name: 'LEXIS' })).toBeVisible()
  await expect(page.getByText(landingSubtitle, { exact: true })).toBeVisible()
  await expect(
    page.getByText('Manage provincial log applications for exemptions, offers and permits.'),
  ).toBeVisible()
  await expect(page.getByRole('img', { name: 'Government of British Columbia' })).toBeVisible()
  const supportingImage = page.locator('.landing-img')
  await expect(supportingImage).toBeVisible()
  await expect(supportingImage).toHaveAttribute('alt', '')
}

const expectLogoutRoundTrip = async (
  page: Page,
  source: string,
  trigger: () => Promise<unknown>,
): Promise<void> => {
  const baseOrigin = new URL(E2E_BASE_URL).origin

  // The sign-out request is answered before it leaves, so the page never shows another origin.
  await Promise.all([
    page.waitForRequest(
      (request) => request.isNavigationRequest() && new URL(request.url()).origin !== baseOrigin,
      { timeout: 30_000 },
    ),
    trigger(),
  ])
  await expectLoginShell(page, source)
}

const uniqueRegressionPackageNumber = (): string => {
  const timestamp = Date.now().toString(36).toUpperCase().slice(-7)
  const suffix = Math.random()
    .toString(36)
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, 4)
  return `E2E-${timestamp}-${suffix}`
}

const antivirusTestPayloadHex =
  '58354f2150254041505b345c505a58353428505e2937434329377d2445494341522d5354414e444152442d414e544956495255532d544553542d46494c452124482b482a'

const antivirusTestPayload = (): Buffer => Buffer.from(antivirusTestPayloadHex, 'hex')

const antivirusTestPdfPayload = (): Buffer =>
  Buffer.concat([
    Buffer.from(
      `%PDF-1.7
1 0 obj
<< /Type /Catalog /Pages 2 0 R /Names << /EmbeddedFiles << /Names [(antivirus-test.com) 5 0 R] >> >> >>
endobj
2 0 obj
<< /Type /Pages /Kids [3 0 R] /Count 1 >>
endobj
3 0 obj
<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 144] /Contents 4 0 R >>
endobj
4 0 obj
<< /Length 0 >>
stream

endstream
endobj
5 0 obj
<< /Type /Filespec /F (antivirus-test.com) /EF << /F 6 0 R >> >>
endobj
6 0 obj
<< /Type /EmbeddedFile /Length ${antivirusTestPayload().length} >>
stream
`,
      'ascii',
    ),
    antivirusTestPayload(),
    Buffer.from(
      `
endstream
endobj
trailer
<< /Root 1 0 R >>
%%EOF
`,
      'ascii',
    ),
  ])

const infectedApplicationSubmissionFiles = (): RegressionUploadFile[] => [
  {
    name: 'antivirus-test-application-import.xml',
    mimeType: 'application/xml',
    buffer: antivirusTestPayload(),
  },
  {
    name: 'antivirus-test-application-import.geojson',
    mimeType: 'application/geo+json',
    buffer: antivirusTestPayload(),
  },
]

const infectedApplicationDocumentPdf = (): RegressionUploadFile => ({
  name: 'antivirus-test-application-upload.pdf',
  mimeType: 'application/pdf',
  buffer: antivirusTestPdfPayload(),
})

// A valid 1x1 PNG.
const regressionPngBase64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC'

const acceptedApplicationDocuments = (date: string): RegressionUploadFile[] => [
  {
    // A PNG may carry data after its last chunk, and a file name may contain a colon.
    name: `test-${date} 10:30.png`,
    mimeType: 'image/png',
    buffer: Buffer.concat([
      Buffer.from(regressionPngBase64, 'base64'),
      Buffer.from(`trailing-data-test-${date}`, 'ascii'),
    ]),
  },
  {
    // Text saved as UTF-16 starts with a byte order mark.
    name: `test-${date}.csv`,
    mimeType: 'text/csv',
    buffer: Buffer.concat([
      Buffer.from([0xff, 0xfe]),
      Buffer.from('id,name\r\n1,test\r\n', 'utf16le'),
    ]),
  },
]

const adminNavigationSections: Array<{
  section: string
  links: string[]
}> = [
  {
    section: 'Provincial',
    links: [
      'Application review',
      'Create application',
      'Upload',
      'Application search',
      'Create exemption',
      'Exemption search',
      'Create offer',
      'Offer search',
      'Permit search',
    ],
  },
  {
    section: 'Federal',
    links: ['Application search'],
  },
  {
    section: 'Reports',
    links: [
      'Advertising list',
      'Offers report',
      'Permits report',
      'Transport report',
      'Species and grade report',
      'Tenure analysis report',
    ],
  },
  {
    section: 'Admin',
    links: ['Multiplication Factor', 'Non-appraised Sec.3 FIL%', 'Average market values'],
  },
]

const adminAccessiblePages: Array<[path: string, heading: RegExp]> = [
  ['/admin/policies/fee', /multiplication factor/i],
  ['/admin/policies/fil', /non-appraised sec\.3 fil%/i],
  ['/provincial/review', /^Application review$/],
  ['/provincial/application/create', /create new application/i],
  ['/provincial/application/upload', /^upload applications$/i],
  ['/provincial/application', /^Application search$/],
  ['/federal', /federal application search/i],
  ['/reports', /offers report/i],
  ['/admin/rtm/emslogamv/upload', /average market values/i],
]

const reportAccessiblePages: Array<[path: string, heading: RegExp]> = [
  ['/reports/biweeklyListing', /advertising list/i],
  ['/reports/offerReport', /offers report/i],
  ['/reports/permitLedgerReport', /permits report/i],
  ['/reports/transportReport', /transport report/i],
  ['/reports/speciesGradeReport', /species and grade report/i],
  ['/reports/tenureReport', /tenure analysis report/i],
]

// Prove intentionally retired report routes stay retired instead of treating them as accessible.
const retiredReportPages: Array<[path: string, heading: RegExp]> = [
  ['/reports/applicationReport', /application report/i],
  ['/reports/teacReport', /timber export advisory committee package report/i],
  ['/reports/exemptionReport', /exemption report/i],
  ['/reports/feeReport', /fee report/i],
]

const createWorkflowPages: Array<[path: string, heading: RegExp, saveLabel: string]> = [
  ['/provincial/application/create', /create new application/i, 'Save application'],
  ['/provincial/exemption/create', /create new exemption/i, 'Save exemption'],
  ['/provincial/offers/create', /create new offer/i, 'Save offer'],
]

const regionFilterPages: Array<[path: string, heading: RegExp]> = [
  ['/provincial/review?region=1903,1908', /^Application review$/],
  ['/provincial/application?region=1903,1908', /^Application search$/],
  ['/provincial/exemption?region=1903,1908', /^Exemption search$/],
  ['/provincial/offers?region=1903,1908', /^Offer search$/],
  ['/provincial/permit?region=1903,1908', /^Permit search$/],
]

const searchPageSizeContracts: Array<{
  source: string
  path: string
  params: Record<string, string>
}> = [
  {
    source: 'application review search',
    path: '/api/lexis/application-reviews/search',
    params: { applicationNumber: missingApplicationNumber },
  },
  {
    source: 'provincial application search',
    path: '/api/lexis/applications/search',
    params: { applicationNumber: missingApplicationNumber },
  },
  {
    source: 'federal application search',
    path: '/api/lexis/federal/applications/search',
    params: { applicationNumber: missingApplicationNumber },
  },
  {
    source: 'exemption search',
    path: '/api/lexis/exemptions/search',
    params: { exemptionNumber: 'LEXIS-E2E-MISSING' },
  },
  {
    source: 'purchase offer search',
    path: '/api/lexis/purchase-offers/search',
    params: { packageNumber: 'LEXIS-E2E-MISSING' },
  },
  {
    source: 'permit search',
    path: '/api/lexis/permits/search',
    params: { permitNumber: 'LEXIS-E2E-MISSING' },
  },
]

const searchDefaultPageSizePages: Array<{
  source: string
  pagePath: string
  heading: RegExp
  searchPath: string
}> = [
  {
    source: 'application review search',
    pagePath: `/provincial/review?applicationNumber=${missingApplicationNumber}`,
    heading: /^Application review$/,
    searchPath: '/api/lexis/application-reviews/search',
  },
  {
    source: 'provincial application search',
    pagePath: `/provincial/application?applicationNumber=${missingApplicationNumber}`,
    heading: /^Application search$/,
    searchPath: '/api/lexis/applications/search',
  },
  {
    source: 'federal application search',
    pagePath: `/federal?applicationNumber=${missingApplicationNumber}`,
    heading: /federal application search/i,
    searchPath: '/api/lexis/federal/applications/search',
  },
  {
    source: 'exemption search',
    pagePath: '/provincial/exemption?exemptionNumber=LEXIS-E2E-MISSING',
    heading: /^Exemption search$/,
    searchPath: '/api/lexis/exemptions/search',
  },
  {
    source: 'purchase offer search',
    pagePath: '/provincial/offers?packageNumber=LEXIS-E2E-MISSING',
    heading: /^Offer search$/,
    searchPath: '/api/lexis/purchase-offers/search',
  },
  {
    source: 'permit search',
    pagePath: '/provincial/permit?permitNumber=LEXIS-E2E-MISSING',
    heading: /^Permit search$/,
    searchPath: '/api/lexis/permits/search',
  },
]

const deferredSearchCountPages: Array<{
  source: string
  pagePath: string
  heading: RegExp
  countPath: string
  resultName: string
}> = [
  {
    source: 'application review search',
    pagePath: '/provincial/review?page=1&pageSize=10',
    heading: /^Application review$/,
    countPath: '/api/lexis/application-reviews/search/count',
    resultName: 'application',
  },
  {
    source: 'provincial application search',
    pagePath: '/provincial/application?page=1&pageSize=10',
    heading: /^Application search$/,
    countPath: '/api/lexis/applications/search/count',
    resultName: 'application',
  },
  {
    source: 'federal application search',
    pagePath: '/federal?page=1&pageSize=10',
    heading: /federal application search/i,
    countPath: '/api/lexis/federal/applications/search/count',
    resultName: 'application',
  },
  {
    source: 'exemption search',
    pagePath: '/provincial/exemption?page=1&pageSize=10',
    heading: /^Exemption search$/,
    countPath: '/api/lexis/exemptions/search/count',
    resultName: 'exemption',
  },
  {
    source: 'purchase offer search',
    pagePath: '/provincial/offers?page=1&pageSize=10',
    heading: /^Offer search$/,
    countPath: '/api/lexis/purchase-offers/search/count',
    resultName: 'offer',
  },
  {
    source: 'permit search',
    pagePath: '/provincial/permit?page=1&pageSize=10',
    heading: /^Permit search$/,
    countPath: '/api/lexis/permits/search/count',
    resultName: 'permit',
  },
]

const requiredAdminActions = [
  '/lexisAgentAdmin',
  '/applicationSearch',
  'createApplication',
  'uploadApplicationSubmission',
  '/applicationsReview',
  '/federalApplicationSearch',
  '/offerReport',
]

const representativeAdminActions = [
  ...requiredAdminActions,
  '/lexisPolicyAdmin',
  '/lexisFILAdmin',
  '/fileApplicationUpload',
  '/fileExemptionUpload',
  '/filePermitUpload',
  'createOffer',
  'savePermit',
  'mofrListing',
]

const expandSideNavSection = async (page: Page, section: string): Promise<void> => {
  const sectionToggle = page
    .locator(sideNavSection(section))
    .getByRole('button', { name: section, exact: true })
  if ((await sectionToggle.getAttribute('aria-expanded')) === 'false') {
    await sectionToggle.click()
  }
}

const expectAdminNavigation = async (page: Page): Promise<void> => {
  for (const { section, links } of adminNavigationSections) {
    const navSection = page.locator(sideNavSection(section))
    await expect(navSection, `${section} navigation section should be visible`).toBeVisible()
    await expandSideNavSection(page, section)
    await expect(
      navSection.getByRole('link'),
      `${section} navigation should not include extra links`,
    ).toHaveCount(links.length)

    for (const linkName of links) {
      await expect(
        navSection.getByRole('link', { name: linkName }),
        `${section} link "${linkName}" should be visible`,
      ).toBeVisible()
    }
  }
}

const readJsonResponse = async <T>(response: APIResponse, expectedStatus = 200): Promise<T> => {
  const text = await response.text()
  expect(response.status(), redactedTextSnippet(text)).toBe(expectedStatus)
  return JSON.parse(text) as T
}

const readJsonResponseWithStatuses = async <T>(
  response: APIResponse,
  expectedStatuses: number[],
): Promise<JsonWithStatus<T>> => {
  const text = await response.text()
  const status = response.status()
  expect(expectedStatuses, redactedTextSnippet(text)).toContain(status)
  return {
    status,
    payload: JSON.parse(text) as T,
  }
}

const expectStaleRecordResponse = (
  response: JsonWithStatus<Record<string, unknown>>,
  recordType: string,
  recordId: string,
): void => {
  expect(response.status).toBe(409)
  expect(response.payload.code).toBe('STALE_RECORD')
  expect(response.payload.recordType).toBe(recordType)
  expect(response.payload.recordId).toBe(recordId)
}

const requiredString = (value: unknown, label: string): string => {
  if (value === null || value === undefined || String(value).trim() === '') {
    throw new Error(`${label} was missing from the TEST regression record.`)
  }
  return String(value).trim()
}

const versionHeaders = (version: string): Record<string, string> => ({
  [recordVersionHeader]: version,
})

const readVersionedJson = async <T>(page: Page, path: string): Promise<VersionedJson<T>> => {
  const response = await getWithAuth(page, path)
  const payload = await readJsonResponse<T>(response)
  const version = response.headers()[recordVersionHeader.toLowerCase()]?.trim() ?? ''
  expect(version, `${path} should return ${recordVersionHeader}`).not.toBe('')
  return { payload, version }
}

const readPermitVersionedJson = async <T>(
  page: Page,
  permitNumber: number,
): Promise<VersionedJson<T>> => {
  const detailPath = `/api/lexis/permits/${permitNumber}`
  const editContextPath = '/api/lexis/rpc/permit-details/edit-context'
  const [detailResponse, editContextResponse] = await Promise.all([
    getWithAuth(page, detailPath),
    getWithAuth(page, editContextPath, {
      params: { permitNumber: String(permitNumber) },
    }),
  ])
  const payload = await readJsonResponse<T>(detailResponse)
  await readJsonResponse<Record<string, unknown>>(editContextResponse)
  const version = editContextResponse.headers()[recordVersionHeader.toLowerCase()]?.trim() ?? ''
  expect(version, `${editContextPath} should return ${recordVersionHeader}`).not.toBe('')
  return { payload, version }
}

const currentOfferSchedule = async (page: Page): Promise<{ scheduleId: string }> => {
  const applicationOptions = await readJsonResponse<GenericOptionsResponse>(
    await getWithAuth(page, '/api/lexis/applications/search/options'),
  )
  const today = formatBusinessIsoDate()
  const currentSchedules = asRecordArray(applicationOptions.currentSchedules)
  expectApplicationScheduleOptions(currentSchedules, 'core lifecycle current list dates')
  const schedule = currentSchedules.find(
    (candidate) => optionCode(candidate) && optionName(candidate) <= today,
  )
  if (!schedule) {
    throw new Error(
      `TEST needs a current dated application schedule on or before ${today} for the core lifecycle regression.`,
    )
  }
  return {
    scheduleId: requiredString(optionCode(schedule), 'Current application schedule ID'),
  }
}

// An exemption number the create page can check, read from an existing record without changing it.
const assignedExemptionNumber = async (page: Page): Promise<string> => {
  const search = await readJsonResponse<GenericSearchResponse>(
    await getWithAuth(page, '/api/lexis/exemptions/search', {
      params: { page: '0', size: '25' },
    }),
  )
  const exemptionNumber = asRecordArray(search.results)
    .map((row) => String(row.exemptionNumber ?? '').trim())
    .find((value) => /^[\x21-\x7e]{1,8}$/.test(value) && value === value.toUpperCase())
  return requiredString(exemptionNumber, 'Existing exemption number of 8 characters or fewer')
}

const fetchApplicationSummary = async (
  page: Page,
  applicationNumber: number,
): Promise<ApplicationSummaryResponse> =>
  readJsonResponse<ApplicationSummaryResponse>(
    await getWithAuth(page, '/api/lexis/rpc/application-details/application-summary', {
      params: { applicationNumber: String(applicationNumber) },
    }),
  )

const applicationSummaryForm = (
  summary: ApplicationSummaryResponse,
  scheduleId: string,
  productLocation: string,
  endUseCode: string,
): Record<string, string> => ({
  applicationNumber: requiredString(summary.applicationNumber, 'Application number'),
  applicationDate: requiredString(summary.applicationDate, 'Application date'),
  receivedDate: requiredString(summary.receivedDate, 'Application received date'),
  termDays: requiredString(summary.termDays, 'Application term'),
  applicationVolume: requiredString(summary.applicationVolume, 'Application volume'),
  averageLogVolume: requiredString(summary.averageLogVolume, 'Average log volume'),
  exemptionReasonCode: requiredString(summary.exemptionReasonCode, 'Exemption reason'),
  productLocation,
  exportScheduleId: scheduleId,
  agentClientNumber: String(summary.agentClientNumber ?? ''),
  agentClientLocationCode: String(summary.agentClientLocationCode ?? ''),
  ownerClientNumber: requiredString(summary.ownerClientNumber, 'Owner client number'),
  ownerClientLocationCode: requiredString(summary.ownerClientLocationCode, 'Owner client location'),
  applicantType: requiredString(summary.applicantTypeCode, 'Applicant type'),
  orgUnitNumber: requiredString(summary.orgUnitNumber, 'Application organization'),
  productTypeCode: requiredString(summary.productTypeCode, 'Application product type'),
  growthTypeCode: requiredString(summary.growthTypeCode, 'Application growth type'),
  agentContactName: String(summary.agentContactName ?? ''),
  ownerContactName: requiredString(summary.ownerContactName, 'Owner contact'),
  oicIndicator: String(summary.oicIndicator ?? 'N'),
  applicationEndUseCode: endUseCode,
  applicationSelectedSpecies: regressionSpeciesCode,
})

const createApplicationForm = (
  template: ApplicationSummaryResponse,
  scheduleId: string,
  marker: string,
  endUseCode: string,
): Record<string, string> => ({
  applicationDate: formatBusinessIsoDate(),
  exemptionTerm: '30',
  dateReceived: formatBusinessIsoDate(),
  applicationVolume: '10',
  averageLogVolume: requiredString(template.averageLogVolume, 'Average log volume'),
  logLocation: marker,
  exportScheduleId: scheduleId,
  ownerApplicantType: 'O',
  ownerClientNumber: requiredString(template.ownerClientNumber, 'Owner client number'),
  ownerClientLocation: requiredString(template.ownerClientLocationCode, 'Owner client location'),
  ownerContactName: marker,
  exemptionReason: requiredString(template.exemptionReasonCode, 'Exemption reason'),
  region: requiredString(template.orgUnitNumber, 'Application organization'),
  productType: requiredString(template.productTypeCode, 'Application product type'),
  exportJurisdictionCode: 'P',
  ageClass: requiredString(template.growthTypeCode, 'Application growth type'),
  oicIndicator: 'N',
  applicationEndUseCode: endUseCode,
  applicationSelectedSpecies: regressionSpeciesCode,
  additionalRemarks: marker,
})

const rejectRegressionApplication = async (
  page: Page,
  applicationNumber: number,
  remark: string,
): Promise<void> => {
  const current = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/applications/${applicationNumber}`,
  )
  if (String(current.payload.applicationStatusCode ?? '').toUpperCase() === 'REJ') {
    return
  }
  const rejected = await readJsonResponse<ReviewStatusResponse>(
    await postWithCsrf(page, `/api/lexis/application-reviews/${applicationNumber}/status`, {
      headers: versionHeaders(current.version),
      data: {
        statusCode: 'REJ',
        remark,
        clientEmailAddress: regressionClientEmail,
      },
    }),
  )
  expect(rejected.valid).toBe(true)
  expect(rejected.updated).toBe(true)
  expect(rejected.statusCode).toBe('REJ')
}

const offerUpdateForm = (
  offerNumber: number,
  values: Record<string, string>,
): Record<string, string> => ({
  exportPurchaseOfferNumber: String(offerNumber),
  offerNumber: String(offerNumber),
  ...values,
})

const withdrawRegressionOffer = async (
  page: Page,
  offerNumber: number,
  marker: string,
): Promise<void> => {
  const current = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/purchase-offers/${offerNumber}`,
  )
  if (String(current.payload.offerWithdrawalDate ?? '').trim()) {
    return
  }
  const result = await readJsonResponse<OfferPersistenceResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/offer-details/offer/update', {
      headers: versionHeaders(current.version),
      form: offerUpdateForm(offerNumber, {
        offerWithdrawalDate: formatBusinessIsoDate(),
        withdrawReason: `${marker} cleanup`,
      }),
    }),
  )
  expect(result.success).toBe(true)
  expect(result.sendEmail).toBe(true)
  expect(result.message).toBe(expectedOfferMessage(result, offerUpdatedMessage))
  expect(asStringArray(result.errors)).toEqual([])
}

const exemptionUpdateForm = (
  detail: Record<string, unknown>,
  orgUnitNumber: string,
  values: Record<string, string> = {},
): Record<string, string> => ({
  exemptionNumber: requiredString(detail.exemptionNumber, 'Exemption number'),
  previousExemptionNumber: requiredString(detail.exemptionNumber, 'Previous exemption number'),
  approvedVolume: requiredString(detail.approvedVolume, 'Exemption approved volume'),
  approvalDate: String(detail.approvalDate ?? ''),
  expiryDate: String(detail.expiryDate ?? '').trim(),
  otherConditions: String(detail.otherConditions ?? ''),
  exemptionTypeCode: requiredString(detail.exemptionTypeCode, 'Exemption type'),
  exemptionStatusCode: requiredString(detail.exemptionStatusCode, 'Exemption status'),
  region: orgUnitNumber,
  ...values,
})

const exemptionContainsApplication = async (
  page: Page,
  exemptionNumber: string,
  applicationNumber: number,
): Promise<boolean> => {
  const response = await readJsonResponse<ExemptionApplicationsResponse>(
    await getWithAuth(page, '/api/lexis/rpc/exemption-details/applications', {
      params: { exemptionNumber },
    }),
  )
  return asRecordArray(response.applications).some(
    (application) => Number(application.applicationNumber) === applicationNumber,
  )
}

const unlinkRegressionExemptionApplication = async (
  page: Page,
  exemptionNumber: string,
  applicationNumber: number,
): Promise<void> => {
  if (!(await exemptionContainsApplication(page, exemptionNumber, applicationNumber))) {
    return
  }
  const current = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
  )
  const result = await readJsonResponse<RelationshipMutationResponse>(
    await deleteWithCsrf(page, '/api/lexis/rpc/exemption-details/application', {
      headers: versionHeaders(current.version),
      params: {
        applicationNumber: String(applicationNumber),
        exemptionNumber,
      },
    }),
  )
  expect(result.success).toBe(true)
  expect(asStringArray(result.errors)).toEqual([])
}

const linkRegressionExemptionApplication = async (
  page: Page,
  exemptionNumber: string,
  applicationNumber: number,
): Promise<void> => {
  if (await exemptionContainsApplication(page, exemptionNumber, applicationNumber)) {
    return
  }
  const current = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
  )
  const result = await readJsonResponse<RelationshipMutationResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/exemption-details/application', {
      headers: versionHeaders(current.version),
      form: {
        applicationNumber: String(applicationNumber),
        exemptionNumber,
      },
    }),
  )
  expect(result.success).toBe(true)
  expect(asStringArray(result.errors)).toEqual([])
}

const cancelRegressionExemption = async (
  page: Page,
  exemptionNumber: string,
  orgUnitNumber: string,
): Promise<void> => {
  const current = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
  )
  if (String(current.payload.exemptionStatusCode ?? '').toUpperCase() === 'CAN') {
    return
  }
  const result = await readJsonResponse<ExemptionPersistenceResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/exemption-details/exemption/update', {
      headers: versionHeaders(current.version),
      form: exemptionUpdateForm(current.payload, orgUnitNumber, {
        exemptionStatusCode: 'CAN',
      }),
    }),
  )
  expect(result.success).toBe(true)
  expect(asStringArray(result.errors)).toEqual([])
}

const shippingFixture = async (
  page: Page,
): Promise<{ transportType: string; portOfExport: string }> => {
  const options = await readJsonResponse<ShippingReferenceOptionsResponse>(
    await getWithAuth(page, '/api/lexis/shipping-reference-options'),
  )
  expect(asRecordArray(options.countries).some((country) => optionCode(country) === 'CA')).toBe(
    true,
  )
  const transportType = optionCode(asRecordArray(options.transportTypes)[0] ?? {})
  const portOfExport = optionCode(
    asRecordArray(options.ports).find((port) => optionCode(port) !== 'OT') ?? {},
  )
  expect(transportType, 'TEST needs an active transport type for permit regression.').not.toBe('')
  expect(portOfExport, 'TEST needs a non-Other port for permit regression.').not.toBe('')
  return { transportType, portOfExport }
}

const permitMutationForm = (
  permit: Record<string, unknown>,
  marker: string,
  shipping: { transportType: string; portOfExport: string },
  permitStatus?: string,
): Record<string, string> => ({
  permitNumber: String(permit.permitNumber ?? ''),
  permitStatus: permitStatus ?? String(permit.permitStatusCode ?? ''),
  permitIssueDate:
    String(permit.issueDate ?? '') || (permitStatus === 'COM' ? formatBusinessIsoDate() : ''),
  permitExpiryDate: String(permit.expiryDate ?? ''),
  permitRequestDate: String(permit.receivedDate ?? ''),
  exemptionNumber: String(permit.exemptionNumber ?? ''),
  permitReceiptNo: String(permit.receiptNumber ?? ''),
  permitRemarks: marker,
  permitTotalVolume: String(permit.permitVolume ?? ''),
  permitNumberOfPieces: String(permit.numberOfPieces ?? ''),
  oicPermitTotalPieces: '',
  oicPermitTotalVolume: '',
  orgUnitNumber: String(permit.orgUnitNumber ?? ''),
  ownerClientNumber: String(permit.ownerClientNumber ?? ''),
  ownerClientLocation: String(permit.ownerClientLocationCode ?? ''),
  agentClientNumber: String(permit.applicantClientNumber ?? ''),
  agentClientLocation: String(permit.agentClientLocationCode ?? ''),
  destinationCompanyName: 'LEXIS E2E REGRESSION',
  destinationCountry: 'CA',
  transportType: shipping.transportType,
  transportName: marker.slice(0, 26),
  estimatedShippingDate: formatBusinessIsoDate(),
  portOfExport: shipping.portOfExport,
  otherPortOfExport: '',
})

const permitMutationFailure = (result: PermitMutationResponse, fallback: string): string => {
  const details = [result.message, ...asStringArray(result.errors)]
    .map((value) => String(value ?? '').trim())
    .filter(Boolean)
  return details.length > 0 ? details.join(' ') : fallback
}

const reactivateRegressionPermit = async (
  page: Page,
  permitNumber: number,
  marker: string,
  shipping: { transportType: string; portOfExport: string },
): Promise<void> => {
  const current = await readPermitVersionedJson<Record<string, unknown>>(page, permitNumber)
  if (String(current.payload.permitStatusCode ?? '').toUpperCase() === 'ACT') {
    return
  }
  const result = await readJsonResponse<PermitMutationResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
      headers: versionHeaders(current.version),
      form: permitMutationForm(current.payload, marker, shipping, 'ACT'),
    }),
  )
  expect(
    result.success,
    permitMutationFailure(result, `Permit ${permitNumber} reactivation returned success=false.`),
  ).toBe(true)
  expect(result.permitStatus).toBe('ACT')
  expect(asStringArray(result.errors)).toEqual([])
}

const cancelRegressionPermit = async (
  page: Page,
  permitNumber: number,
  marker: string,
  shipping: { transportType: string; portOfExport: string },
): Promise<void> => {
  const current = await readPermitVersionedJson<Record<string, unknown>>(page, permitNumber)
  if (String(current.payload.permitStatusCode ?? '').toUpperCase() === 'CAN') {
    return
  }
  const result = await readJsonResponse<PermitMutationResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
      headers: versionHeaders(current.version),
      form: permitMutationForm(current.payload, marker, shipping, 'CAN'),
    }),
  )
  expect(
    result.success,
    permitMutationFailure(result, `Permit ${permitNumber} cancellation returned success=false.`),
  ).toBe(true)
  expect(result.permitStatus).toBe('CAN')
  expect(asStringArray(result.errors)).toEqual([])
}

const permitContainsApplication = async (
  page: Page,
  permitNumber: number,
  applicationNumber: number,
): Promise<boolean> => {
  const response = await readJsonResponse<Record<string, unknown>>(
    await getWithAuth(page, '/api/lexis/rpc/permit-details/application-list', {
      params: { permitNumber: String(permitNumber) },
    }),
  )
  return asStringArray(response.applicationList).includes(String(applicationNumber))
}

const attachRegressionPermitApplication = async (
  page: Page,
  permitNumber: number,
  applicationNumber: number,
): Promise<void> => {
  if (await permitContainsApplication(page, permitNumber, applicationNumber)) {
    return
  }
  const current = await readPermitVersionedJson<Record<string, unknown>>(page, permitNumber)
  const result = await readJsonResponse<RelationshipMutationResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/permit-details/add-applications-to-permit', {
      headers: versionHeaders(current.version),
      form: {
        permitNumber: String(permitNumber),
        selectedApplications: String(applicationNumber),
      },
    }),
  )
  expect(result.success).toBe(true)
  expect(asStringArray(result.errors)).toEqual([])
}

const detachRegressionPermitApplication = async (
  page: Page,
  permitNumber: number,
  applicationNumber: number,
): Promise<void> => {
  if (!(await permitContainsApplication(page, permitNumber, applicationNumber))) {
    return
  }
  const current = await readPermitVersionedJson<Record<string, unknown>>(page, permitNumber)
  const result = await readJsonResponse<RelationshipMutationResponse>(
    await postWithCsrf(page, '/api/lexis/rpc/permit-details/remove-application-from-permit', {
      headers: versionHeaders(current.version),
      form: {
        permitNumber: String(permitNumber),
        applicationNumber: String(applicationNumber),
      },
    }),
  )
  expect(result.success).toBe(true)
  expect(asStringArray(result.errors)).toEqual([])
}

const firstCurrentScheduleAdvertisingDate = async (page: Page): Promise<string> => {
  const reportOptions = await readJsonResponse<GenericOptionsResponse>(
    await getWithAuth(page, '/api/lexis/reports/options'),
  )
  const currentSchedules = asRecordArray(reportOptions.currentSchedules)
  expectReportScheduleOptions(currentSchedules, 'advertising list report generation')

  const scheduleDate = optionName(currentSchedules.find((schedule) => optionCode(schedule)) ?? {})
  expect(scheduleDate, 'advertising list report generation needs a dated current schedule').toMatch(
    isoDatePattern,
  )
  return scheduleDate
}

const postAdvertisingListReport = async (
  page: Page,
  format: 'PDF' | 'CSV',
): Promise<APIResponse> => {
  const advertisingDate = await firstCurrentScheduleAdvertisingDate(page)
  return postReadOnlyReportWithCsrf(page, advertisingListReportEndpoint, {
    data: {
      parameters: {
        fromDate: advertisingDate,
        toDate: advertisingDate,
      },
      format,
    },
  })
}

const readReportBody = async (response: APIResponse, source: string): Promise<Buffer> => {
  const body = await response.body()
  expect(response.status(), `${source}: ${redactedTextSnippet(body.toString('utf8'))}`).toBe(200)
  return body
}

const postRegressionApplicationSubmissionFile = async (
  page: Page,
  path: string,
  file: RegressionUploadFile,
): Promise<JsonWithStatus<ApplicationSubmissionResponse>> => {
  return readJsonResponseWithStatuses<ApplicationSubmissionResponse>(
    await postWithCsrf(page, path, {
      multipart: {
        userReference: 'E2E ClamAV scan',
        file,
      },
    }),
    [422],
  )
}

const postRegressionApplicationDocumentFile = async (
  page: Page,
  applicationNumber: number,
  file: RegressionUploadFile,
): Promise<JsonWithStatus<LexisUploadResponse>> => {
  return readJsonResponseWithStatuses<LexisUploadResponse>(
    await postWithCsrf(page, '/api/lexis/fileApplicationUpload', {
      multipart: {
        applicationNumber: String(applicationNumber),
        fileDescription: 'E2E ClamAV application document regression',
        file,
      },
    }),
    [422],
  )
}

const expectApplicationSubmissionVirusScanRejection = (
  response: JsonWithStatus<ApplicationSubmissionResponse>,
  source: string,
): void => {
  expect(response.status, `${source} should be rejected by ClamAV`).toBe(422)
  expect(response.payload.status).toBe('rejected')
  expect(response.payload.message ?? '').toContain(virusScanRejectionMessage)
  expect(asStringArray(response.payload.errors).join(' ')).toContain(virusScanRejectionMessage)
  expect(response.payload.applicationNumber ?? null).toBeNull()
  expect(response.payload.packageNumber ?? null).toBeNull()
  expect(response.payload.scaleRows ?? 0).toBe(0)
}

const expectApplicationDocumentVirusScanRejection = (
  response: JsonWithStatus<LexisUploadResponse>,
): void => {
  expect(response.status, 'application document upload should be rejected by ClamAV').toBe(422)
  expect(response.payload.uploadType).toBe('application')
  expect(response.payload.fileName).toBe('antivirus-test-application-upload.pdf')
  expect(response.payload.status).toBe('rejected')
  expect(response.payload.message ?? '').toContain(virusScanRejectionMessage)
}

const cleanupRegressionPackage = async (
  page: Page,
  applicationNumber: number,
  packageNumber: string,
): Promise<void> => {
  const scales = await readJsonResponse<PackageScaleResponse[]>(
    await getWithAuth(page, '/api/lexis/rpc/application-details/package-scales', {
      params: { packageNumber },
    }),
  )

  for (const scale of scales) {
    const scaleId = String(scale.id ?? scale.scaleId ?? scale.scaleDetailId ?? '').trim()
    if (!scaleId) {
      continue
    }

    const application = await readVersionedJson<Record<string, unknown>>(
      page,
      `/api/lexis/applications/${applicationNumber}`,
    )
    const deleteScale = await readJsonResponse<DeleteResponse>(
      await deleteWithCsrf(page, '/api/lexis/rpc/application-details/scale', {
        headers: versionHeaders(application.version),
        params: {
          scaleId,
          applicationNumber: String(applicationNumber),
        },
      }),
    )
    expect(deleteScale.success, `Expected scale ${scaleId} cleanup to succeed`).toBe(true)
  }

  const application = await readVersionedJson<Record<string, unknown>>(
    page,
    `/api/lexis/applications/${applicationNumber}`,
  )
  const deletePackage = await readJsonResponse<DeleteResponse>(
    await deleteWithCsrf(page, '/api/lexis/rpc/application-details/package', {
      headers: versionHeaders(application.version),
      params: {
        packageNumber,
        applicationNumber: String(applicationNumber),
      },
    }),
  )
  expect(deletePackage.success, `Expected package ${packageNumber} cleanup to succeed`).toBe(true)
}

const listRegressionApplicationDocuments = async (
  page: Page,
  applicationNumber: number,
): Promise<Record<string, unknown>[]> =>
  asRecordArray(
    await readJsonResponse<unknown>(
      await getWithAuth(page, '/api/lexis/rpc/application-details/document-details', {
        params: { applicationNumber: String(applicationNumber) },
      }),
    ),
  )

const removeRegressionApplicationDocuments = async (
  page: Page,
  applicationNumber: number,
  fileName: string,
): Promise<void> => {
  const documents = (await listRegressionApplicationDocuments(page, applicationNumber)).filter(
    (document) => document.name === fileName,
  )

  for (const document of documents) {
    const application = await readVersionedJson<Record<string, unknown>>(
      page,
      `/api/lexis/applications/${applicationNumber}`,
    )
    const removed = await readJsonResponse<RemoveDocumentResponse>(
      await deleteWithCsrf(page, '/api/lexis/rpc/application-details/document', {
        headers: versionHeaders(application.version),
        params: {
          documentId: String(document.id),
          applicationNumber: String(applicationNumber),
        },
      }),
    )
    expect(removed.success, `Expected document ${String(document.id)} cleanup to succeed`).toBe(
      'true',
    )
  }
}

const expectApplicationSubmissionRefusal = (
  response: JsonWithStatus<ApplicationSubmissionResponse>,
  variant: RegressionSubmissionVariant,
): void => {
  const errors = asStringArray(response.payload.errors)
  expect(response.status, `${variant.label} should be refused`).toBe(422)
  expect(response.payload.status, `${variant.label} should be rejected`).toBe('rejected')
  expect(response.payload.applicationNumber ?? null).toBeNull()
  if (variant.match === 'exact') {
    expect(errors, variant.label).toEqual(variant.expectedErrors)
  } else {
    for (const expectedError of variant.expectedErrors) {
      expect(errors, variant.label).toContain(expectedError)
    }
  }
}

const expectLowercasePackageSearch = async (
  page: Page,
  packageNumber: string,
  contract: {
    pagePath: string
    heading: RegExp
    searchPath: string
    numberField: string
    recordNumber: string
  },
): Promise<void> => {
  const criteria = { region: naturalResourceRegionCodes.join(',') }
  const uppercaseCount = await readJsonResponse<SearchCountResponse>(
    await getWithAuth(page, `${contract.searchPath}/count`, {
      params: { ...criteria, packageNumber },
    }),
  )
  expect(
    uppercaseCount.total,
    'The synthetic package must have a positive control',
  ).toBeGreaterThan(0)

  for (const [query, shouldMatch] of [
    [packageNumber, true],
    [`${packageNumber}-X`, false],
    [packageNumber.toLowerCase(), true],
  ] as const) {
    const params = { ...criteria, packageNumber: query }
    const count = await readJsonResponse<SearchCountResponse>(
      await getWithAuth(page, `${contract.searchPath}/count`, { params }),
    )
    expect(count.total).toBe(shouldMatch ? uppercaseCount.total : 0)

    const [response] = await Promise.all([
      page.waitForResponse((response) => {
        const url = new URL(response.url())
        return (
          url.pathname === contract.searchPath && url.searchParams.get('packageNumber') === query
        )
      }),
      (async () => {
        if (query === packageNumber) {
          await expectAccessiblePage(
            page,
            `${contract.pagePath}?${new URLSearchParams(params)}`,
            contract.heading,
          )
        } else {
          await page.getByRole('textbox', { name: 'Package number', exact: true }).fill(query)
          await page.getByRole('button', { name: 'Search', exact: true }).click()
        }
      })(),
    ])
    expect(response.status()).toBe(200)
    const payload = (await response.json()) as GenericSearchResponse
    const recordNumbers = asRecordArray(payload.results).map((row) =>
      String(row[contract.numberField]),
    )
    if (shouldMatch) {
      expect(recordNumbers).toContain(contract.recordNumber)
    } else {
      expect(recordNumbers).toEqual([])
    }
    const detailPath = `${contract.pagePath}/${encodeURIComponent(contract.recordNumber)}`
    const resultLink = page.locator(`a[href="${detailPath}"], a[href^="${detailPath}?"]`)
    if (shouldMatch) {
      await expect(resultLink).toBeVisible()
    } else {
      await expect(resultLink).toHaveCount(0)
    }
  }
}

test.describe('TEST IDIR admin regression', () => {
  // Allow bounded navigation recovery without replaying mutation tests.
  test.describe.configure({ retries: 0 })
  test.skip(!hasIdirCredentials(), 'IDIR e2e credentials are not configured.')

  let idirContext: BrowserContext | undefined
  let idirPage: Page | undefined

  const authenticatedIdirPage = async (): Promise<Page> => {
    if (!idirPage) {
      throw new Error('IDIR regression page was not initialized.')
    }
    await loginWithIdir(idirPage)
    return idirPage
  }

  test.beforeAll(async ({ browser }) => {
    if (!isSafeCredentialedRegressionBaseUrl(E2E_BASE_URL)) {
      throw new Error(
        `Credentialed IDIR regression is blocked for ${safeUrlForLog(E2E_BASE_URL)}. Use localhost, DEV, TEST, or a numeric PR preview route.`,
      )
    }
    idirContext = await browser.newContext()
    idirPage = await idirContext.newPage()
    await redirectExternalLogoutToLoginShell(idirPage)
    // Each test signs in through authenticatedIdirPage. A temporary login outage must not
    // fail beforeAll and leave the remaining independent tests unexecuted.
  })

  test.afterAll(async () => {
    await idirContext?.close()
  })

  test('shows admin navigation and broad grants', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)

    await expect(page.getByRole('button', { name: 'Provincial', exact: true })).toHaveAttribute(
      'aria-expanded',
      'true',
    )
    await expect(page.getByRole('button', { name: 'Federal', exact: true })).toHaveAttribute(
      'aria-expanded',
      'false',
    )
    await expect(page.getByRole('button', { name: 'Reports', exact: true })).toHaveAttribute(
      'aria-expanded',
      'false',
    )
    await expect(page.getByRole('button', { name: 'Admin', exact: true })).toHaveAttribute(
      'aria-expanded',
      'false',
    )

    const capabilities = await fetchSessionCapabilities(page)
    const roles = asStringArray(capabilities.roles)
    const grantedActions = asStringArray(capabilities.grantedActions)

    expect(capabilities.authenticated).toBe(true)
    expect(String(capabilities.principal ?? '').trim()).not.toBe('')
    expect(hasAdminRole(roles)).toBe(true)
    await expect(
      page.getByRole('link', { name: /LEXIS Log Exemption Information System/ }),
    ).toHaveAttribute('href', '/provincial/review')

    for (const action of requiredAdminActions) {
      expect(hasGrantedAction(grantedActions, action), `Expected admin grant for ${action}`).toBe(
        true,
      )
    }

    await expectAdminNavigation(page)
    await expect(page.getByRole('link', { name: /^Summary$/ })).toHaveCount(0)
    await expect(page.getByRole('link', { name: /^Data upload$/i })).toHaveCount(0)
    await expect(page.locator(sideNavSection('Federal')).getByRole('link')).toHaveCount(1)
    await expect(
      page.locator(sideNavSection('Admin')).getByRole('link', { name: /upload/i }),
    ).toHaveCount(0)
    expect(apiServerErrors).toEqual([])
  })

  test('lands authenticated IDIR admins on provincial application review from the app root', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/', /^Application review$/)

    await expect(page.getByRole('heading', { name: /^Application review$/ })).toBeVisible({
      timeout: 30_000,
    })
    await expect.poll(() => new URL(page.url()).pathname).toBe('/provincial/review')
  })

  test('opens a search without a query with filters only and keeps applied searches in history', async () => {
    const page = await authenticatedIdirPage()
    const noResults = page.getByText('No results found', { exact: true })

    await expectAccessiblePage(
      page,
      `/provincial/application?applicationNumber=${missingApplicationNumber}`,
      /^Application search$/,
    )
    await expect(noResults).toBeVisible()

    await expectAccessiblePage(page, '/provincial/application', /^Application search$/)
    await expect.poll(() => new URL(page.url()).search).toBe('')
    await expect(page.getByRole('button', { name: 'Search' })).toBeVisible()
    await expect(noResults).toHaveCount(0)

    // Back reloads the page from TEST, so recover a dropped connection like any other navigation.
    const backNavigation = page.waitForRequest(
      (request) => request.isNavigationRequest() && request.frame() === page.mainFrame(),
      { timeout: 5_000 },
    )
    await page.evaluate(() => window.history.back())
    const searchUrl = (await backNavigation).url()
    expect(new URL(searchUrl).searchParams.get('applicationNumber')).toBe(missingApplicationNumber)
    try {
      await expect(noResults).toBeVisible({ timeout: 15_000 })
    } catch {
      await expect(() => gotoWithRecovery(page, searchUrl, { ready: noResults })).toPass({
        timeout: FRONTEND_RECOVERY_TIMEOUT_MS,
      })
    }
  })

  test('supports collapsible sidebar groups and collapsed group-rail navigation', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)

    const reportsSection = page.locator(sideNavSection('Reports'))
    await expandSideNavSection(page, 'Reports')
    await expect(reportsSection.getByRole('link', { name: 'Advertising List' })).toBeVisible()
    await reportsSection.getByRole('button', { name: 'Reports' }).click()
    await expect(reportsSection.getByRole('link', { name: 'Advertising List' })).toHaveCount(0)
    await reportsSection.getByRole('button', { name: 'Reports' }).click()
    await expect(reportsSection.getByRole('link', { name: 'Advertising List' })).toBeVisible()

    await page.getByRole('button', { name: 'Close menu' }).click()
    await expect(page.getByRole('button', { name: 'Open menu' })).toBeVisible()
    const provincialGroup = page.getByRole('button', { name: 'Provincial', exact: true })
    const collapsedReportsGroup = page.getByRole('button', { name: 'Reports', exact: true })
    await expect(provincialGroup).toHaveAttribute('data-label', 'Provincial: Application review')
    await expect(provincialGroup).toHaveAttribute('aria-current', 'true')
    await expect(provincialGroup).toHaveAttribute(
      'aria-description',
      'Contains current page: Application review',
    )
    await expect(collapsedReportsGroup).toHaveAttribute('data-label', 'Reports')
    await expect(page.getByRole('link', { name: 'Application review' })).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Advertising List' })).toHaveCount(0)

    await collapsedReportsGroup.click()

    await expect(page.getByRole('button', { name: 'Close menu' })).toBeVisible()
    await expect(collapsedReportsGroup).toHaveAttribute('aria-expanded', 'true')
    await expect(reportsSection.getByRole('link', { name: 'Advertising List' })).toBeVisible()
  })

  test('keeps header and tertiary actions accessible in dark mode', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(
      page,
      `/provincial/review?applicationNumber=${missingApplicationNumber}`,
      /^Application review$/,
    )
    const themeSwitch = page.getByRole('switch', { name: 'Dark theme' })
    const initiallyDark = (await themeSwitch.getAttribute('aria-checked')) === 'true'

    if (!initiallyDark) {
      await themeSwitch.click()
    }

    try {
      await expect(page.locator('html')).toHaveAttribute('data-carbon-theme', 'g100')
      await expect(
        page.getByRole('link', { name: /LEXIS Log Exemption Information System/ }),
      ).toHaveCSS('color', 'rgb(255, 255, 255)')

      const clearAll = page.getByRole('button', { name: 'Clear all', exact: true })
      await expect(clearAll).toBeEnabled({ timeout: 30_000 })
      await clearAll.hover()
      await expect(clearAll).toHaveCSS('background-color', 'rgb(51, 51, 51)')
      await expect(clearAll).toHaveCSS('color', 'rgb(255, 255, 255)')
    } finally {
      if (!initiallyDark) {
        await themeSwitch.click()
      }
    }
  })

  test('keeps upload navigation scoped to provincial application submissions', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)

    const provincialSection = page.locator(sideNavSection('Provincial'))
    const federalSection = page.locator(sideNavSection('Federal'))
    const adminSection = page.locator(sideNavSection('Admin'))

    await expandSideNavSection(page, 'Federal')
    await expandSideNavSection(page, 'Admin')

    await expect(
      provincialSection.getByRole('link', { name: 'Upload applications' }),
    ).toHaveAttribute('href', '/provincial/application/upload')
    await expectAccessiblePage(page, '/provincial/application/upload', /^upload applications$/i)
    await expectFsptsUploadLayout(page)
    await expect(page.getByText('Application files', { exact: true })).toBeVisible()
    const applicationUploadProgress = page.getByRole('list', {
      name: 'Upload applications progress',
    })
    await expect(applicationUploadProgress.getByText('1. Upload')).toBeVisible()
    await expect(applicationUploadProgress.getByText('2. Review')).toBeVisible()
    await expect(page.getByRole('button', { name: 'Review' })).toBeEnabled()

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)
    await expect(federalSection.getByRole('link', { name: /upload/i })).toHaveCount(0)
    await expect(adminSection.getByRole('link', { name: /upload/i })).toHaveCount(0)

    await expectAccessiblePage(page, '/federal/application/upload', /federal application search/i)
    await expect(page.getByRole('heading', { name: /federal application search/i })).toBeVisible()
    await expect(
      page.getByRole('heading', { name: /upload federal application submission/i }),
    ).toHaveCount(0)
    await expect(page.getByText('Validate submissions')).toHaveCount(0)
    await expect.poll(() => new URL(page.url()).pathname).toBe('/federal')
  })

  test('opens each administrator document upload workflow without submitting', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    for (const [workflowType, workflowHeading, targetLabel] of [
      ['application', 'Application upload', 'Application number'],
      ['exemption', 'Exemption upload', 'Exemption number'],
      ['permit', 'Permit upload', 'Permit number'],
    ] as const) {
      await expectAccessiblePage(page, `/admin/uploads?type=${workflowType}`, /data upload/i)
      await expect.poll(() => new URL(page.url()).searchParams.get('type')).toBe(workflowType)
      await expect(page.getByRole('heading', { name: workflowHeading, exact: true })).toBeVisible()
      await expect(page.getByRole('combobox', { name: 'Upload type' })).toHaveValue(workflowHeading)
      await expect(page.getByRole('combobox', { name: targetLabel })).toBeVisible()
      await expect(page.getByRole('textbox', { name: /Document description/ })).toHaveCount(0)
      await expect(
        page.getByRole('button', { name: 'Choose files for Upload documents' }),
      ).toBeEnabled()
      await expect(page.locator('input[type="file"]')).toHaveAttribute('multiple')
      await expect(page.getByRole('button', { name: 'Review upload' })).toBeDisabled()
    }

    await expectAccessiblePage(page, '/admin/uploads?type=invoice', /data upload/i)
    await expect(
      page.getByRole('heading', { name: 'Application upload', exact: true }),
    ).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Invoice upload', exact: true })).toHaveCount(0)
    await expect(page.getByRole('textbox', { name: 'Invoice number' })).toHaveCount(0)

    expect(apiServerErrors).toEqual([])
  })

  test('opens reports from direct sidebar report links', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)
    await expandSideNavSection(page, 'Reports')

    for (const [linkName, path, heading] of [
      ['Advertising list', '/reports/biweeklyListing', /advertising list/i],
      ['Offers report', '/reports/offerReport', /offers report/i],
      ['Permits report', '/reports/permitLedgerReport', /permits report/i],
      ['Transport report', '/reports/transportReport', /transport report/i],
      ['Species and grade report', '/reports/speciesGradeReport', /species and grade report/i],
      ['Tenure analysis report', '/reports/tenureReport', /tenure analysis report/i],
    ] as const) {
      await page.locator(sideNavSection('Reports')).getByRole('link', { name: linkName }).click()
      await expect(page.getByRole('heading', { name: heading }).first()).toBeVisible()
      await expect.poll(() => new URL(page.url()).pathname).toBe(path)
    }
  })

  test('matches legacy fields and defaults on active report forms', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)
    const tenureDates = legacyTenureReportDateRange()

    const reportContracts: Array<{
      path: string
      heading: RegExp
      labels: string[]
      defaults: Array<[string, string]>
      dates?: Array<[string, string]>
    }> = [
      {
        path: '/reports/offerReport',
        heading: /offers report/i,
        labels: [
          'Region',
          'Jurisdiction',
          'Client number',
          'Application from date',
          'Application to date',
          'Withdrawn from date',
          'Withdrawn to date',
          'Output format',
        ],
        defaults: [
          ['Jurisdiction', 'All'],
          ['Output format', 'PDF'],
        ],
      },
      {
        path: '/reports/permitLedgerReport',
        heading: /permits report/i,
        labels: [
          'Region',
          'Client number',
          'Exemption number',
          'Exemption type',
          'Exemption reason',
          'Permit status',
          'Growth type',
          'Timber mark',
          'Final destination country',
          'Issued from date',
          'Issued to date',
          'Output format',
        ],
        defaults: [
          ['Exemption type', 'All'],
          ['Exemption reason', 'All'],
          ['Permit status', 'All'],
          ['Growth type', 'All'],
          ['Final destination country', 'All'],
          ['Output format', 'PDF'],
        ],
      },
      {
        path: '/reports/transportReport',
        heading: /transport report/i,
        labels: [
          'Jurisdiction',
          'Region',
          'Final destination country',
          'Customs port of export',
          'Permit status',
          'Permit issued from date',
          'Permit issued to date',
          'Output format',
        ],
        defaults: [
          ['Jurisdiction', 'All'],
          ['Final destination country', 'All'],
          ['Customs port of export', 'All'],
          ['Permit status', 'All'],
          ['Output format', 'PDF'],
        ],
      },
      {
        path: '/reports/speciesGradeReport',
        heading: /species and grade report/i,
        labels: [
          'Region',
          'Permit status',
          'Exemption number',
          'Exemption type',
          'Exemption reason',
          'Growth type',
          'Timber mark',
          'Forest file ID',
          'Permit issued from date',
          'Permit issued to date',
          'Output format',
        ],
        defaults: [
          ['Permit status', 'Complete'],
          ['Exemption type', 'All'],
          ['Exemption reason', 'All'],
          ['Growth type', 'All'],
          ['Output format', 'PDF'],
        ],
      },
      {
        path: '/reports/tenureReport',
        heading: /tenure analysis report/i,
        labels: [
          'Report variant',
          'Issued from date',
          'Issued to date',
          'Region',
          'Exemption number',
          'Exemption type',
          'Client number',
          'Forest file ID',
          'Exemption reason',
          'Client type',
          'Output format',
        ],
        defaults: [
          ['Report variant', 'Permit details report'],
          ['Exemption type', 'Ministerial'],
          ['Client type', 'Permit holder'],
          ['Output format', 'PDF'],
        ],
        dates: [
          ['Issued from date', tenureDates.fromDate],
          ['Issued to date', tenureDates.toDate],
        ],
      },
    ]

    for (const contract of reportContracts) {
      await expectAccessiblePage(page, contract.path, contract.heading)
      await expect(page.getByRole('button', { name: 'Generate report' })).toBeEnabled({
        timeout: 30_000,
      })

      for (const label of contract.labels) {
        const control =
          label === 'Region'
            ? page.getByRole('combobox', { name: /^Region\b/ })
            : page.getByLabel(label, { exact: true }).and(page.locator(':visible')).first()
        await expect(control, `${contract.path} should expose ${label}`).toBeVisible()
      }
      for (const [label, value] of contract.defaults) {
        await expect(page.getByRole('combobox', { name: label })).toHaveValue(value)
      }
      for (const [label, value] of contract.dates ?? []) {
        await expect(page.getByLabel(label, { exact: true })).toHaveValue(value)
      }
    }

    expect(apiServerErrors).toEqual([])
  })

  test('shows only the filters supported by each tenure report variant', async () => {
    const page = await authenticatedIdirPage()
    await expectAccessiblePage(page, '/reports/tenureReport', /tenure analysis report/i)
    const variant = page.getByRole('combobox', { name: 'Report variant', exact: true })
    const permitLabels = [
      'Region',
      'Exemption number',
      'Exemption type',
      'Client number',
      'Forest file ID',
      'Exemption reason',
      'Client type',
    ]
    const tenureLabels = Array.from({ length: 6 }, (_, index) => `Tenure type ${index + 1}`)
    const markLabels = Array.from({ length: 6 }, (_, index) => `Timber mark ${index + 1}`)
    const field = (label: string): Locator =>
      label === 'Region'
        ? page.getByRole('combobox', { name: /^Region\b/ })
        : page.getByLabel(label, { exact: true }).and(page.locator(':visible')).first()

    for (const [name, visibleLabels, hiddenLabels] of [
      ['Permit details report', permitLabels, [...tenureLabels, ...markLabels]],
      ['Tenure types report', tenureLabels, [...permitLabels, ...markLabels]],
      ['Timber marks report', markLabels, [...permitLabels, ...tenureLabels]],
      ['Permit details report', permitLabels, [...tenureLabels, ...markLabels]],
    ] as const) {
      await variant.click()
      await page.getByRole('option', { name, exact: true }).click()
      await expect(variant).toHaveValue(name)
      await expect(page.getByRole('button', { name: 'Generate report' })).toBeEnabled()
      for (const label of [
        'Issued from date',
        'Issued to date',
        'Output format',
        ...visibleLabels,
      ]) {
        await expect(field(label), `${name} should expose ${label}`).toBeVisible()
      }
      for (const label of hiddenLabels) {
        await expect(field(label), `${name} should not expose ${label}`).toHaveCount(0)
      }
    }
  })

  test('enforces legacy report input edge cases before generation', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/reports/speciesGradeReport', /species and grade report/i)
    await expect(page.getByRole('button', { name: 'Generate report' })).toBeEnabled({
      timeout: 30_000,
    })
    const timberMark = page.getByLabel('Timber mark', { exact: true })
    const forestFileId = page.getByLabel('Forest file ID', { exact: true })

    await timberMark.fill('regression123')
    await expect(forestFileId).toBeDisabled()
    await page.getByRole('button', { name: 'Clear all' }).click()
    await expect(timberMark).toHaveValue('')
    await expect(forestFileId).toBeEnabled()

    await forestFileId.fill('regression123')
    await expect(timberMark).toBeDisabled()
    await page.getByRole('button', { name: 'Clear all' }).click()
    await expect(forestFileId).toHaveValue('')
    await expect(timberMark).toBeEnabled()

    await expectAccessiblePage(page, '/reports/tenureReport', /tenure analysis report/i)
    const issuedFromDate = page.getByLabel('Issued from date', { exact: true })
    const issuedToDate = page.getByLabel('Issued to date', { exact: true })
    const generateReport = page.getByRole('button', { name: 'Generate report' })
    await expect(generateReport).toBeEnabled({ timeout: 30_000 })

    await issuedFromDate.fill('2030-02-31')
    await expect(generateReport).toBeDisabled()
    await issuedFromDate.fill('2030-01-01')
    await expect(issuedToDate).toHaveValue('2030-12-31')
    await expect(generateReport).toBeEnabled()
  })

  test('generates each active legacy-equivalent report artifact', async () => {
    test.setTimeout(E2E_TIMEOUT_MS + 60_000)
    const page = await authenticatedIdirPage()
    const reportOptions = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/reports/options'),
    )
    expectNaturalResourceRegions(reportOptions.regions, 'active report generation')
    const region = asRecordArray(reportOptions.regions).map(optionCode).sort().join(',')
    const dateRange = noDataRegressionReportDateRange()

    const reports: Array<{
      source: string
      path: string
      format: 'PDF' | 'XLS'
      filename: string
      parameters: Record<string, string>
    }> = [
      {
        source: 'offers report',
        path: '/api/lexis/reports/offerReport',
        format: 'PDF',
        filename: 'offer-report.pdf',
        parameters: { legacyActionMapping: 'generate', region, ...dateRange },
      },
      {
        source: 'permits report',
        path: '/api/lexis/reports/permitLedgerReport',
        format: 'PDF',
        filename: 'permit-ledger-report.pdf',
        parameters: { legacyActionMapping: 'generate', region, ...dateRange },
      },
      {
        source: 'transport report',
        path: '/api/lexis/reports/transportReport',
        format: 'PDF',
        filename: 'transport-report.pdf',
        parameters: { legacyActionMapping: 'generate', region, ...dateRange },
      },
      {
        source: 'species and grade report',
        path: '/api/lexis/reports/speciesGradeReport',
        format: 'PDF',
        filename: 'species-and-grade-report.pdf',
        parameters: {
          legacyActionMapping: 'generate',
          region,
          permitStatus: 'COM',
          ...dateRange,
        },
      },
      {
        source: 'tenure analysis report',
        path: '/api/lexis/reports/tenureReport',
        format: 'XLS',
        filename: 'tenure-analysis-report.xls',
        parameters: {
          legacyActionMapping: 'generatePermitReport',
          region,
          exemptionType: 'M',
          ...dateRange,
        },
      },
    ]

    for (const report of reports) {
      const response = await postReadOnlyReportWithCsrf(page, report.path, {
        data: { parameters: report.parameters, format: report.format },
      })
      const body = await readReportBody(response, report.source)
      const headers = response.headers()

      expect(headers['content-disposition'] ?? '').toContain(report.filename)
      expect(body.length, `${report.source} should not be empty`).toBeGreaterThan(100)
      const contentType = headers['content-type']?.toLowerCase() ?? ''
      const expectedContentType =
        report.format === 'PDF' ? 'application/pdf' : 'application/vnd.ms-excel'
      if (!contentType.includes(expectedContentType)) {
        // Public CI must not print arbitrary response headers or report contents.
        const knownContentTypes: Record<string, string> = {
          'application/pdf': 'PDF',
          'application/vnd.ms-excel': 'XLS/CSV',
          'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet': 'XLSX',
          'application/octet-stream': 'generic binary',
          'application/json': 'JSON',
          'text/html': 'HTML',
          'text/plain': 'plain text',
        }
        const responseType = knownContentTypes[contentType.split(';')[0].trim()] ?? 'other/missing'
        console.warn(
          `[LEXIS report] ${report.source}: expected ${report.format}, received ${responseType} Content-Type.`,
        )
      }
      expect(contentType).toContain(expectedContentType)
      if (report.format === 'PDF') {
        expect(body.toString('utf8', 0, 4)).toBe('%PDF')
      } else {
        expect(body.subarray(0, 8).toString('hex')).toBe('d0cf11e0a1b11ae1')
      }
    }
  })

  test('can verify representative admin action grants', async () => {
    const page = await authenticatedIdirPage()

    for (const action of representativeAdminActions) {
      const access = await readJsonResponse<SessionActionAccessResponse>(
        await getWithAuth(page, '/api/lexis/session/canPerformAction', {
          params: { action },
        }),
      )

      expect(
        access.authenticated,
        `${action} should be checked with an authenticated session`,
      ).toBe(true)
      expect(access.action).toBe(action)
      expect(access.granted, `${action} should be granted to the IDIR admin`).toBe(true)
    }
  })

  test('can open representative admin, provincial, federal, upload, and report pages', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    for (const [path, heading] of [...adminAccessiblePages, ...reportAccessiblePages]) {
      await expectAccessiblePage(page, path, heading)
    }

    expect(apiServerErrors).toEqual([])
  })

  test('redirects retired report routes to the first active report', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, retiredHeading] of retiredReportPages) {
      await expectAccessiblePage(page, path, /offers report/i)
      await expect.poll(() => new URL(page.url()).pathname).toBe('/reports/offerReport')
      await expect(page.getByRole('heading', { name: retiredHeading })).toHaveCount(0)
    }
  })

  test('can load admin routes through document navigation', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, heading] of adminAccessiblePages.filter(([routePath]) =>
      routePath.startsWith('/admin'),
    )) {
      const response = await gotoWithRecovery(page, new URL(path, E2E_BASE_URL).toString(), {
        ready: page.getByRole('heading', { name: heading }).first(),
      })
      expect(response?.status(), `${path} should not be blocked by the frontend WAF`).toBe(200)
      await expect(page.getByRole('heading', { name: heading }).first()).toBeVisible()
      await expect(page.getByRole('heading', { name: 'Unauthorized' })).toHaveCount(0)
    }
  })

  test('keeps the provincial client summary unavailable to IDIR administrators', async () => {
    const page = await authenticatedIdirPage()

    const deniedHeading = page.getByRole('heading', {
      name: "You don't have access to view this page",
    })
    const response = await gotoWithRecovery(
      page,
      new URL('/provincial/summary', E2E_BASE_URL).toString(),
      {
        ready: deniedHeading,
      },
    )
    expect(response?.status(), 'client summary should load through the frontend route').toBe(200)
    await expect(deniedHeading).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Page not found' })).toHaveCount(0)
    await expect(page.getByRole('button', { name: /log in with idir/i })).toHaveCount(0)

    // Logging out here would end the shared session, so the button is only checked.
    const forbiddenPage = page.getByTestId('forbidden-page')
    await expect(
      forbiddenPage.getByRole('button', { name: 'Go to my landing page', exact: true }),
    ).toBeVisible()
    await expect(forbiddenPage.getByRole('button', { name: 'Log out', exact: true })).toBeVisible()
    await expect(forbiddenPage.getByRole('button', { name: 'Sign out' })).toHaveCount(0)
  })

  test('keeps review queue bulk actions limited to approve', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(
      page,
      '/provincial/review?page=1&pageSize=25',
      /^Application review$/,
    )

    const resultsTable = page.getByRole('region', { name: 'Search results table', exact: true })
    await expect(resultsTable).toHaveAttribute('aria-busy', 'false', { timeout: 30_000 })
    const selectAll = page.getByRole('checkbox', { name: 'Select all rows on this page' })
    // Selecting changes nothing until Approve is confirmed; Cancel clears the selection.
    await selectAll.check({ force: true })
    await expect(page.getByRole('button', { name: 'Approve', exact: true })).toBeVisible()
    await expect(page.getByRole('button', { name: /disapprove/i, disabled: false })).toHaveCount(0)
    await page.getByRole('button', { name: 'Cancel', exact: true }).click()
    await expect(page.getByRole('button', { name: 'Approve', exact: true })).toHaveCount(0)

    await expect(page.getByRole('button', { name: /reject selected/i })).toHaveCount(0)
    await expect(page.getByRole('button', { name: /update selected/i })).toHaveCount(0)
    await expect(page.getByRole('button', { name: /change selected/i })).toHaveCount(0)
    await expect(page.getByRole('button', { name: /^Update Status$/i })).toHaveCount(0)
    await expect(page.getByRole('textbox', { name: /update reason/i })).toHaveCount(0)
    await expect(page.getByRole('textbox', { name: /update status/i })).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Reject Application' })).toHaveCount(0)
  })

  test('exposes only the spreadsheet AMV workflow and redirects the GUI route', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/admin/rtm/emslogamv', /average market values/i)

    await expect(page).toHaveURL(/\/admin\/rtm\/emslogamv\/upload$/)
    await expect(page).toHaveTitle('Average market values')
    const uploadSpreadsheet = page.getByRole('region', { name: 'Upload spreadsheet' })
    const replaceFile = page.getByRole('button', { name: 'Replace file' })
    await expect
      .poll(async () => (await uploadSpreadsheet.isVisible()) || (await replaceFile.isVisible()))
      .toBe(true)
    if (await replaceFile.isVisible()) {
      await replaceFile.click()
    }
    await expect(uploadSpreadsheet).toBeVisible()
    await expect(page.getByRole('link', { name: 'Download template' })).toBeVisible()
    await expect(page.getByRole('table', { name: 'Average monthly value table' })).toHaveCount(0)
  })

  // The GUI table remains in source for possible later reactivation, but it is not routed.
  test.skip('shows AMV table controls and row highlighting', async () => {
    const page = await authenticatedIdirPage()
    const savedRows = ['A', 'B'].flatMap((grade, gradeIndex) =>
      ['O', 'S'].map((growthIndicator) => ({
        species: 'BA',
        grade,
        growthIndicator,
        retrievalDate: '2026-07-01',
        updateDate: '2026-07-01',
        currentValue: 10 + gradeIndex,
        newValue: 10 + gradeIndex,
        returnCode: '0',
      })),
    )

    await page.route('**/api/lexis/rtm/emslogamv**', async (route) => {
      if (route.request().method() !== 'GET') {
        await route.fallback()
        return
      }

      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(savedRows),
      })
    })

    await expectAccessiblePage(page, '/admin/rtm/emslogamv', /average monthly values/i)
    await expect(
      page.getByText('Maintain one monthly value for each species and grade.'),
    ).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Upload' })).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Download template' })).toHaveCount(0)
    await expect(
      page.getByRole('button', { name: 'Choose an average market values spreadsheet' }),
    ).toHaveCount(0)
    await expect(page.getByLabel('Effective month')).toBeVisible()
    await expect(page.getByRole('radio')).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Reload' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Save changes' })).toBeDisabled()
    await expect(page.getByRole('button', { name: 'Submit' })).toHaveCount(0)

    const table = page.getByRole('table', { name: 'Average monthly value table' })
    await expect(table).toBeVisible()
    await expect(table.getByRole('columnheader', { name: 'Balsam (BA)' })).toBeVisible()
    await expect(table.getByRole('columnheader', { name: 'Pine' })).toBeVisible()
    await expect(
      table.getByRole('columnheader', { name: /white pine|lodgepole|yellow pine/i }),
    ).toHaveCount(0)
    await expect(
      page.getByText(
        'Each cell represents one species and grade for the selected effective month.',
      ),
    ).toBeVisible()
    const balsamGradeA = page.getByLabel('Balsam (BA) grade A')
    const balsamGradeB = page.getByLabel('Balsam (BA) grade B')
    await expect(balsamGradeA).toBeVisible()
    await expect(balsamGradeB).toBeVisible()

    const gradeARow = table.getByRole('row').filter({ has: balsamGradeA })
    const gradeBRow = table.getByRole('row').filter({ has: balsamGradeB })
    await expect(gradeARow).toHaveCount(1)
    await expect(gradeBRow).toHaveCount(1)

    const gradeABaseline = await tableRowBackgrounds(gradeARow)
    const gradeBBaseline = await tableRowBackgrounds(gradeBRow)

    await gradeARow.hover()
    await expect.poll(async () => tableRowBackgrounds(gradeARow)).not.toEqual(gradeABaseline)
    expect(new Set(await tableRowBackgrounds(gradeARow)).size).toBe(1)

    await gradeBRow.hover()
    await expect.poll(async () => tableRowBackgrounds(gradeBRow)).not.toEqual(gradeBBaseline)
    expect(new Set(await tableRowBackgrounds(gradeBRow)).size).toBe(1)
    await expect.poll(async () => tableRowBackgrounds(gradeARow)).toEqual(gradeABaseline)

    await balsamGradeA.focus()
    await expect.poll(async () => tableRowBackgrounds(gradeARow)).not.toEqual(gradeABaseline)

    await balsamGradeA.fill('12')
    await expect(balsamGradeA.locator('xpath=ancestor::td')).toHaveClass(/is-changed/)
    await expect(balsamGradeA.locator('xpath=ancestor::td')).not.toHaveClass(/has-warning/)
  })

  test.skip('uses copied AMV values as the warning baseline', async () => {
    const page = await authenticatedIdirPage()
    const currentMonth = `${formatBusinessIsoDate().slice(0, 7)}-01`
    const [currentYear, currentMonthNumber] = currentMonth.split('-').map(Number)
    const previousCurrentMonth = new Date(Date.UTC(currentYear, currentMonthNumber - 2, 1))
      .toISOString()
      .slice(0, 10)
    const sourceDate = previousCurrentMonth
    const copiedRows = [
      ['BA', 'O', 10.25],
      ['BA', 'S', 10.25],
      ['HE', 'O', 20.5],
      ['HE', 'S', 20.5],
    ].map(([species, growthIndicator, value]) => ({
      species,
      grade: 'A',
      growthIndicator,
      retrievalDate: sourceDate,
      updateDate: sourceDate,
      currentValue: value,
      newValue: value,
      returnCode: '0',
    }))

    await page.route('**/api/lexis/rtm/emslogamv**', async (route) => {
      const request = route.request()
      if (request.method() !== 'GET') {
        await route.fallback()
        return
      }

      const searchParams = new URL(request.url()).searchParams
      const latestBeforeDate = searchParams.get('latestBeforeDate')
      const isImmediatePreviousMonth =
        searchParams.get('retrievalDate') === previousCurrentMonth &&
        searchParams.get('updateDate') === previousCurrentMonth
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(latestBeforeDate || isImmediatePreviousMonth ? copiedRows : []),
      })
    })

    await expectAccessiblePage(page, '/admin/rtm/emslogamv', /average monthly values/i)
    await expect(page.getByRole('heading', { name: 'Starting values copied' })).toBeVisible()
    await expect(page.getByText(/Prefilled from the previous month/)).toBeVisible()

    const balsamGradeA = page.getByLabel('Balsam (BA) grade A')
    const cedarGradeA = page.getByLabel('Cedar (CE) grade A')
    await expect(balsamGradeA).toHaveValue('10.25')
    await expect(balsamGradeA.locator('xpath=ancestor::td')).toHaveClass(/is-dirty/)
    await expect(balsamGradeA.locator('xpath=ancestor::td')).not.toHaveClass(/has-warning/)
    await expect(page.getByRole('heading', { name: 'Warnings' })).toHaveCount(0)

    await balsamGradeA.fill('')
    await expect(balsamGradeA.locator('xpath=ancestor::td')).toHaveClass(/is-removed/)
    await expect(balsamGradeA.locator('xpath=ancestor::td')).toHaveClass(/has-warning/)
    await expect(
      page.getByText(/had a value in the starting values and is now blank/),
    ).toBeVisible()

    await page.getByRole('button', { name: 'Reset' }).click()
    await expect(balsamGradeA).toHaveValue('10.25')
    await expect(page.getByRole('heading', { name: 'Warnings' })).toHaveCount(0)

    await cedarGradeA.fill('5')
    await expect(cedarGradeA.locator('xpath=ancestor::td')).toHaveClass(/is-added/)
    await expect(cedarGradeA.locator('xpath=ancestor::td')).toHaveClass(/has-warning/)
    await expect(
      page.getByText(/was blank in the starting values and is now populated/),
    ).toBeVisible()

    const cedarCell = cedarGradeA.locator('xpath=ancestor::td')
    const warningBackground = await cedarCell.evaluate(
      (element) => getComputedStyle(element).backgroundColor,
    )
    await page.getByRole('button', { name: 'Reset' }).click()
    const effectiveMonth = page.getByLabel('Effective month')
    await effectiveMonth.fill('2099-07')
    await effectiveMonth.press('Tab')

    await expect(page.getByText('Viewing future month July 2099')).toBeVisible()
    await expect(cedarGradeA).toHaveValue('')
    await expect(cedarCell).not.toHaveClass(/has-warning/)
    await expect(page.getByRole('heading', { name: 'Warnings' })).toHaveCount(0)
    await expect
      .poll(async () => cedarCell.evaluate((element) => getComputedStyle(element).backgroundColor))
      .not.toBe(warningBackground)
  })

  test.skip('shows AMV table save validation failures without persisting values', async () => {
    const page = await authenticatedIdirPage()
    const saveRequests: Array<Record<string, unknown>> = []

    await page.route('**/api/lexis/rtm/emslogamv**', async (route) => {
      const request = route.request()

      if (request.method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify([]),
        })
        return
      }

      if (request.method() === 'POST') {
        saveRequests.push(request.postDataJSON() as Record<string, unknown>)
        await route.fulfill({
          status: 422,
          contentType: 'application/json',
          body: JSON.stringify({
            status: 'validation_failed',
            message: 'Average monthly value validation failed.',
            errors: ['Balsam grade A is outside the allowed range.'],
            rows: [],
          }),
        })
        return
      }

      await route.fallback()
    })

    await expectAccessiblePage(page, '/admin/rtm/emslogamv', /average monthly values/i)

    const balsamGradeA = page.getByLabel('Balsam (BA) grade A')
    await balsamGradeA.fill('123.45')
    await expect(balsamGradeA.locator('xpath=ancestor::td')).toHaveClass(/has-warning/)
    expect(await balsamGradeA.evaluate((element) => getComputedStyle(element).borderColor)).toBe(
      'rgb(241, 194, 27)',
    )
    await expect(page.getByRole('button', { name: 'Save changes' })).toBeEnabled()
    await page.getByRole('button', { name: 'Save changes' }).click()

    await expect(page.getByText(/Average monthly value validation failed/)).toBeVisible()
    await expect(page.getByText(/Balsam grade A is outside the allowed range/)).toBeVisible()
    await expect(balsamGradeA).toHaveValue('123.45')
    await expect(page.getByRole('button', { name: 'Save changes' })).toBeEnabled()
    await expect.poll(() => saveRequests.length).toBe(1)
    expect(saveRequests).toEqual([
      expect.objectContaining({
        values: [
          expect.objectContaining({
            species: 'BA',
            grade: 'A',
            growthIndicator: 'O',
            newValue: 123.45,
          }),
        ],
      }),
    ])
  })

  test('uses the default Carbon region multi-select across search filters', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, heading] of regionFilterPages) {
      await expectAccessiblePage(page, path, heading)
      await expect(
        page.getByRole('combobox', { name: /^Region\s*Total items selected:\s*2/ }),
        `${path} should expose Carbon's selected-item summary`,
      ).toBeVisible({ timeout: 30_000 })
      await expect(page.getByRole('list', { name: 'Selected regions' })).toHaveCount(0)
    }
  })

  test('prefills create application with safe defaults and next list date', async () => {
    const page = await authenticatedIdirPage()

    const options = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/applications/search/options'),
    )
    const nextSchedules = asRecordArray(options.nextSchedules)
    expectApplicationScheduleOptions(nextSchedules, 'create application list dates')
    expectFutureScheduleOptions(
      nextSchedules.filter((schedule) => optionCode(schedule)),
      'create application list dates',
    )
    const nextListDate = optionName(nextSchedules.find((schedule) => optionCode(schedule)) ?? {})
    expect(nextListDate, 'create application should have a next list date option').toMatch(
      isoDatePattern,
    )

    await expectAccessiblePage(page, '/provincial/application/create', /create new application/i)
    const today = formatBusinessIsoDate()

    await page.getByRole('tab', { name: 'Application' }).click()
    await expect(page.getByRole('combobox', { name: 'Product type' })).toHaveValue(
      'Harvested Timber',
    )
    await expect(page.getByRole('combobox', { name: 'Exemption reason' })).toHaveValue('Surplus')
    const region = page.getByRole('combobox', { name: 'Region' })
    await expect(region).toHaveValue('')
    await expect(region).toBeEnabled()
    const applicationDate = page.getByRole('textbox', { name: 'Application date' })
    await expect(applicationDate).toHaveValue(today)
    await expect(applicationDate).toHaveAttribute('readonly', '')
    await expect(page.getByRole('textbox', { name: /Date received/i })).toHaveCount(0)
    const listDate = page.getByRole('group', { name: 'Advertising list date' })
    await expect(
      listDate.getByRole('radio', { name: formatIsoDateLabel(nextListDate) }),
    ).toBeChecked()
    await expect(listDate.getByRole('radio', { name: 'No list date' })).not.toBeChecked()
    await expect(page.getByRole('spinbutton', { name: 'Exemption term (days)' })).toHaveValue('180')

    await page.getByRole('tab', { name: 'Package and scale' }).click()
    const paragraphField = page.getByLabel('Location of logs')
    const normalField = page.getByLabel('Application volume (m³)')
    await expect(normalField).toHaveValue('0.0')
    await expect(page.getByLabel('Average log volume (m³)')).toHaveValue('0.0')
    const [paragraphMetrics, normalFieldMetrics] = await Promise.all([
      paragraphField.evaluate((element) => ({
        fontSize: getComputedStyle(element).fontSize,
        height: element.getBoundingClientRect().height,
        resize: getComputedStyle(element).resize,
      })),
      normalField.evaluate((element) => ({
        fontSize: getComputedStyle(element).fontSize,
        height: element.getBoundingClientRect().height,
      })),
    ])
    expect(paragraphMetrics.height).toBeGreaterThan(normalFieldMetrics.height)
    expect(paragraphMetrics.fontSize).toBe(normalFieldMetrics.fontSize)
    expect(paragraphMetrics.resize).toBe('vertical')

    await page.getByRole('tab', { name: 'Applicant' }).click()
    await expect(page.getByRole('heading', { name: 'Owner', level: 3 })).toBeVisible()
    await expect(page.getByLabel('Applicant type')).toHaveCount(0)
  })

  test('shows create application tabs and guards record-dependent actions', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/application/create', /create new application/i)

    for (const tabName of [
      'Applicant',
      'Application',
      'Package and scale',
      'Documents',
      'Remarks',
      'Offers',
    ]) {
      await expect(page.getByRole('tab', { name: tabName })).toBeVisible()
    }
    await expect(page.getByRole('tab', { name: 'Agent' })).toHaveCount(0)
    await expect(page.getByRole('tab', { name: 'Permits' })).toHaveCount(0)
    const reviewTab = page.getByRole('tab', { name: 'Review' })
    await expect(reviewTab).toBeVisible()
    await reviewTab.click()
    await expect(page.getByRole('tabpanel', { name: 'Review' })).toHaveText(
      'Available after the application is saved.',
    )

    await expect(page.getByRole('button', { name: 'Save application' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Cancel' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Save Draft' })).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Submit' })).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Back to Search' })).toHaveCount(0)

    await page.getByRole('tab', { name: 'Application' }).click()
    const regionSelect = page.getByRole('combobox', { name: 'Region' })
    await expect(page.getByRole('spinbutton', { name: 'Exemption term (days)' })).toHaveValue('180')
    await expect(page.getByLabel('Exemption term (months)')).toHaveCount(0)
    await expect(page.getByLabel('Exemption term (years)')).toHaveCount(0)
    await expect(regionSelect).toBeEnabled({ timeout: 30_000 })
    if (!(await regionSelect.inputValue()).trim()) {
      await regionSelect.click()
      const regionMenuId = await regionSelect.getAttribute('aria-controls')
      expect(regionMenuId, 'region should control a dropdown menu').toBeTruthy()
      await page.locator(`#${regionMenuId}`).getByRole('option').first().click()
    }

    await page.getByRole('tab', { name: 'Package and scale' }).click()
    const itemsPanel = page.getByRole('region', { name: 'Package and scale' })
    await expect(itemsPanel).toBeVisible()
    await expect(itemsPanel).toHaveCSS('overflow', 'visible')

    const speciesSelect = itemsPanel.getByRole('combobox', {
      name: /^Species list/,
    })
    await expect(speciesSelect).toBeEnabled({ timeout: 30_000 })
    await expect(speciesSelect).toHaveAttribute('aria-required', 'true')
    await speciesSelect.click()
    const firstSpecies = page.getByRole('option').first()
    const firstSpeciesLabel = (await firstSpecies.innerText()).trim()
    await firstSpecies.click()
    await expect(speciesSelect).toHaveAccessibleName(/Total items selected: 1/)
    await expect(speciesSelect).toBeEnabled()
    await page.getByRole('option', { name: firstSpeciesLabel, exact: true }).click()
    await expect(speciesSelect).toHaveAccessibleName(/Total items selected: 0/)
    await expect(itemsPanel.getByText('At least one species is required')).toBeVisible()
    await expect(page.getByRole('button', { name: /Create package/i })).toHaveCount(0)

    for (const section of ['Documents', 'Remarks', 'Offers', 'Review']) {
      await page.getByRole('tab', { name: section }).click()
      const panel = page.getByRole('tabpanel', { name: section, exact: true })
      await expect(panel).toHaveText('Available after the application is saved.')
      await expect(panel.locator('input, textarea')).toHaveCount(0)
    }
    await expect(page).toHaveURL(/\/provincial\/application\/create(?:\?|$)/)
  })

  test('uses save and cancel workflow on provincial create/edit pages', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, heading, saveLabel] of createWorkflowPages) {
      await expectAccessiblePage(page, path, heading)
      await expect(page.getByRole('button', { name: saveLabel, exact: true })).toBeVisible()
      await expect(page.getByRole('button', { name: 'Cancel' })).toBeVisible()
      await expect(page.getByRole('button', { name: 'Save Draft' })).toHaveCount(0)
      await expect(page.getByRole('button', { name: 'Submit' })).toHaveCount(0)
      await expect(page.getByRole('link', { name: 'Back to Search' })).toHaveCount(0)
    }
  })

  test('lists incomplete create application tabs without saving', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/application/create', /create new application/i)

    const saveNotice = page
      .locator('.cds--inline-notification')
      .filter({ hasText: 'The application number is assigned when you save.' })
    await expect(saveNotice.locator('.cds--inline-notification__title')).toHaveText(
      'The application number is assigned when you save.',
    )
    await expect(saveNotice.locator('.cds--inline-notification__subtitle')).toHaveText(
      'Documents, Remarks, Offers and Review can be added after that.',
    )

    // The Application tab and its card title use the Carbon Result icon.
    const resultIconPathData = carbonIconPathData(Result)
    const applicationTab = page.getByRole('tab', { name: 'Application', exact: true })
    await applicationTab.click()
    expect(await svgPathData(applicationTab.locator('.cds--tabs__nav-item--icon svg'))).toEqual(
      resultIconPathData,
    )
    const applicationCardTitle = page
      .getByRole('region', { name: 'Application', exact: true })
      .getByRole('heading', { name: 'Application details', exact: true })
    expect(await svgPathData(applicationCardTitle.locator('svg'))).toEqual(resultIconPathData)
    await expect(page.getByRole('combobox', { name: 'Region' })).toBeEnabled({ timeout: 30_000 })

    // Save on an empty form only validates. Any write that slips through is aborted and fails.
    const attemptedWrites: string[] = []
    const blockWrites = async (route: Route): Promise<void> => {
      const request = route.request()
      if (['GET', 'HEAD', 'OPTIONS'].includes(request.method())) {
        await route.fallback()
        return
      }
      attemptedWrites.push(`${request.method()} ${new URL(request.url()).pathname}`)
      await route.abort()
    }
    await page.route('**/api/lexis/**', blockWrites)
    try {
      await page.getByRole('button', { name: 'Save application', exact: true }).click()

      const validation = page.locator('.create-form-validation-notification')
      await expect(validation.locator('.cds--inline-notification__title')).toHaveText(
        'Cannot save yet.',
      )
      await expect(validation.locator('.cds--inline-notification__subtitle')).toHaveText(
        'Complete the required fields in Applicant, Application and Package and scale tabs.',
      )
      for (const tabName of ['Applicant', 'Application', 'Package and scale']) {
        await expect(
          page.getByRole('tab', {
            name: new RegExp(`^${tabName}, \\d+ required fields? outstanding$`),
          }),
        ).toBeVisible()
      }
      await expect(page).toHaveURL(/\/provincial\/application\/create(?:\?|$)/)
      expect(attemptedWrites).toEqual([])
    } finally {
      await page.unroute('**/api/lexis/**', blockWrites)
    }
  })

  test('shows the Blanket OIC create exemption layout without saving', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    const exemptionOptions = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/exemptions/search/options'),
    )
    const blanketOicLabel = requiredString(
      optionName(
        asRecordArray(exemptionOptions.exemptionTypes).find(
          (option) => optionCode(option) === 'B',
        ) ?? {},
      ),
      'Blanket OIC exemption type label',
    )

    await expectAccessiblePage(page, '/provincial/exemption/create', /^Create new exemption$/)
    const saveNotice = page
      .locator('.cds--inline-notification')
      .filter({ hasText: 'can be added after you save the exemption.' })
    await expect(saveNotice.locator('.cds--inline-notification__subtitle')).toHaveText(
      'Applications, documents and permits can be added after you save the exemption.',
    )
    await expect(saveNotice.locator('.cds--inline-notification__title')).toHaveCount(0)
    await expect(page.locator('.legacy-form-footer')).toHaveCount(0)
    await expect(page.getByText('Author', { exact: true })).toHaveCount(0)

    for (const tabName of ['Applications', 'Documents', 'Permits']) {
      await page.getByRole('tab', { name: tabName, exact: true }).click()
      const panel = page.getByRole('tabpanel', { name: tabName, exact: true })
      await expect(panel).toHaveText('Available after the exemption is saved.')
      await expect(panel.locator('input, textarea, button')).toHaveCount(0)
    }
    await expect(page.getByRole('tab', { name: 'Fees', exact: true })).toBeVisible()

    await page.getByRole('tab', { name: 'Exemption details', exact: true }).click()
    const detailsPanel = page.getByRole('tabpanel', { name: 'Exemption details', exact: true })
    const exemptionType = detailsPanel.getByRole('group', { name: 'Exemption type' })
    const blanketOic = exemptionType.getByRole('radio', { name: blanketOicLabel, exact: true })
    await expect(blanketOic).toBeEnabled({ timeout: 30_000 })
    await expect(exemptionType.locator('#exemptionTypeCode-O')).toBeChecked()
    await expect(exemptionType.locator('#exemptionTypeCode-M')).toHaveCount(0)
    await detailsPanel.locator('label[for="exemptionTypeCode-B"]').click()
    await expect(blanketOic).toBeChecked()

    await expect(saveNotice.locator('.cds--inline-notification__subtitle')).toHaveText(
      'Documents and Permits can be added after you save the exemption.',
    )
    await expect(saveNotice.locator('.cds--inline-notification__title')).toHaveCount(0)
    await expect(page.getByRole('tab', { name: 'Applications', exact: true })).toHaveCount(0)
    for (const tabName of ['Documents', 'Permits', 'Fees']) {
      await expect(page.getByRole('tab', { name: tabName, exact: true })).toBeVisible()
    }

    // Rows: the type, then exemption number and status, then the exemption holder.
    const fieldRows = detailsPanel.locator('.record-field-grid__row')
    await expect(fieldRows.nth(0).getByRole('group', { name: 'Exemption type' })).toBeVisible()
    const exemptionNumber = fieldRows
      .nth(1)
      .getByRole('textbox', { name: 'Exemption number', exact: true })
    const status = fieldRows.nth(1).getByRole('combobox', { name: 'Status', exact: true })
    await expect(exemptionNumber).toBeEditable()

    // The number is upper-cased as it is typed. One that is already assigned is flagged when the
    // field loses focus, and the message goes once the number changes.
    await exemptionNumber.fill('e2e')
    await expect(exemptionNumber).toHaveValue('E2E')
    await exemptionNumber.fill((await assignedExemptionNumber(page)).toLowerCase())
    await exemptionNumber.blur()
    const assignedNumberError = detailsPanel.getByText(
      'This exemption number has already been assigned',
      { exact: true },
    )
    await expect(assignedNumberError).toBeVisible()
    await exemptionNumber.fill('E2E')
    await expect(assignedNumberError).toHaveCount(0)

    await expect(status).toBeDisabled()
    await expect(status).toHaveValue('Active')
    const statusField = detailsPanel.locator('.cds--list-box__wrapper').filter({ has: status })
    await expect(statusField.locator('.required-label__marker')).toHaveCount(0)
    await expect(statusField.getByRole('button', { name: 'Clear selected item' })).toHaveCount(0)
    await expect(statusField.locator('.cds--list-box__selection')).toBeHidden()
    await expect(recordFieldValue(fieldRows.nth(2), 'Exemption holder')).toHaveText(
      'No applications associated with this exemption',
    )

    await page.getByRole('tab', { name: 'Fees', exact: true }).click()
    const feeOverride = page
      .getByRole('tabpanel', { name: 'Fees', exact: true })
      .getByRole('group', { name: 'Override fee rate?' })
    await expect(feeOverride).toBeVisible()
    const feeOverrideMarker = feeOverride.locator('legend .required-label__marker')
    await expect(feeOverrideMarker).toHaveCount(1)
    expect(
      await feeOverrideMarker.evaluate((element) => getComputedStyle(element, '::before').content),
    ).toContain('*')
    await expect(feeOverride.getByRole('radio', { name: 'No', exact: true })).toBeChecked()

    await expect(page.getByRole('button', { name: 'Save exemption', exact: true })).toBeEnabled()
    await expect(page).toHaveURL(/\/provincial\/exemption\/create(?:\?|$)/)
    expect(apiServerErrors).toEqual([])
  })

  test('can query application review search contracts', async () => {
    const page = await authenticatedIdirPage()

    const options = await readJsonResponse<ApplicationReviewSearchOptionsResponse>(
      await getWithAuth(page, '/api/lexis/application-reviews/search/options'),
    )
    expect(Array.isArray(options.productTypes)).toBe(true)
    expect(Array.isArray(options.regions)).toBe(true)
    expect(Array.isArray(options.reviewStatuses)).toBe(true)
    expectNaturalResourceRegions(options.regions, 'application review search options')

    const search = await readJsonResponse<ApplicationReviewSearchResponse>(
      await getWithAuth(page, '/api/lexis/application-reviews/search', {
        params: {
          page: '0',
          size: '2',
        },
      }),
    )
    expect(Array.isArray(search.results)).toBe(true)
    expect(search.total).toEqual(expect.any(Number))
    expect(search.page).toBe(0)
    expect(search.size).toBe(2)

    const count = await readJsonResponse<SearchCountResponse>(
      await getWithAuth(page, '/api/lexis/application-reviews/search/count'),
    )
    expect(count.total).toEqual(expect.any(Number))

    const preview = await readJsonResponse<ApplicationReviewPreviewResponse>(
      await getWithAuth(page, '/api/lexis/application-reviews/search/preview', {
        params: {
          page: '0',
          size: '2',
        },
      }),
    )
    expect(Array.isArray(preview.results)).toBe(true)
    expect(preview.hasNext).toEqual(expect.any(Boolean))
    expect(preview.page).toBe(0)
    expect(preview.size).toBe(2)
  })

  test('can query provincial and federal application search contracts', async () => {
    const page = await authenticatedIdirPage()

    const provincialOptions = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/applications/search/options'),
    )
    expect(Array.isArray(provincialOptions.productTypes)).toBe(true)
    expect(Array.isArray(provincialOptions.regions)).toBe(true)
    expectNaturalResourceRegions(provincialOptions.regions, 'provincial application options')
    expectApplicationScheduleOptions(
      provincialOptions.currentSchedules,
      'provincial application list dates',
    )
    expectApplicationScheduleOptions(
      provincialOptions.nextSchedules,
      'provincial application next list dates',
    )
    expectFutureScheduleOptions(
      asRecordArray(provincialOptions.nextSchedules).filter((schedule) => optionCode(schedule)),
      'provincial application next list dates',
    )

    const provincialSearch = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/applications/search', {
        params: {
          page: '0',
          size: '2',
        },
      }),
    )
    expect(Array.isArray(provincialSearch.results)).toBe(true)
    expect(provincialSearch.total).toEqual(expect.any(Number))
    expect(provincialSearch.page).toBe(0)
    expect(provincialSearch.size).toBe(2)

    const provincialCount = await readJsonResponse<SearchCountResponse>(
      await getWithAuth(page, '/api/lexis/applications/search/count'),
    )
    expect(provincialCount.total).toEqual(expect.any(Number))

    const federalOptions = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/federal/applications/search/options'),
    )
    expect(Array.isArray(federalOptions.applicationStatuses)).toBe(true)

    const federalSearch = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/federal/applications/search', {
        params: {
          page: '0',
          size: '2',
        },
      }),
    )
    expect(Array.isArray(federalSearch.results)).toBe(true)
    expect(federalSearch.total).toEqual(expect.any(Number))
    expect(federalSearch.page).toBe(0)
    expect(federalSearch.size).toBe(2)

    const federalCount = await readJsonResponse<SearchCountResponse>(
      await getWithAuth(page, '/api/lexis/federal/applications/search/count'),
    )
    expect(federalCount.total).toEqual(expect.any(Number))
  })

  test('exposes linked exemption descriptions used by the client summary', async () => {
    const page = await authenticatedIdirPage()

    const exemptionSearch = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/exemptions/search', {
        params: {
          exemptionType: 'M',
          page: '0',
          size: '1',
        },
      }),
    )
    const exemptionNumber = requiredString(
      asRecordArray(exemptionSearch.results)[0]?.exemptionNumber,
      'Ministerial exemption number',
    )

    const applicationSearch = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/applications/search', {
        params: {
          exemptionNumber,
          page: '0',
          size: '2',
        },
      }),
    )
    const linkedApplications = asRecordArray(applicationSearch.results)
    const exactLinkedApplication = linkedApplications.find(
      (application) => String(application.exemptionNumber ?? '').trim() === exemptionNumber,
    )

    expect(exactLinkedApplication).toBeDefined()
    expect(exactLinkedApplication?.exemptionTypeDescription).toBe('Ministerial')
  })

  test('returns one canonical row for exemptions duplicated by legacy joins', async () => {
    const page = await authenticatedIdirPage()

    for (const exemptionNumber of ['24-8706', '22-8606', '18-8483']) {
      const search = await readJsonResponse<GenericSearchResponse>(
        await getWithAuth(page, '/api/lexis/exemptions/search', {
          params: {
            exemptionNumber,
            page: '0',
            size: '10',
          },
        }),
      )
      const results = asRecordArray(search.results)

      expect(search.total).toBe(1)
      expect(results).toHaveLength(1)
      expect(String(results[0]?.exemptionNumber ?? '').trim()).toBe(exemptionNumber)

      const count = await readJsonResponse<SearchCountResponse>(
        await getWithAuth(page, '/api/lexis/exemptions/search/count', {
          params: { exemptionNumber },
        }),
      )
      expect(count.total).toBe(1)
    }
  })

  test('can query exemption, offer, and permit search contracts', async () => {
    const page = await authenticatedIdirPage()

    for (const [optionsPath, searchPath, countPath] of [
      [
        '/api/lexis/exemptions/search/options',
        '/api/lexis/exemptions/search',
        '/api/lexis/exemptions/search/count',
      ],
      [
        '/api/lexis/purchase-offers/search/options',
        '/api/lexis/purchase-offers/search',
        '/api/lexis/purchase-offers/search/count',
      ],
      [
        '/api/lexis/permits/search/options',
        '/api/lexis/permits/search',
        '/api/lexis/permits/search/count',
      ],
    ] as const) {
      const options = await readJsonResponse<GenericOptionsResponse>(
        await getWithAuth(page, optionsPath),
      )
      expect(options).toEqual(expect.any(Object))
      expectNaturalResourceRegions(options.regions, `${optionsPath} region options`)

      const search = await readJsonResponse<GenericSearchResponse>(
        await getWithAuth(page, searchPath, {
          params: {
            page: '0',
            size: '2',
          },
        }),
      )
      expect(Array.isArray(search.results)).toBe(true)
      expect(search.total).toEqual(expect.any(Number))
      expect(search.page).toBe(0)
      expect(search.size).toBe(2)

      const count = await readJsonResponse<SearchCountResponse>(await getWithAuth(page, countPath))
      expect(count.total).toEqual(expect.any(Number))
    }
  })

  test('supports the working group search page sizes', async () => {
    const page = await authenticatedIdirPage()

    for (const contract of searchPageSizeContracts) {
      for (const size of ['20', '50', '100', '200']) {
        const response = await readJsonResponse<GenericSearchResponse>(
          await getWithAuth(page, contract.path, {
            params: {
              ...contract.params,
              page: '0',
              size,
            },
          }),
        )

        expect(Array.isArray(response.results), `${contract.source} should return results`).toBe(
          true,
        )
        expect(response.page, `${contract.source} should echo the requested first page`).toBe(0)
        expect(response.size, `${contract.source} should support page size ${size}`).toBe(
          Number(size),
        )
      }
    }
  })

  test('uses configured default browser search page sizes', async () => {
    const page = await authenticatedIdirPage()

    for (const contract of searchDefaultPageSizePages) {
      const expectedPageSize = contract.source === 'application review search' ? '100' : '10'
      const searchResponsePromise = page.waitForResponse((response) => {
        if (response.request().method() !== 'GET') {
          return false
        }

        try {
          return new URL(response.url()).pathname === contract.searchPath
        } catch {
          return false
        }
      })

      // Observe both promises immediately so a navigation failure cannot leave an
      // unhandled response-wait rejection when Playwright closes this worker's page.
      const [searchResponse] = await Promise.all([
        searchResponsePromise,
        expectAccessiblePage(page, contract.pagePath, contract.heading),
      ])
      const searchUrl = new URL(searchResponse.url())
      expect(searchResponse.ok(), `${contract.source} initial request should succeed`).toBe(true)
      expect(searchUrl.searchParams.get('page'), `${contract.source} should start on page 0`).toBe(
        '0',
      )
      expect(
        searchUrl.searchParams.get('size'),
        `${contract.source} should request the configured default page size`,
      ).toBe(expectedPageSize)
    }
  })

  test('resolves exact counts for every deferred browser search', async () => {
    const page = await authenticatedIdirPage()

    for (const contract of deferredSearchCountPages) {
      const countResponsePromise = page.waitForResponse(
        (response) => {
          if (response.request().method() !== 'GET') {
            return false
          }

          try {
            return new URL(response.url()).pathname === contract.countPath
          } catch {
            return false
          }
        },
        { timeout: 60_000 },
      )

      await expectAccessiblePage(page, contract.pagePath, contract.heading)
      await expect(
        page.locator('.legacy-search-table-content'),
        `${contract.source} rows should become usable before the exact count resolves`,
      ).toHaveAttribute('aria-busy', 'false', { timeout: 30_000 })

      const countResponse = await countResponsePromise
      const countResponseText = await countResponse.text()
      expect(
        countResponse.ok(),
        `${contract.source} count request failed: ${redactedTextSnippet(countResponseText)}`,
      ).toBe(true)

      const count = JSON.parse(countResponseText) as SearchCountResponse
      expect(count.total, `${contract.source} count should be numeric`).toEqual(expect.any(Number))

      const resultCount = page.locator('.legacy-search-table-toolbar .legacy-search-result-count')
      await expect(
        resultCount,
        `${contract.source} should replace its count skeleton with the exact number`,
      ).toHaveText(exactSearchResultCountLabel(count.total as number, contract.resultName), {
        timeout: 30_000,
      })
      await expect(resultCount.locator('.legacy-search-result-count-skeleton')).toHaveCount(0)
    }
  })

  test('shows only the empty state when a search has no results', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, heading, resultName] of [
      [
        `/provincial/application?applicationNumber=${missingApplicationNumber}`,
        /^Application search$/,
        'application',
      ],
      [
        '/provincial/exemption?exemptionNumber=LEXIS-E2E-MISSING',
        /^Exemption search$/,
        'exemption',
      ],
      ['/provincial/offers?packageNumber=LEXIS-E2E-MISSING', /^Offer search$/, 'offer'],
      ['/provincial/permit?permitNumber=LEXIS-E2E-MISSING', /^Permit search$/, 'permit'],
      [
        `/federal?applicationNumber=${missingApplicationNumber}`,
        /^Federal application search$/,
        'application',
      ],
    ] as const) {
      await expectAccessiblePage(page, path, heading)
      await expectOnlyEmptySearchState(page, resultName)
    }
  })

  test('shows search subtitles and the exemption search client columns', async () => {
    const page = await authenticatedIdirPage()

    for (const [path, heading, subtitle] of [
      [
        '/provincial/application',
        /^Application search$/,
        'Find applications and check their status',
      ],
      ['/provincial/exemption', /^Exemption search$/, 'Find exemptions and check their status'],
      ['/provincial/offers', /^Offer search$/, 'Find offers and check their status'],
      ['/provincial/permit', /^Permit search$/, 'Find permits and check their status'],
    ] as const) {
      await expectAccessiblePage(page, path, heading)
      await expect(page.locator('.lexis-page-header__subtitle')).toHaveText(subtitle)
    }

    await expectAccessiblePage(
      page,
      '/provincial/exemption?page=1&pageSize=10',
      /^Exemption search$/,
    )
    const resultsTable = page.getByRole('region', { name: 'Search results table', exact: true })
    await expect(resultsTable).toHaveAttribute('aria-busy', 'false', { timeout: 30_000 })
    const table = resultsTable.getByRole('table')
    await expect(table.locator('thead th[aria-sort] .cds--table-header-label')).toHaveText([
      'Exemption',
      'Type',
      'Status',
      'Owner client number',
      'Agent client number',
      'Approval volume (m³)',
      'Balance remaining (m³)',
      'List date',
      'Expiry date',
      'Region',
    ])
    for (const name of ['Owner client number', 'Agent client number']) {
      await expect(table.getByRole('columnheader', { name, exact: true })).toBeVisible()
    }
  })

  test('explains a reversed search date range', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/provincial/application', /^Application search$/)
    const listDateFrom = page.getByLabel('List date from', { exact: true })
    const listDateTo = page.getByLabel('List date to', { exact: true })
    await listDateFrom.fill('2030-02-01')
    await listDateTo.fill('2030-01-01')
    await listDateTo.press('Escape')

    const rangeError = page.getByText('Must be on or after List date from.', { exact: true })
    await expect(rangeError).toBeVisible()
    // Search stays enabled; it runs no search and moves focus to the field with the error.
    const search = page.getByRole('button', { name: 'Search', exact: true })
    await expect(search).toBeEnabled()
    await search.click()
    await expect(listDateTo).toBeFocused()
    await expect(page.getByRole('region', { name: 'Search results', exact: true })).toHaveCount(0)

    await page.getByRole('button', { name: 'Clear all', exact: true }).click()
    await expect(rangeError).toHaveCount(0)
    await expect(search).toBeEnabled()
  })

  test('keeps the Search button named and focused while a search runs', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(
      page,
      `/provincial/application?applicationNumber=${missingApplicationNumber}`,
      /^Application search$/,
    )
    await expectOnlyEmptySearchState(page, 'application')

    // Hold the next search response so the in-progress state can be checked.
    let releaseSearch = (): void => undefined
    const searchHeld = new Promise<void>((resolve) => {
      releaseSearch = resolve
    })
    let heldSearches = 0
    const isApplicationSearch = (url: URL): boolean =>
      url.pathname === '/api/lexis/applications/search'
    const holdSearch = async (route: Route): Promise<void> => {
      heldSearches += 1
      await searchHeld
      await route.fallback()
    }
    await page.route(isApplicationSearch, holdSearch)
    const searchButton = page.getByRole('button', { name: 'Search', exact: true })
    try {
      // A number not searched yet in this page load, so the search goes to the server.
      await page
        .getByRole('textbox', { name: 'Application number', exact: true })
        .fill(String(Number(missingApplicationNumber) - 1))
      await searchButton.click()
      await expect.poll(() => heldSearches).toBeGreaterThan(0)
      await expect(searchButton).toHaveAttribute('aria-disabled', 'true')
      await expect(searchButton).toBeFocused()
      await expect(searchButton).toHaveText('Search')
      await expect(page.getByRole('button', { name: /^Searching/ })).toHaveCount(0)
    } finally {
      releaseSearch()
      await page.unroute(isApplicationSearch, holdSearch)
    }

    await expect(searchButton).not.toHaveAttribute('aria-disabled', 'true', { timeout: 30_000 })
    await expectOnlyEmptySearchState(page, 'application')
  })

  test('shows permit status as text inside the Permit tab', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    const permitSearch = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/permits/search', {
        params: { page: '0', size: '1' },
      }),
    )
    const permitNumber = requiredString(
      asRecordArray(permitSearch.results)[0]?.permitNumber,
      'Permit number',
    )

    await expectAccessiblePage(
      page,
      `/provincial/permit/${encodeURIComponent(permitNumber)}`,
      new RegExp(`^Permit ${permitNumber}\\b`),
    )
    // The status tag stays beside the title.
    const headerStatus = page.locator('.lexis-page-header__status .lexis-status-tag')
    await expect(headerStatus).toBeVisible({ timeout: 30_000 })
    const statusLabel = (await headerStatus.innerText()).trim()

    await page.getByRole('tab', { name: 'Permit', exact: true }).click()
    const permitPanel = page.getByRole('tabpanel', { name: 'Permit', exact: true })
    const statusValue = recordFieldValue(permitPanel, 'Status')
    await expect(statusValue).toHaveCount(1)
    await expect(statusValue).toHaveText(statusLabel)
    await expect(statusValue.locator('.lexis-status-tag')).toHaveCount(0)
    expect(apiServerErrors).toEqual([])
  })

  test('can query application maintenance reference data contracts', async () => {
    const page = await authenticatedIdirPage()

    for (const path of [
      '/api/lexis/rpc/application-details/species-codes',
      '/api/lexis/rpc/application-details/package-status-codes',
      '/api/lexis/rpc/application-details/grade-codes',
    ]) {
      const referenceData = await readJsonResponse<ReferenceDataResponse>(
        await getWithAuth(page, path),
      )
      expect(Array.isArray(referenceData), `${path} should return an array`).toBe(true)
    }
  })

  test('can query admin policy and report option contracts', async () => {
    const page = await authenticatedIdirPage()

    const feePolicies = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/admin/policies/fee'),
    )
    expect(Array.isArray(feePolicies.results)).toBe(true)
    expect(feePolicies.total).toEqual(expect.any(Number))
    expect(feePolicies.page).toBe(0)
    expect(feePolicies.size).toBe(100)

    const filPolicies = await readJsonResponse<GenericSearchResponse>(
      await getWithAuth(page, '/api/lexis/admin/policies/fil'),
    )
    expect(Array.isArray(filPolicies.results)).toBe(true)
    expect(filPolicies.total).toEqual(expect.any(Number))
    expect(filPolicies.page).toBe(0)
    expect(filPolicies.size).toBe(100)

    const reportOptions = await readJsonResponse<GenericOptionsResponse>(
      await getWithAuth(page, '/api/lexis/reports/options'),
    )
    expect(Array.isArray(reportOptions.regions)).toBe(true)
    expect(Array.isArray(reportOptions.reportJurisdictions)).toBe(true)
    expectNaturalResourceRegions(reportOptions.regions, 'report options')
    expectReportScheduleOptions(reportOptions.currentSchedules, 'report list dates')
  })

  test('opens legacy-equivalent administrator policy add forms without saving', async () => {
    const page = await authenticatedIdirPage()
    const apiServerErrors = collectApiServerErrors(page)

    for (const [path, heading, regionName, addAction, fieldLabels] of [
      [
        '/admin/policies/fee',
        /multiplication factor/i,
        'Fee policies',
        'Add fee policy',
        ['Policy effective date', 'Region', 'Fee increase percentage'],
      ],
      [
        '/admin/policies/fil',
        /non-appraised sec\.3 fil%/i,
        'Fee in lieu policies',
        'Add fee in lieu policy',
        ['Policy effective date', 'Fee in lieu percentage'],
      ],
    ] as const) {
      await expectAccessiblePage(page, path, heading)

      const policyRegion = page.getByRole('region', { name: regionName })
      const addButton = policyRegion.getByRole('button', { name: addAction })
      await expect(addButton).toBeEnabled({ timeout: 30_000 })
      await addButton.click()

      const panel = page.getByRole('complementary', { name: addAction })
      await expect(panel).toBeVisible()
      for (const fieldLabel of fieldLabels) {
        await expect(panel.getByLabel(fieldLabel)).toBeVisible()
      }
      await expect(panel.getByLabel('Policy effective date')).toBeFocused()
      await panel.getByRole('button', { name: 'Cancel' }).click()
      await expect(panel).toHaveCount(0)
      await expect(addButton).toBeFocused()
    }

    expect(apiServerErrors).toEqual([])
  })

  test('creates, updates, and cleans up future administrator policies', async () => {
    test.skip(
      !isSharedTestRegressionBaseUrl(E2E_BASE_URL),
      'Persistent policy regression runs only against shared TEST.',
    )

    const page = await authenticatedIdirPage()
    const cleanup = new RegressionCleanupStack()
    const feePolicyPath = '/api/lexis/admin/policies/fee'
    const filPolicyPath = '/api/lexis/admin/policies/fil'
    const listPolicyRows = async (path: string): Promise<Record<string, unknown>[]> => {
      const response = await readJsonResponse<GenericSearchResponse>(
        await getWithAuth(page, path, {
          params: {
            page: '0',
            size: '200',
            sortField: 'effective_date',
            sortDirection: 'desc',
          },
        }),
      )
      return asRecordArray(response.results)
    }
    const policyRowId = (row: Record<string, unknown>): string =>
      String(row.lexisFeePolicyId ?? row.lexisFILPolicyId ?? '').trim()
    const availableFutureDate = (
      existingRows: Record<string, unknown>[],
      isSameKey: (row: Record<string, unknown>, candidate: string) => boolean,
      startSalt: number,
    ): string => {
      for (let attempt = 0; attempt < 30; attempt += 1) {
        const candidate = uniqueRegressionFutureDate(startSalt + attempt)
        if (!existingRows.some((row) => isSameKey(row, candidate))) {
          return candidate
        }
      }
      throw new Error('Unable to reserve a unique future policy date for TEST regression.')
    }
    const deletePolicyIfPresent = async (
      path: string,
      policyId: string,
      label: string,
    ): Promise<void> => {
      if (!(await listPolicyRows(path)).some((row) => policyRowId(row) === policyId)) {
        return
      }
      const result = await readJsonResponse<AdminPolicyMutationResponse>(
        await deleteWithCsrf(page, `${path}/${policyId}`),
      )
      expect(result.success, `${label} cleanup should succeed`).toBe(true)
      expect(
        (await listPolicyRows(path)).some((row) => policyRowId(row) === policyId),
        `${label} cleanup should remove the created row`,
      ).toBe(false)
    }
    let primaryError: unknown

    try {
      const reportOptions = await readJsonResponse<GenericOptionsResponse>(
        await getWithAuth(page, '/api/lexis/reports/options'),
      )
      const regionOptions = asRecordArray(reportOptions.regions)
      expectNaturalResourceRegions(regionOptions, 'policy regression regions')
      const orgUnitNo = requiredString(optionCode(regionOptions[0]), 'Policy regression region')
      const existingFeePolicies = await listPolicyRows(feePolicyPath)
      const existingFilPolicies = await listPolicyRows(filPolicyPath)
      const feeEffectiveDate = availableFutureDate(
        existingFeePolicies,
        (row, candidate) =>
          String(row.effectiveDate ?? '') === candidate &&
          String(row.orgUnitNo ?? '') === orgUnitNo,
        0,
      )
      const filEffectiveDate = availableFutureDate(
        existingFilPolicies,
        (row, candidate) => String(row.effectiveDate ?? '') === candidate,
        100,
      )

      const addedFeePolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await postWithCsrf(page, feePolicyPath, {
          data: {
            effectiveDate: feeEffectiveDate,
            orgUnitNo,
            policyPercentage: '12',
          },
        }),
      )
      const feePolicyId = requiredString(
        addedFeePolicy.lexisFeePolicyId,
        'Regression fee policy id',
      )
      expect(Number.isSafeInteger(Number(feePolicyId))).toBe(true)
      expect(Number(feePolicyId)).toBeGreaterThan(0)
      // Track the created record before response assertions so failures still run cleanup.
      const feePolicyCleanup = cleanup.defer('delete future fee policy', () =>
        deletePolicyIfPresent(feePolicyPath, feePolicyId, 'Fee policy'),
      )
      expect(addedFeePolicy.success).toBe(true)
      expect(asStringArray(addedFeePolicy.errors)).toEqual([])
      expect(addedFeePolicy.effectiveDate).toBe(feeEffectiveDate)
      expect(String(addedFeePolicy.orgUnitNo)).toBe(orgUnitNo)
      expect(String(addedFeePolicy.percentIncrease)).toBe('12')
      requiredString(addedFeePolicy.entryUserId, 'Regression fee policy entry user')
      requiredString(addedFeePolicy.entryTimestamp, 'Regression fee policy entry timestamp')
      let listedFeePolicy = (await listPolicyRows(feePolicyPath)).find(
        (row) => policyRowId(row) === feePolicyId,
      )
      expect(listedFeePolicy).toBeDefined()
      expect(String(listedFeePolicy?.percentIncrease)).toBe('12')

      const updatedFeePolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await putWithCsrf(page, `${feePolicyPath}/${feePolicyId}`, {
          data: {
            effectiveDate: feeEffectiveDate,
            orgUnitNo,
            policyPercentage: '13',
          },
        }),
      )
      expect(updatedFeePolicy.success).toBe(true)
      expect(asStringArray(updatedFeePolicy.errors)).toEqual([])
      expect(updatedFeePolicy.lexisFeePolicyId).toEqual(addedFeePolicy.lexisFeePolicyId)
      expect(String(updatedFeePolicy.percentIncrease)).toBe('13')
      requiredString(updatedFeePolicy.updateUserId, 'Regression fee policy update user')
      requiredString(updatedFeePolicy.updateTimestamp, 'Regression fee policy update timestamp')
      listedFeePolicy = (await listPolicyRows(feePolicyPath)).find(
        (row) => policyRowId(row) === feePolicyId,
      )
      expect(String(listedFeePolicy?.percentIncrease)).toBe('13')

      const deletedFeePolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await deleteWithCsrf(page, `${feePolicyPath}/${feePolicyId}`),
      )
      expect(deletedFeePolicy.success).toBe(true)
      expect(
        (await listPolicyRows(feePolicyPath)).some((row) => policyRowId(row) === feePolicyId),
      ).toBe(false)
      feePolicyCleanup.complete()

      const addedFilPolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await postWithCsrf(page, filPolicyPath, {
          data: {
            effectiveDate: filEffectiveDate,
            filPercentage: '23',
          },
        }),
      )
      const filPolicyId = requiredString(
        addedFilPolicy.lexisFILPolicyId,
        'Regression fee in lieu policy id',
      )
      expect(Number.isSafeInteger(Number(filPolicyId))).toBe(true)
      expect(Number(filPolicyId)).toBeGreaterThan(0)
      const filPolicyCleanup = cleanup.defer('delete future fee in lieu policy', () =>
        deletePolicyIfPresent(filPolicyPath, filPolicyId, 'Fee in lieu policy'),
      )
      expect(addedFilPolicy.success).toBe(true)
      expect(asStringArray(addedFilPolicy.errors)).toEqual([])
      expect(addedFilPolicy.effectiveDate).toBe(filEffectiveDate)
      expect(String(addedFilPolicy.filPercent)).toBe('23')
      requiredString(addedFilPolicy.entryUserId, 'Regression fee in lieu policy entry user')
      requiredString(addedFilPolicy.entryTimestamp, 'Regression fee in lieu policy entry timestamp')
      let listedFilPolicy = (await listPolicyRows(filPolicyPath)).find(
        (row) => policyRowId(row) === filPolicyId,
      )
      expect(listedFilPolicy).toBeDefined()
      expect(String(listedFilPolicy?.filPercent)).toBe('23')

      const updatedFilPolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await putWithCsrf(page, `${filPolicyPath}/${filPolicyId}`, {
          data: {
            effectiveDate: filEffectiveDate,
            filPercentage: '24',
          },
        }),
      )
      expect(updatedFilPolicy.success).toBe(true)
      expect(asStringArray(updatedFilPolicy.errors)).toEqual([])
      expect(updatedFilPolicy.lexisFILPolicyId).toEqual(addedFilPolicy.lexisFILPolicyId)
      expect(String(updatedFilPolicy.filPercent)).toBe('24')
      requiredString(updatedFilPolicy.updateUserId, 'Regression fee in lieu policy update user')
      requiredString(
        updatedFilPolicy.updateTimestamp,
        'Regression fee in lieu policy update timestamp',
      )
      listedFilPolicy = (await listPolicyRows(filPolicyPath)).find(
        (row) => policyRowId(row) === filPolicyId,
      )
      expect(String(listedFilPolicy?.filPercent)).toBe('24')

      const deletedFilPolicy = await readJsonResponse<AdminPolicyMutationResponse>(
        await deleteWithCsrf(page, `${filPolicyPath}/${filPolicyId}`),
      )
      expect(deletedFilPolicy.success).toBe(true)
      expect(
        (await listPolicyRows(filPolicyPath)).some((row) => policyRowId(row) === filPolicyId),
      ).toBe(false)
      filPolicyCleanup.complete()
    } catch (error) {
      primaryError = error
    }

    const cleanupFailures = await cleanup.run()
    const failures = [...cleanupFailures]
    if (primaryError !== undefined) {
      failures.unshift(
        primaryError instanceof Error ? primaryError : new Error(String(primaryError)),
      )
    }
    throwRegressionFailures('Administrator policy regression and cleanup failed.', failures)
  })

  test('rejects export schedule administration API access', async () => {
    const page = await authenticatedIdirPage()

    const expectForbidden = async (method: string, response: APIResponse): Promise<void> => {
      const responseText = await response.text()
      expect(
        response.status(),
        `${method} /api/lexis/admin/schedules should be forbidden: ${redactedTextSnippet(responseText)}`,
      ).toBe(403)
    }

    await expectForbidden('GET', await getWithAuth(page, '/api/lexis/admin/schedules'))
    await expectForbidden(
      'POST',
      await postWithCsrf(page, '/api/lexis/admin/schedules', { data: {} }),
    )
    await expectForbidden(
      'PUT',
      await putWithCsrf(page, '/api/lexis/admin/schedules/0', { data: {} }),
    )
    await expectForbidden('DELETE', await deleteWithCsrf(page, '/api/lexis/admin/schedules/0'))
  })

  test('shows advertising list report listing date controls', async () => {
    const page = await authenticatedIdirPage()

    await expectAccessiblePage(page, '/reports/biweeklyListing', /advertising list/i)

    await expect(page.getByRole('heading', { name: 'Advertising List' })).toBeVisible()
    await expect(page.getByText('Advertising list output in PDF or CSV format.')).toBeVisible()
    await expect(page.getByRole('combobox', { name: 'Jurisdiction' })).toBeVisible()
    await expect(page.getByLabel('Listing from date')).toBeVisible()
    await expect(page.getByLabel('Listing to date')).toBeVisible()
    await expect(page.getByRole('combobox', { name: 'Output format' })).toHaveValue('PDF')
    await expect(page.getByRole('button', { name: 'Generate report' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Clear all' })).toBeVisible()
  })

  test('generates advertising list PDF report', async () => {
    const page = await authenticatedIdirPage()

    const response = await postAdvertisingListReport(page, 'PDF')
    const body = await readReportBody(response, 'advertising list PDF report')
    const headers = response.headers()

    expect(headers['content-type']?.toLowerCase() ?? '').toContain('application/pdf')
    expect(headers['content-disposition'] ?? '').toContain('advertising-list.pdf')
    expect(body.length, 'advertising list PDF should not be empty').toBeGreaterThan(100)
    expect(body.toString('utf8', 0, 4)).toBe('%PDF')
  })

  test('generates advertising list CSV report with the legacy column contract', async () => {
    const page = await authenticatedIdirPage()

    const response = await postAdvertisingListReport(page, 'CSV')
    const body = await readReportBody(response, 'advertising list CSV report')
    const headers = response.headers()
    const csv = body.toString('utf8')
    const header = csv.split(/\r?\n/, 1)[0] ?? ''
    const expectedHeader = [
      'Notification Date',
      'Region',
      'Client Name',
      'Client Address 1',
      'Client Address 2',
      'Client Address 3',
      'Client City',
      'Client Province',
      'Client Postal Code',
      'Client Contact Name',
      'Client Contact Phone',
      'Client Contact Email',
      'Jurisdiction Code',
      'Application Number',
      'Species Enduse',
      'Product Type',
      'Product Location',
      'Exemption Application Volume',
      'Average Log Volume',
      'Agent Name',
      'Agent Phone',
      'Agent Contact Name',
      'Agent Contact Email',
      'Package Number',
      'Package Volume',
      'Age Class',
      'Average Length',
      'Average Diameter',
    ]
      .map((column) => `"${column}"`)
      .join(',')

    expect(headers['content-type']?.toLowerCase() ?? '').toContain('application/vnd.ms-excel')
    expect(headers['content-disposition'] ?? '').toMatch(/biweeklyListing\d{4}-\d{2}-\d{2}\.csv/)
    expect(header).toBe(expectedHeader)
  })

  test('validates protected writes and rejects missing scoped resources', async () => {
    const page = await authenticatedIdirPage()

    await expectInvalidApplicationCreateValidation(
      await postWithCsrf(page, '/api/lexis/rpc/application-details/application', {
        form: {
          validation: 'true',
          ownerApplicantType: '',
          applicationDate: '',
          exemptionTerm: '0',
          dateReceived: '',
          applicationVolume: '0',
          logLocation: '',
          ownerClientNumber: '',
          ownerClientLocationCode: '',
          ownerContactName: '',
          exemptionReason: '',
          region: '',
          productTypeCode: '',
          ageClass: '',
          applicationEndUseCode: '',
          selectedSpecies: '',
        },
      }),
    )

    const approveResponse = await postWithCsrf(
      page,
      `/api/lexis/application-reviews/${missingApplicationNumber}/approve`,
    )
    expect(approveResponse.status()).toBe(403)

    const rejectResponse = await postWithCsrf(
      page,
      `/api/lexis/application-reviews/${missingApplicationNumber}/status`,
      {
        data: {
          statusCode: 'REJ',
          remark: 'IDIR admin regression authorization check',
          clientEmailAddress: '',
        },
      },
    )
    expect(rejectResponse.status()).toBe(403)

    const emailResponse = await postWithCsrf(
      page,
      `/api/lexis/application-reviews/${missingApplicationNumber}/status-email`,
      {
        data: {
          statusCode: 'REJ',
          remark: 'IDIR admin regression authorization check',
          clientEmailAddress: '',
        },
      },
    )
    expect(emailResponse.status()).toBe(403)

    const rtmSearchResponse = await getWithAuth(page, '/api/lexis/rtm/emslogamv', {
      params: {
        retrievalDate: '2026-01-01',
        growthIndicator: 'S',
      },
    })
    const rtmSearchText = await rtmSearchResponse.text()
    expect(rtmSearchResponse.status(), redactedTextSnippet(rtmSearchText)).toBe(200)
    expect(JSON.parse(rtmSearchText)).toEqual(expect.any(Array))

    const invalidRtmBatch = await readJsonResponse<Record<string, unknown>>(
      await postWithCsrf(page, '/api/lexis/rtm/emslogamv/batch', {
        data: { values: [] },
      }),
      422,
    )
    expect(invalidRtmBatch.status).toBe('validation_failed')
    expect(asStringArray(invalidRtmBatch.errors)).toContain(
      'At least one AMV table value is required.',
    )
  })

  test('rejects EICAR application submission uploads named as XML and GeoJSON', async () => {
    const page = await authenticatedIdirPage()

    for (const file of infectedApplicationSubmissionFiles()) {
      for (const path of [
        '/api/lexis/application-submissions/validation',
        '/api/lexis/application-submissions',
      ] as const) {
        expectApplicationSubmissionVirusScanRejection(
          await postRegressionApplicationSubmissionFile(page, path, file),
          `${file.name} ${path}`,
        )
      }
    }
  })

  test('creates and deletes an admin notification', async () => {
    test.skip(
      !isSharedTestRegressionBaseUrl(E2E_BASE_URL),
      'Notification mutation regression runs only against shared TEST.',
    )

    const page = await authenticatedIdirPage()
    const cleanup = new RegressionCleanupStack()
    const notificationApiPath = '/api/lexis/admin/notifications'
    const notificationTitle = `LEXIS E2E notification ${Date.now().toString(36).toUpperCase()}`
    const notificationMessage = 'This is a TEST regression notification.'
    const apiServerErrors = collectApiServerErrors(page)
    const notificationCleanup = cleanup.defer('delete admin notification', async () => {
      const notifications = asRecordArray(
        await readJsonResponse<unknown>(await getWithAuth(page, notificationApiPath)),
      )
      const matchingNotifications = notifications.filter(
        (notification) => String(notification.title ?? '') === notificationTitle,
      )

      for (const notification of matchingNotifications) {
        const notificationId = Number(notification.id)
        expect(notificationId).toBeGreaterThan(0)
        const response = await deleteWithCsrf(page, `${notificationApiPath}/${notificationId}`)
        expect([204, 404]).toContain(response.status())
      }
    })
    let primaryError: unknown

    try {
      await expectAccessiblePage(page, '/notifications', /^Notifications$/)
      await page.getByRole('button', { name: 'New notification' }).click()

      const editor = page.getByRole('complementary', { name: 'New notification' })
      await expect(editor).toBeVisible()
      await editor.getByLabel('Title').fill(notificationTitle)
      await editor.getByLabel('Notification content editor').fill(notificationMessage)
      const warningLevel = editor.getByRole('radio', { name: /^Warning/ })
      await editor.locator('label[for="notification-level-warning"]').click()
      await expect(warningLevel).toBeChecked()
      await expect(editor.getByRole('checkbox', { name: 'All roles' })).toBeChecked()

      const createResponsePromise = page.waitForResponse(
        (response) =>
          response.request().method() === 'POST' &&
          new URL(response.url()).pathname === notificationApiPath,
      )
      await editor.getByRole('button', { name: 'Publish' }).click()
      const createResponse = await createResponsePromise
      expect(createResponse.status()).toBe(201)
      const createdNotification = (await createResponse.json()) as Record<string, unknown>
      const createdNotificationId = Number(createdNotification.id)
      expect(createdNotificationId).toBeGreaterThan(0)

      await expect(page.getByText('Notification published', { exact: true })).toBeVisible()
      const notification = page
        .getByRole('listitem')
        .filter({ has: page.getByRole('heading', { name: notificationTitle, exact: true }) })
      await expect(notification).toBeVisible()
      await expect(notification.getByText(notificationMessage, { exact: true })).toBeVisible()
      await expect(notification.getByText('Warning', { exact: true })).toBeVisible()

      const deleteResponsePromise = page.waitForResponse(
        (response) =>
          response.request().method() === 'DELETE' &&
          new URL(response.url()).pathname === `${notificationApiPath}/${createdNotificationId}`,
      )
      await notification.getByRole('button', { name: 'Delete' }).click()
      const confirmation = page.getByRole('dialog', { name: 'Delete this notification?' })
      await expect(confirmation).toContainText(notificationTitle)
      await confirmation.getByRole('button', { name: 'Delete' }).click()
      const deleteResponse = await deleteResponsePromise
      expect(deleteResponse.status()).toBe(204)
      notificationCleanup.complete()

      await expect(page.getByText('Notification deleted', { exact: true })).toBeVisible()
      await expect(notification).toHaveCount(0)
      expect(apiServerErrors).toEqual([])
    } catch (error) {
      primaryError = error
    }

    const cleanupFailures = await cleanup.run()
    const failures = [...cleanupFailures]
    if (primaryError !== undefined) {
      failures.unshift(
        primaryError instanceof Error ? primaryError : new Error(String(primaryError)),
      )
    }
    throwRegressionFailures('Notification regression and cleanup failed.', failures)
  })

  test('creates, edits, emails, terminalizes, and cleans up provincial records', async () => {
    test.setTimeout(E2E_TIMEOUT_MS + 180_000)
    test.skip(
      !isSharedTestRegressionBaseUrl(E2E_BASE_URL),
      'Persistent provincial CRUD regression runs only against shared TEST.',
    )

    const page = await authenticatedIdirPage()
    const cleanup = new RegressionCleanupStack()
    const packageNumber = uniqueRegressionPackageNumber()
    const marker = `LEXIS E2E ${packageNumber}`
    const lifecycleMarker = `${marker} lifecycle`
    const offerMarker = `${marker} offer`
    let primaryError: unknown

    try {
      const capabilities = await fetchSessionCapabilities(page)
      expect(capabilities.authenticated).toBe(true)
      expect(
        hasAdminRole(asStringArray(capabilities.roles)),
        'Synthetic CRUD requires an IDIR administrator',
      ).toBe(true)
      const schedule = await test.step('load authoritative TEST prerequisites', async () => ({
        offer: await currentOfferSchedule(page),
        shipping: await shippingFixture(page),
      }))

      const submission =
        await test.step('resolve references and validate a fresh XML submission', () =>
          resolveRegressionSubmission(page, packageNumber))
      expect(submission.validation.status).toBe('validated')
      expect(submission.validation.packageNumber).toBe(packageNumber)
      expect(submission.validation.scaleRows).toBe(3)
      expect(asStringArray(submission.validation.errors)).toEqual([])

      await test.step('refuse submission files that fail the parse checks', async () => {
        for (const variant of regressionSubmissionVariants(submission.xml)) {
          expectApplicationSubmissionRefusal(
            await readJsonResponseWithStatuses<ApplicationSubmissionResponse>(
              await postWithCsrf(page, '/api/lexis/application-submissions/validation', {
                multipart: regressionSubmissionFile(packageNumber, variant.xml),
              }),
              [422],
            ),
            variant,
          )
        }
      })

      const submissionResult = await test.step('import the lifecycle application', async () =>
        readJsonResponse<ApplicationSubmissionResponse>(
          await postWithCsrf(page, '/api/lexis/application-submissions', {
            multipart: regressionSubmissionFile(packageNumber, submission.xml),
          }),
        ))
      const lifecycleApplicationNumber = Number(submissionResult.applicationNumber)
      expect(Number.isSafeInteger(lifecycleApplicationNumber)).toBe(true)
      expect(lifecycleApplicationNumber).toBeGreaterThan(0)

      // Register cleanup as soon as the created ID is usable, before other assertions can fail.
      cleanup.defer('delete lifecycle application package and scales', () =>
        cleanupRegressionPackage(page, lifecycleApplicationNumber, packageNumber),
      )
      const lifecycleRejectCleanup = cleanup.defer('reject lifecycle application', () =>
        rejectRegressionApplication(page, lifecycleApplicationNumber, `${marker} cleanup`),
      )
      expect(submissionResult.status).toBe('accepted')
      expect(submissionResult.packageNumber).toBe(packageNumber)
      expect(submissionResult.scaleRows).toBe(3)
      expect(asStringArray(submissionResult.errors)).toEqual([])
      expect(submissionResult.applicationNumber).toEqual(expect.any(Number))

      await test.step('find the imported application by uppercase and lowercase package number', () =>
        expectLowercasePackageSearch(page, packageNumber, {
          pagePath: '/provincial/application',
          heading: /^Application search$/,
          searchPath: '/api/lexis/applications/search',
          numberField: 'application',
          recordNumber: String(lifecycleApplicationNumber),
        }))

      await test.step('reject an EICAR application document named as PDF', async () => {
        expectApplicationDocumentVirusScanRejection(
          await postRegressionApplicationDocumentFile(
            page,
            lifecycleApplicationNumber,
            infectedApplicationDocumentPdf(),
          ),
        )
      })

      await test.step('accept a PNG with trailing data and UTF-16 text without changing the application version', async () => {
        const versionBeforeUploads = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/applications/${lifecycleApplicationNumber}`,
        )
        const uploads = acceptedApplicationDocuments(formatBusinessIsoDate())
        const uploadCleanups = uploads.map((upload) =>
          cleanup.defer('delete uploaded application document', () =>
            removeRegressionApplicationDocuments(page, lifecycleApplicationNumber, upload.name),
          ),
        )
        for (const upload of uploads) {
          const uploaded = await readJsonResponse<LexisUploadResponse>(
            await postWithCsrf(page, '/api/lexis/fileApplicationUpload', {
              multipart: {
                applicationNumber: String(lifecycleApplicationNumber),
                fileDescription: 'E2E attachment acceptance regression',
                file: upload,
              },
            }),
          )
          expect(uploaded.uploadType).toBe('application')
          expect(uploaded.fileName).toBe(upload.name)
          expect(uploaded.status).toBe('accepted')
        }

        const uploadedNames = (
          await listRegressionApplicationDocuments(page, lifecycleApplicationNumber)
        ).map((document) => document.name)
        for (const upload of uploads) {
          expect(uploadedNames).toContain(upload.name)
        }
        // Documents are not part of the record an open page saves against.
        const versionAfterUploads = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/applications/${lifecycleApplicationNumber}`,
        )
        expect(versionAfterUploads.version).toBe(versionBeforeUploads.version)

        for (const [index, upload] of uploads.entries()) {
          await removeRegressionApplicationDocuments(page, lifecycleApplicationNumber, upload.name)
          uploadCleanups[index].complete()
        }
        const remainingNames = (
          await listRegressionApplicationDocuments(page, lifecycleApplicationNumber)
        ).map((document) => document.name)
        for (const upload of uploads) {
          expect(remainingNames).not.toContain(upload.name)
        }
      })

      await expectAccessiblePage(
        page,
        `/provincial/application/${lifecycleApplicationNumber}`,
        new RegExp(`application ${lifecycleApplicationNumber}`, 'i'),
      )
      const lifecycleTemplate = await fetchApplicationSummary(page, lifecycleApplicationNumber)

      const createdApplication = await test.step('create the offer application', async () =>
        readJsonResponse<ApplicationPersistenceResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/application-details/application', {
            form: createApplicationForm(
              lifecycleTemplate,
              schedule.offer.scheduleId,
              offerMarker,
              submission.endUseCode,
            ),
          }),
        ))
      const offerApplicationNumber = Number(createdApplication.applicationNumber)
      expect(Number.isSafeInteger(offerApplicationNumber)).toBe(true)
      expect(offerApplicationNumber).toBeGreaterThan(0)
      const offerApplicationCleanup = cleanup.defer('reject offer application', () =>
        rejectRegressionApplication(page, offerApplicationNumber, `${marker} cleanup`),
      )
      expect(createdApplication.valid).toBe(true)
      expect(asStringArray(createdApplication.errors)).toEqual([])

      const initialOfferApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${offerApplicationNumber}`,
      )
      expect(initialOfferApplication.payload.applicationStatusCode).toBe('NEW')
      expect(initialOfferApplication.payload.canCreateOffers).toBe(true)
      const offerApplicationSummary = await fetchApplicationSummary(page, offerApplicationNumber)
      const offerApplicationUpdate = applicationSummaryForm(
        offerApplicationSummary,
        schedule.offer.scheduleId,
        `${offerMarker} edited`,
        submission.endUseCode,
      )
      const updatedApplication = await readJsonResponse<ApplicationPersistenceResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/application-details/application-summary', {
          headers: versionHeaders(initialOfferApplication.version),
          form: offerApplicationUpdate,
        }),
      )
      expect(updatedApplication.valid).toBe(true)
      expect(asStringArray(updatedApplication.errors)).toEqual([])

      const staleApplicationUpdate = await readJsonResponseWithStatuses<Record<string, unknown>>(
        await postWithCsrf(page, '/api/lexis/rpc/application-details/application-summary', {
          headers: versionHeaders(initialOfferApplication.version),
          form: offerApplicationUpdate,
        }),
        [409],
      )
      expectStaleRecordResponse(
        staleApplicationUpdate,
        'application',
        String(offerApplicationNumber),
      )

      const persistedOfferApplication = await fetchApplicationSummary(page, offerApplicationNumber)
      expect(persistedOfferApplication.productLocation).toBe(`${offerMarker} edited`)

      const applicationBeforeOffer = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${offerApplicationNumber}`,
      )
      const createdOffer = await test.step('create the purchase offer', async () =>
        readJsonResponse<OfferPersistenceResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/offer-details/offer', {
            headers: versionHeaders(applicationBeforeOffer.version),
            form: {
              applicationNumber: String(offerApplicationNumber),
              packageNumber: '',
              companyName: 'LEXIS E2E REGRESSION',
              contactName: offerMarker,
              offeringClientNumber: submission.ownerClientNumber,
              clientNumber: submission.ownerClientNumber,
              offerVolume: '1.24',
              purchaseOfferAmount: '100',
              teacReviewDate: '',
              fairOfferIndicator: 'N',
              validOfferIndicator: 'Y',
              approvalIndicator: 'N',
              pickupLocation: offerMarker,
              offerCondition: offerMarker,
              offerRemark: offerMarker,
            },
          }),
        ))
      const offerNumber = Number(createdOffer.exportPurchaseOfferNumber)
      expect(Number.isSafeInteger(offerNumber)).toBe(true)
      expect(offerNumber).toBeGreaterThan(0)
      const offerCleanup = cleanup.defer('withdraw purchase offer', () =>
        withdrawRegressionOffer(page, offerNumber, marker),
      )
      expect(createdOffer.success).toBe(true)
      expect(createdOffer.sendEmail).toBe(true)
      expect(createdOffer.message).toBe(expectedOfferMessage(createdOffer, offerSavedMessage))
      expect(asStringArray(createdOffer.errors)).toEqual([])

      await expectAccessiblePage(
        page,
        `/provincial/offers/${offerNumber}`,
        new RegExp(`offer ${offerNumber}`, 'i'),
      )
      const currentOffer = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/purchase-offers/${offerNumber}`,
      )
      expect(Number(currentOffer.payload.offerVolume)).toBe(1.2)
      const offerUpdate = offerUpdateForm(offerNumber, {
        offerRemark: `${offerMarker} edited`,
      })
      const editedOffer = await readJsonResponse<OfferPersistenceResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/offer-details/offer/update', {
          headers: versionHeaders(currentOffer.version),
          form: offerUpdate,
        }),
      )
      expect(editedOffer.success).toBe(true)
      expect(editedOffer.sendEmail).toBe(false)
      expect(editedOffer.message).toBe(offerUpdatedMessage)
      expect(asStringArray(editedOffer.errors)).toEqual([])

      const staleOfferUpdate = await readJsonResponseWithStatuses<Record<string, unknown>>(
        await postWithCsrf(page, '/api/lexis/rpc/offer-details/offer/update', {
          headers: versionHeaders(currentOffer.version),
          form: offerUpdate,
        }),
        [409],
      )
      expectStaleRecordResponse(staleOfferUpdate, 'offer', String(offerNumber))

      const persistedOffer = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/purchase-offers/${offerNumber}`,
      )
      expect(Number(persistedOffer.payload.purchaseOfferAmount)).toBe(100)
      expect(persistedOffer.payload.offerRemark).toBe(`${offerMarker} edited`)

      await withdrawRegressionOffer(page, offerNumber, marker)
      offerCleanup.complete()
      const withdrawnOffer = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/purchase-offers/${offerNumber}`,
      )
      expect(String(withdrawnOffer.payload.offerWithdrawalDate ?? '')).toBe(formatBusinessIsoDate())

      await test.step('refuse a remark that is too long once saved', async () => {
        const applicationBeforeRemark = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/applications/${offerApplicationNumber}`,
        )
        // Each & is saved as five characters, so 51 of them are 255 once saved.
        const refusedRemark = await readJsonResponse<RemarkPersistenceResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/application-details/remark', {
            headers: versionHeaders(applicationBeforeRemark.version),
            form: {
              applicationNumber: String(offerApplicationNumber),
              remarkBody: '&'.repeat(51),
            },
          }),
        )
        expect(refusedRemark.status).toBe('validation_error')
        expect(refusedRemark.message).toBe('Application remarks must not exceed 254 characters.')
      })

      await test.step('explain a long remark and open the disapproval dialog without saving', async () => {
        const reviewOptions = await readJsonResponse<ApplicationReviewSearchOptionsResponse>(
          await getWithAuth(page, '/api/lexis/application-reviews/search/options'),
        )
        const reviewStatuses = asRecordArray(reviewOptions.reviewStatuses)
        const statusLabel = (code: string): string =>
          requiredString(
            optionName(reviewStatuses.find((status) => optionCode(status) === code) ?? {}),
            `Application status ${code} label`,
          )
        const rejectedLabel = statusLabel('REJ')
        const withdrawnLabel = statusLabel('WDN')

        await expectAccessiblePage(
          page,
          `/provincial/application/${offerApplicationNumber}`,
          new RegExp(`application ${offerApplicationNumber}`, 'i'),
        )
        const blockedWrites = await blockRegressionWrites(page, [
          '**/api/lexis/rpc/application-details/remark',
          '**/api/lexis/application-reviews/**',
        ])
        try {
          await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
          await page.getByRole('button', { name: 'Add remark', exact: true }).click()
          const remarkPanel = page.getByRole('complementary', {
            name: 'Add remark',
            includeHidden: true,
          })
          await remarkPanel.getByRole('textbox', { name: /Remark/ }).fill('&'.repeat(51))
          await remarkPanel.getByRole('button', { name: 'Save remark', exact: true }).click()
          await expect(
            remarkPanel.getByText(
              'Remark must not exceed 250 characters once saved. Each & counts as 5 characters, and each < or > as 4.',
              { exact: true },
            ),
          ).toBeVisible()
          await remarkPanel.getByRole('button', { name: 'Cancel', exact: true }).click()
          await page
            .getByRole('dialog', { name: 'Discard changes?', exact: true })
            .getByRole('button', { name: 'Discard changes', exact: true })
            .click()

          // Rejected and Withdrawn continue in the disapproval dialog, with its email checked.
          await page.getByRole('tab', { name: 'Review', exact: true }).click()
          const review = page.getByRole('region', { name: 'Application review', exact: true })
          const updateStatus = review.getByRole('button', { name: 'Update status', exact: true })
          await updateStatus.click()
          const statusOptions = review.getByRole('group', { name: 'Application status' })
          await expect(
            statusOptions.getByRole('radio', { name: rejectedLabel, exact: true }),
          ).toBeVisible()
          await expect(
            statusOptions.getByRole('radio', { name: withdrawnLabel, exact: true }),
          ).toBeVisible()
          await expect(
            statusOptions.getByRole('radio', { name: 'Expired', exact: true }),
          ).toHaveCount(0)
          const disapproval = page.getByRole('dialog', {
            name: `Disapprove application ${offerApplicationNumber}`,
            exact: true,
          })
          for (const [statusCode, statusName] of [
            ['REJ', rejectedLabel],
            ['WDN', withdrawnLabel],
          ] as const) {
            await review.locator(`label[for="applicationDetailReviewStatus-${statusCode}"]`).click()
            await review.locator('#applicationDetailReviewRemark').fill(regressionEmailRemark)
            await updateStatus.click()

            await expect(
              disapproval.getByRole('checkbox', { name: 'Send disapproval email', exact: true }),
            ).toBeChecked()
            await expect(
              disapproval.getByRole('combobox', { name: 'Application status', exact: true }),
            ).toHaveValue(statusName)
            await expect(disapproval.getByLabel('Remark', { exact: true })).toHaveValue(
              regressionEmailRemark,
            )
            await disapproval.getByRole('button', { name: 'Cancel', exact: true }).click()
            await expect(disapproval).toHaveCount(0)
            await expect(review.getByRole('radio', { name: statusName, exact: true })).toBeChecked()
          }
          await review.getByRole('button', { name: 'Cancel', exact: true }).click()
          await page
            .getByRole('dialog', { name: 'Discard changes?', exact: true })
            .getByRole('button', { name: 'Discard changes', exact: true })
            .click()
          expect(blockedWrites.attemptedWrites).toEqual([])
        } finally {
          await blockedWrites.release()
        }
      })

      await rejectRegressionApplication(page, offerApplicationNumber, regressionEmailRemark)
      offerApplicationCleanup.complete()
      const rejectedOfferApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${offerApplicationNumber}`,
      )
      expect(rejectedOfferApplication.payload.applicationStatusCode).toBe('REJ')

      const applicationStatusEmail =
        await test.step('queue the rejected application status email', async () =>
          readJsonResponse<EmailActionResponse>(
            await postWithCsrf(
              page,
              `/api/lexis/application-reviews/${offerApplicationNumber}/status-email`,
              {
                data: {
                  statusCode: 'REJ',
                  remark: regressionEmailRemark,
                  clientEmailAddress: regressionClientEmail,
                },
              },
            ),
          ))
      expect(applicationStatusEmail.success).toBe(true)
      expect(applicationStatusEmail.message).toBe('Application status email sent.')

      const lifecycleApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      const lifecycleApplicationUpdate = {
        ...applicationSummaryForm(
          lifecycleTemplate,
          // No list date: an exemption needs the listing date to have passed.
          '',
          `${lifecycleMarker} edited`,
          submission.endUseCode,
        ),
        // Only a summary save clears the list date; a full save keeps the stored one.
        saveSource: 'summary-items',
      }
      const updatedLifecycleApplication = await readJsonResponse<ApplicationPersistenceResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/application-details/application-summary', {
          headers: versionHeaders(lifecycleApplication.version),
          form: lifecycleApplicationUpdate,
        }),
      )
      expect(updatedLifecycleApplication.valid).toBe(true)
      expect(asStringArray(updatedLifecycleApplication.errors)).toEqual([])

      const applicationBeforeApproval = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      const approvedApplication = await readJsonResponse<ReviewStatusResponse>(
        await postWithCsrf(
          page,
          `/api/lexis/application-reviews/${lifecycleApplicationNumber}/approve`,
          { headers: versionHeaders(applicationBeforeApproval.version) },
        ),
      )
      expect(approvedApplication.valid).toBe(true)
      expect(approvedApplication.updated).toBe(true)
      expect(approvedApplication.statusCode).toBe('APP')
      lifecycleRejectCleanup.complete()

      const preview = await readJsonResponse<ExemptionPreviewResponse>(
        await getWithAuth(page, '/api/lexis/rpc/exemption-details/create-preview', {
          params: { applicationNumbers: String(lifecycleApplicationNumber) },
        }),
      )
      expect(asStringArray(preview.errors)).toEqual([])
      expect(preview.valid).toBe(true)
      expect(preview.exemptionTypeCode).toBe('M')
      expect(preview.exemptionStatusCode).toBe('NEW')
      expect(Number(preview.approvedVolume)).toBeGreaterThan(0)
      expect(requiredString(preview.expiryDate, 'Exemption preview expiry date')).toMatch(
        isoDatePattern,
      )

      const applicationBeforeExemption = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      const orgUnitNumber = requiredString(
        lifecycleTemplate.orgUnitNumber,
        'Lifecycle application organization',
      )
      const createdExemption = await readJsonResponse<ExemptionPersistenceResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/exemption-details/exemption', {
          headers: versionHeaders(applicationBeforeExemption.version),
          form: {
            applicationNumber: String(lifecycleApplicationNumber),
            applications: String(lifecycleApplicationNumber),
            exemptionNumber: '',
            exemptionTypeCode: 'M',
            exemptionStatusCode: 'NEW',
            approvalDate: '',
            // A NEW ministerial exemption can be saved without dates. Reopening it must also work.
            expiryDate: '',
            approvedVolume: requiredString(preview.approvedVolume, 'Exemption approved volume'),
            region: orgUnitNumber,
            otherConditions: lifecycleMarker,
          },
        }),
      )
      const exemptionNumber = requiredString(
        createdExemption.exemptionNumber,
        'Created exemption number',
      )
      const exemptionCleanup = cleanup.defer('cancel ministerial exemption', () =>
        cancelRegressionExemption(page, exemptionNumber, orgUnitNumber),
      )
      expect(createdExemption.success).toBe(true)
      expect(asStringArray(createdExemption.errors)).toEqual([])

      await test.step('reopen a cancelled exemption without inventing missing dates', async () => {
        await cancelRegressionExemption(page, exemptionNumber, orgUnitNumber)
        const cancelled = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
        )
        expect(cancelled.payload.exemptionStatusCode).toBe('CAN')
        expect(String(cancelled.payload.approvalDate ?? '')).toBe('')
        expect(String(cancelled.payload.expiryDate ?? '')).toBe('')

        await expectAccessiblePage(
          page,
          `/provincial/exemption/${encodeURIComponent(exemptionNumber)}`,
          new RegExp(`exemption ${exemptionNumber}`, 'i'),
        )
        await page.getByRole('tab', { name: 'Exemption details', exact: true }).click()
        await page.getByRole('button', { name: 'Edit exemption details', exact: true }).click()
        const summaryPanel = page.getByRole('tabpanel', { name: 'Exemption details' })
        // A cancelled Ministerial exemption shows its missing approval date as read-only text.
        await expect(summaryPanel.getByLabel('Approval date', { exact: true })).toHaveCount(0)
        await expect(recordFieldValue(summaryPanel, 'Approval date')).toHaveText('Not approved')
        for (const label of ['Expiry date', 'Approval volume (m³)', 'Conditions']) {
          await expect(summaryPanel.getByLabel(label, { exact: true })).toBeDisabled()
        }
        await expect(page.getByLabel('Expiry date', { exact: true })).toHaveValue('')
        const status = page.getByRole('combobox', { name: 'Status', exact: true })
        await status.click()
        await page.getByRole('option', { name: 'New', exact: true }).click()
        const [response] = await Promise.all([
          page.waitForResponse(
            (response) =>
              new URL(response.url()).pathname ===
                '/api/lexis/rpc/exemption-details/exemption/update' &&
              response.request().method() === 'POST',
          ),
          page.getByRole('button', { name: 'Save changes', exact: true }).click(),
        ])
        expect(response.status()).toBe(200)
        const result = (await response.json()) as ExemptionPersistenceResponse
        expect(result.success).toBe(true)
        expect(asStringArray(result.errors)).toEqual([])
        await expect(
          page.getByRole('button', { name: 'Edit exemption details', exact: true }),
        ).toBeVisible()

        const reopened = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
        )
        expect(reopened.payload.exemptionStatusCode).toBe('NEW')
        for (const key of [
          'approvalDate',
          'expiryDate',
          'approvedVolume',
          'otherConditions',
          'exemptionTypeCode',
        ]) {
          expect(reopened.payload[key], `Reopening must preserve ${key}`).toEqual(
            cancelled.payload[key],
          )
        }
      })

      await test.step('find the linked exemption by uppercase and lowercase package number', () =>
        expectLowercasePackageSearch(page, packageNumber, {
          pagePath: '/provincial/exemption',
          heading: /^Exemption search$/,
          searchPath: '/api/lexis/exemptions/search',
          numberField: 'exemptionNumber',
          recordNumber: exemptionNumber,
        }))

      await expectAccessiblePage(
        page,
        `/provincial/exemption/${encodeURIComponent(exemptionNumber)}`,
        new RegExp(`exemption ${exemptionNumber}`, 'i'),
      )
      await test.step('show the remove application confirmation, then cancel it', async () => {
        await page.getByRole('tab', { name: 'Applications', exact: true }).click()
        const applicationRow = page
          .getByRole('region', { name: 'Associated exemption applications' })
          .getByRole('row')
          .filter({
            has: page.getByRole('link', { name: String(lifecycleApplicationNumber), exact: true }),
          })
        await applicationRow
          .getByRole('button', {
            name: `Remove application ${lifecycleApplicationNumber}`,
            exact: true,
          })
          .click()
        const removeDialog = page.getByRole('dialog', {
          name: 'Are you sure you want to remove this application?',
        })
        await expect(removeDialog).toBeVisible()
        await expect(removeDialog.locator('.lexis-confirmation-modal__description')).toHaveText(
          `Application ${lifecycleApplicationNumber} will be removed from this exemption.`,
        )
        await removeDialog.getByRole('button', { name: 'Cancel', exact: true }).click()
        await expect(removeDialog).toHaveCount(0)
        expect(
          await exemptionContainsApplication(page, exemptionNumber, lifecycleApplicationNumber),
        ).toBe(true)
      })
      const currentExemption = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
      )
      const exemptionUpdate = exemptionUpdateForm(currentExemption.payload, orgUnitNumber, {
        otherConditions: `${lifecycleMarker} edited`,
        expiryDate: requiredString(preview.expiryDate, 'Exemption expiry date'),
      })
      const editedExemption = await readJsonResponse<ExemptionPersistenceResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/exemption-details/exemption/update', {
          headers: versionHeaders(currentExemption.version),
          form: exemptionUpdate,
        }),
      )
      expect(editedExemption.success).toBe(true)
      expect(asStringArray(editedExemption.errors)).toEqual([])

      const staleExemptionUpdate = await readJsonResponseWithStatuses<Record<string, unknown>>(
        await postWithCsrf(page, '/api/lexis/rpc/exemption-details/exemption/update', {
          headers: versionHeaders(currentExemption.version),
          form: exemptionUpdate,
        }),
        [409],
      )
      expectStaleRecordResponse(staleExemptionUpdate, 'exemption', exemptionNumber.toUpperCase())

      const relinkCleanup = cleanup.defer('relink lifecycle application to exemption', () =>
        linkRegressionExemptionApplication(page, exemptionNumber, lifecycleApplicationNumber),
      )
      await unlinkRegressionExemptionApplication(page, exemptionNumber, lifecycleApplicationNumber)
      const unlinkedApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(unlinkedApplication.payload.applicationStatusCode).toBe('APP')
      await linkRegressionExemptionApplication(page, exemptionNumber, lifecycleApplicationNumber)
      relinkCleanup.complete()
      const relinkedApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(relinkedApplication.payload.applicationStatusCode).toBe('EXE')

      const exemptionBeforeApproval = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
      )
      const approvedExemption = await readJsonResponse<ExemptionApprovalResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/exemption-details/approve-exemptions', {
          headers: versionHeaders(exemptionBeforeApproval.version),
          form: { exemptionNumbers: exemptionNumber },
        }),
      )
      expect(approvedExemption.success).toBe(true)
      expect(approvedExemption.valid).toBe(true)
      expect(asStringArray(approvedExemption.errors)).toEqual([])

      const exemptionApprovalEmail =
        await test.step('queue the exemption approval email', async () =>
          readJsonResponse<EmailActionResponse>(
            await postWithCsrf(page, '/api/lexis/rpc/exemption-details/approval-emails', {
              form: { sendGrid: `${exemptionNumber}:${regressionClientEmail}` },
            }),
          ))
      expect(exemptionApprovalEmail.success).toBe(true)
      expect(exemptionApprovalEmail.message).toBe('Approval email sent.')

      const exemptionBeforePermit = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
      )
      expect(exemptionBeforePermit.payload.exemptionStatusCode).toBe('ACT')
      const createdPermit = await readJsonResponse<PermitMutationResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/permit-details/create-from-exemption', {
          headers: versionHeaders(exemptionBeforePermit.version),
          form: { exemptionNumber },
        }),
      )
      const permitNumber = Number(createdPermit.permitNumber)
      expect(Number.isSafeInteger(permitNumber)).toBe(true)
      expect(permitNumber).toBeGreaterThan(0)
      const permitCleanup = cleanup.defer('cancel provincial permit', async () => {
        // Cancelling returns only the applications on an active or completed permit to exempted,
        // so a Payment pending permit is made active first, and a permitted application removed
        // from an active permit is added back. The permit is cancelled even if these steps fail.
        try {
          const current = await readPermitVersionedJson<Record<string, unknown>>(page, permitNumber)
          const status = String(current.payload.permitStatusCode ?? '').toUpperCase()
          const onPermit = await permitContainsApplication(
            page,
            permitNumber,
            lifecycleApplicationNumber,
          )
          if (status === 'PPD' && onPermit) {
            await reactivateRegressionPermit(page, permitNumber, lifecycleMarker, schedule.shipping)
          } else if (status === 'ACT' && !onPermit) {
            const application = await readVersionedJson<Record<string, unknown>>(
              page,
              `/api/lexis/applications/${lifecycleApplicationNumber}`,
            )
            if (String(application.payload.applicationStatusCode ?? '').toUpperCase() === 'PMT') {
              await attachRegressionPermitApplication(
                page,
                permitNumber,
                lifecycleApplicationNumber,
              )
            }
          }
        } finally {
          await cancelRegressionPermit(page, permitNumber, lifecycleMarker, schedule.shipping)
        }
      })
      expect(createdPermit.success).toBe(true)
      expect(createdPermit.permitStatus).toBe('ACT')
      expect(asStringArray(createdPermit.errors)).toEqual([])

      await expectAccessiblePage(
        page,
        `/provincial/permit/${permitNumber}`,
        new RegExp(`permit ${permitNumber}`, 'i'),
      )
      const currentPermit = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      const permitUpdate = permitMutationForm(
        currentPermit.payload,
        packageNumber.slice(0, 24),
        schedule.shipping,
        'ACT',
      )
      const updatedPermit = await readJsonResponse<PermitMutationResponse>(
        await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
          headers: versionHeaders(currentPermit.version),
          form: permitUpdate,
        }),
      )
      expect(
        updatedPermit.success,
        permitMutationFailure(
          updatedPermit,
          `Permit ${permitNumber} update returned success=false.`,
        ),
      ).toBe(true)
      expect(updatedPermit.permitStatus).toBe('ACT')
      expect(asStringArray(updatedPermit.errors)).toEqual([])

      const stalePermitUpdate = await readJsonResponseWithStatuses<Record<string, unknown>>(
        await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
          headers: versionHeaders(currentPermit.version),
          form: permitUpdate,
        }),
        [409],
      )
      expectStaleRecordResponse(stalePermitUpdate, 'permit', String(permitNumber))

      // Ministerial permits start empty; packages are added explicitly after creation.
      expect(await permitContainsApplication(page, permitNumber, lifecycleApplicationNumber)).toBe(
        false,
      )
      const applicationBeforeAttach = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(applicationBeforeAttach.payload.applicationStatusCode).toBe('EXE')

      await attachRegressionPermitApplication(page, permitNumber, lifecycleApplicationNumber)
      expect(await permitContainsApplication(page, permitNumber, lifecycleApplicationNumber)).toBe(
        true,
      )
      const permittedApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(permittedApplication.payload.applicationStatusCode).toBe('PMT')

      await test.step('refuse to remove a permitted application from its exemption', async () => {
        const relinkPermittedCleanup = cleanup.defer(
          'relink permitted lifecycle application to exemption',
          () =>
            linkRegressionExemptionApplication(page, exemptionNumber, lifecycleApplicationNumber),
        )
        const exemptionBeforeRemoval = await readVersionedJson<Record<string, unknown>>(
          page,
          `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
        )
        const refusedRemoval = await readJsonResponse<RelationshipMutationResponse>(
          await deleteWithCsrf(page, '/api/lexis/rpc/exemption-details/application', {
            headers: versionHeaders(exemptionBeforeRemoval.version),
            params: {
              applicationNumber: String(lifecycleApplicationNumber),
              exemptionNumber,
            },
          }),
        )
        expect(refusedRemoval.success).toBe(false)
        expect(asStringArray(refusedRemoval.errors)).toEqual([
          'Application cannot be removed from the exemption while it is linked to a permit.',
        ])
        expect(
          await exemptionContainsApplication(page, exemptionNumber, lifecycleApplicationNumber),
        ).toBe(true)
        relinkPermittedCleanup.complete()
      })

      await test.step('show the permit package on the Scale tab', async () => {
        await expectAccessiblePage(
          page,
          `/provincial/permit/${permitNumber}`,
          new RegExp(`permit ${permitNumber}`, 'i'),
        )
        await expect(page.getByRole('tab', { name: 'Items', exact: true })).toHaveCount(0)
        await page.getByRole('tab', { name: 'Package and scale', exact: true }).click()
        const scalePanel = page.getByRole('tabpanel', { name: 'Package and scale', exact: true })
        await expect(scalePanel.locator('.permit-package-selector dd')).toHaveText(packageNumber)
        await expect(
          scalePanel.getByRole('region', { name: 'Scale rows', exact: true }),
        ).toBeVisible()
      })

      await test.step('find the linked permit by uppercase and lowercase package number', () =>
        expectLowercasePackageSearch(page, packageNumber, {
          pagePath: '/provincial/permit',
          heading: /^Permit search$/,
          searchPath: '/api/lexis/permits/search',
          numberField: 'permitNumber',
          recordNumber: String(permitNumber),
        }))

      const permitBeforeCompletion = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      const completedPermit = await test.step('complete the permit for approval email', async () =>
        readJsonResponse<PermitMutationResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
            headers: versionHeaders(permitBeforeCompletion.version),
            form: permitMutationForm(
              permitBeforeCompletion.payload,
              regressionEmailRemark,
              schedule.shipping,
              'COM',
            ),
          }),
        ))
      expect(
        completedPermit.success,
        permitMutationFailure(
          completedPermit,
          `Permit ${permitNumber} completion returned success=false.`,
        ),
      ).toBe(true)
      expect(['COM', 'PPD']).toContain(completedPermit.permitStatus)
      expect(asStringArray(completedPermit.errors)).toEqual([])

      const completedPermitDetail = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      await test.step('list the permit issue date in ISO format on the exemption', async () => {
        const exemptionPermits = asRecordArray(
          await readJsonResponse<unknown>(
            await getWithAuth(page, '/api/lexis/rpc/exemption-details/permits', {
              params: { exemptionNumber },
            }),
          ),
        )
        const listedIssueDate = requiredString(
          exemptionPermits.find((permit) => Number(permit.permitNumber) === permitNumber)
            ?.permitIssueDate,
          'Listed permit issue date',
        )
        expect(listedIssueDate).toMatch(isoDatePattern)
        expect(listedIssueDate).toBe(String(completedPermitDetail.payload.issueDate ?? ''))
      })

      await test.step('refuse invoice-related changes to an invoiced permit', async () => {
        const refusedChange = await readJsonResponse<PermitMutationResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
            headers: versionHeaders(completedPermitDetail.version),
            form: {
              ...permitMutationForm(
                completedPermitDetail.payload,
                lifecycleMarker,
                schedule.shipping,
              ),
              permitExpiryDate: uniqueRegressionFutureDate(),
            },
          }),
        )
        expect(refusedChange.success).toBe(false)
        expect(asStringArray(refusedChange.errors)).toEqual([
          'Invoice-related permit details cannot be changed after permit invoicing. Restore their saved values, or save the permit as Active first.',
        ])
        const afterRefusedChange = await readPermitVersionedJson<Record<string, unknown>>(
          page,
          permitNumber,
        )
        for (const key of ['expiryDate', 'permitStatusCode', 'permitVolume', 'numberOfPieces']) {
          expect(afterRefusedChange.payload[key], `A refused change must keep ${key}`).toEqual(
            completedPermitDetail.payload[key],
          )
        }
      })

      if (completedPermit.permitStatus === 'COM') {
        // The scales of a Payment pending permit can still be deleted, so this runs only when
        // the permit is Completed.
        await test.step('keep the scales of a completed permit', async () => {
          const scalesOfPackage = async () =>
            readJsonResponse<PackageScaleResponse[]>(
              await getWithAuth(page, '/api/lexis/rpc/application-details/package-scales', {
                params: { packageNumber },
              }),
            )
          const scalesBeforeDelete = await scalesOfPackage()
          const [firstScale] = scalesBeforeDelete
          const application = await readVersionedJson<Record<string, unknown>>(
            page,
            `/api/lexis/applications/${lifecycleApplicationNumber}`,
          )
          const refusedDelete = await deleteWithCsrf(
            page,
            '/api/lexis/rpc/application-details/scale',
            {
              headers: versionHeaders(application.version),
              params: {
                scaleId: requiredString(
                  firstScale?.id ?? firstScale?.scaleId ?? firstScale?.scaleDetailId,
                  'Lifecycle scale ID',
                ),
                applicationNumber: String(lifecycleApplicationNumber),
              },
            },
          )
          // The edit policy refuses the request. One that gets past it is refused with
          // success false.
          if (refusedDelete.status() !== 403) {
            expect((await readJsonResponse<DeleteResponse>(refusedDelete)).success).toBe(false)
          }
          expect(await scalesOfPackage()).toHaveLength(scalesBeforeDelete.length)
        })
      }

      const permitBeforeApprovalEmail = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      const permitApprovalEmail = await test.step('queue the permit approval email', async () =>
        readJsonResponse<EmailActionResponse>(
          await postWithCsrf(page, '/api/lexis/rpc/permit-details/approval-email', {
            headers: versionHeaders(permitBeforeApprovalEmail.version),
            form: {
              permitNumber: String(permitNumber),
              clientEmailAddress: regressionClientEmail,
            },
          }),
        ))
      expect({
        success: permitApprovalEmail.success,
        message: permitApprovalEmail.message,
      }).toEqual(
        completedPermit.permitStatus === 'COM'
          ? { success: true, message: 'Permit approval email sent.' }
          : {
              success: false,
              message: 'Permit approval email is only available for completed permits.',
            },
      )

      if (completedPermit.permitStatus === 'PPD') {
        await test.step('keep a Payment pending permit pending when only its receipt is saved', async () => {
          const pendingPermit = await readPermitVersionedJson<Record<string, unknown>>(
            page,
            permitNumber,
          )
          const receiptSave = await readJsonResponse<PermitMutationResponse>(
            await postWithCsrf(page, '/api/lexis/rpc/permit-details/update-permit', {
              headers: versionHeaders(pendingPermit.version),
              form: {
                ...permitMutationForm(
                  pendingPermit.payload,
                  lifecycleMarker,
                  schedule.shipping,
                  'PPD',
                ),
                permitReceiptNo: packageNumber,
              },
            }),
          )
          expect(
            receiptSave.success,
            permitMutationFailure(
              receiptSave,
              `Permit ${permitNumber} receipt save returned success=false.`,
            ),
          ).toBe(true)
          expect(receiptSave.permitStatus).toBe('PPD')
          expect(asStringArray(receiptSave.errors)).toEqual([])
          const receiptPermit = await readPermitVersionedJson<Record<string, unknown>>(
            page,
            permitNumber,
          )
          expect(receiptPermit.payload.receiptNumber).toBe(packageNumber)
          expect(receiptPermit.payload.permitStatusCode).toBe('PPD')
        })
      }

      await reactivateRegressionPermit(page, permitNumber, lifecycleMarker, schedule.shipping)
      const reactivatedPermit = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      expect(reactivatedPermit.payload.permitStatusCode).toBe('ACT')

      await detachRegressionPermitApplication(page, permitNumber, lifecycleApplicationNumber)
      expect(await permitContainsApplication(page, permitNumber, lifecycleApplicationNumber)).toBe(
        false,
      )
      const detachedApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      // Removing an application from a permit leaves its status as it was.
      expect(detachedApplication.payload.applicationStatusCode).toBe('PMT')

      await attachRegressionPermitApplication(page, permitNumber, lifecycleApplicationNumber)
      expect(await permitContainsApplication(page, permitNumber, lifecycleApplicationNumber)).toBe(
        true,
      )
      const reattachedApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(reattachedApplication.payload.applicationStatusCode).toBe('PMT')

      // Cancelling an active permit returns the applications on it to exempted.
      await cancelRegressionPermit(page, permitNumber, lifecycleMarker, schedule.shipping)
      permitCleanup.complete()
      const cancelledPermit = await readPermitVersionedJson<Record<string, unknown>>(
        page,
        permitNumber,
      )
      expect(cancelledPermit.payload.permitStatusCode).toBe('CAN')
      const cancelledPermitApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(cancelledPermitApplication.payload.applicationStatusCode).toBe('EXE')

      await cancelRegressionExemption(page, exemptionNumber, orgUnitNumber)
      exemptionCleanup.complete()
      const cancelledExemption = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/exemptions/${encodeURIComponent(exemptionNumber)}`,
      )
      expect(cancelledExemption.payload.exemptionStatusCode).toBe('CAN')
      const terminalApplication = await readVersionedJson<Record<string, unknown>>(
        page,
        `/api/lexis/applications/${lifecycleApplicationNumber}`,
      )
      expect(terminalApplication.payload.applicationStatusCode).toBe('APP')
    } catch (error) {
      primaryError = error
    }

    const cleanupFailures = await cleanup.run()
    const failures = [...cleanupFailures]
    if (primaryError !== undefined) {
      failures.unshift(
        primaryError instanceof Error ? primaryError : new Error(String(primaryError)),
      )
    }
    throwRegressionFailures('Provincial CRUD regression and cleanup failed.', failures)
  })

  // Logout mutates auth and session storage, so these checks must not reuse the suite's page.
  test('returns an expired IDIR admin session to the login shell', async ({ page }) => {
    await redirectExternalLogoutToLoginShell(page)
    await loginWithIdir(page)

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)
    await expectLogoutRoundTrip(page, 'Expired IDIR admin session', () =>
      page.evaluate((eventName) => {
        window.dispatchEvent(
          new CustomEvent(eventName, {
            detail: { reason: 'idle-timeout' },
          }),
        )
      }, sessionExpiredEventName),
    )
    await expect(page.getByText("You've been logged out", { exact: true })).toBeVisible()
  })

  test('signs out to the login shell without an expired-session warning', async ({ page }) => {
    await redirectExternalLogoutToLoginShell(page)
    await loginWithIdir(page)

    await expectAccessiblePage(page, '/provincial/review', /^Application review$/)
    const profileButton = page.locator('button[aria-controls="profile-panel"]')
    if ((await profileButton.getAttribute('aria-expanded')) !== 'true') {
      await profileButton.click()
    }
    const openProfilePanel = page.locator('#profile-panel.is-open')
    await expect(openProfilePanel).toBeVisible()
    const logOutButton = openProfilePanel.getByRole('button', { name: 'Log out' })
    await expect(logOutButton).toBeVisible()
    await expectLogoutRoundTrip(page, 'Logout', () => logOutButton.click())
    await expect(page.getByText("You've been logged out", { exact: true })).toHaveCount(0)
  })
})
