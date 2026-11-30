import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router-dom'
import { beforeEach, describe, expect, it, onTestFinished, vi } from 'vitest'
import { useAuth } from '@/context/auth/useAuth'
import type { ProvincialExemptionDetail } from '@/interfaces/LexisDetails'
import ProvincialBlanketOicPermitCreatePage from '@/pages/ProvincialBlanketOicPermitCreate'
import ProvincialExemptionDetailsPage from '@/pages/ProvincialExemptionDetails'
import { readDetailReturnTo, readDetailReturnTrail } from '@/pages/shared/detail-navigation'
import { fetchProvincialExemptionDetail } from '@/service/lexis-detail-service'
import apiService from '@/service/api-service'
import {
  fetchApplicationClientData,
  fetchApplicationClientLocations,
} from '@/service/application-client-lookup-service'
import {
  fetchExemptionApplications,
  fetchExemptionEditContext,
  fetchExemptionPermits,
  updateExemption,
} from '@/service/provincial-exemption-detail-service'
import {
  addPermitDetail,
  createPermitFromExemption,
} from '@/service/provincial-permit-documents-invoices-service'
import { fetchProvincialExemptionOptions } from '@/service/search-options-service'
import { fetchShippingReferenceOptions } from '@/service/shipping-reference-service'
import { ReportRequestError, runReport } from '@/service/report-service'
import { createTestAuthContext, createTestCapabilities } from '@/test-utils/auth'
import { withinRegions, type RecordOrgUnits } from '@/context/auth/region-utils'

vi.mock('@/context/auth/useAuth', () => ({
  useAuth: vi.fn(),
}))

vi.mock('@/service/lexis-detail-service', () => ({
  fetchProvincialExemptionDetail: vi.fn(),
}))

vi.mock('@/service/application-client-lookup-service', () => ({
  fetchApplicationClientData: vi.fn().mockResolvedValue(null),
  fetchApplicationClientLocations: vi.fn().mockResolvedValue([]),
  fetchExemptionClientData: vi.fn().mockResolvedValue(null),
  fetchExemptionClientLocations: vi.fn().mockResolvedValue([]),
}))

vi.mock('@/service/provincial-exemption-documents-service', () => ({
  fetchExemptionDocuments: vi.fn().mockResolvedValue({ rows: [], source: 'api' }),
  openExemptionDocument: vi.fn(),
  removeExemptionDocument: vi.fn(),
}))

vi.mock('@/service/search-options-service', () => ({
  fetchProvincialExemptionOptions: vi.fn().mockResolvedValue({
    exemptionTypes: [
      { value: 'M', label: 'Ministerial' },
      { value: 'O', label: 'Order in Council' },
    ],
    exemptionStatuses: [{ value: 'ACT', label: 'Active' }],
    regions: [],
  }),
}))

vi.mock('@/service/provincial-exemption-detail-service', () => ({
  addApplicationToExemption: vi.fn(),
  approveExemptions: vi.fn(),
  fetchExemptionApplications: vi.fn(),
  fetchExemptionEditContext: vi.fn(),
  fetchExemptionPermits: vi.fn(),
  removeApplicationFromExemption: vi.fn(),
  sendExemptionApprovalEmails: vi.fn(),
  updateExemption: vi.fn(),
}))

vi.mock('@/service/provincial-permit-documents-invoices-service', () => ({
  addPermitDetail: vi.fn(),
  createPermitFromExemption: vi.fn(),
}))

vi.mock('@/service/shipping-reference-service', () => ({
  fetchShippingReferenceOptions: vi.fn().mockResolvedValue({
    countries: [{ code: 'US', name: 'United States Of America' }],
    transportTypes: [{ code: 'B', name: 'Barge' }],
    ports: [{ code: 'CB', name: 'Cowichan Bay' }],
  }),
  formatShippingReferenceOption: (option: { code: string; name: string }) =>
    `${option.name} (${option.code})`,
}))

vi.mock('@/service/report-service', () => ({
  ReportRequestError: class ReportRequestError extends Error {},
  runReport: vi.fn(),
}))

vi.mock('@/components/ForestClientComboBox', () => ({
  default: ({
    id,
    labelText,
    value,
    onChange,
    onBlur,
    disabled,
    invalid,
    invalidText,
    counterpartyClientNumber,
  }: {
    id: string
    labelText: string
    value: string
    onChange: (value: string) => void
    onBlur?: () => void
    disabled?: boolean
    invalid?: boolean
    invalidText?: string
    counterpartyClientNumber?: string
  }) => (
    <div>
      <label htmlFor={id}>{labelText}</label>
      <input
        id={id}
        value={value}
        disabled={disabled}
        aria-invalid={invalid || undefined}
        data-counterparty-client-number={counterpartyClientNumber ?? ''}
        onBlur={onBlur}
        onChange={(event) => onChange(event.target.value)}
      />
      {invalid && invalidText ? <div>{invalidText}</div> : null}
    </div>
  ),
}))

const activeMinisterialExemption: ProvincialExemptionDetail = {
  exemptionNumber: 'EX-205',
  exemptionTypeCode: 'M',
  exemptionTypeDescription: 'Ministerial',
  exemptionStatusCode: 'ACT',
  exemptionStatusDescription: 'Active',
  ownerClientNumber: '00012345',
  agentClientNumber: '00067890',
  applicationNumber: 1000456,
  applicationStatus: 'EXE',
  approvalDate: '2026-02-01',
  expiryDate: '2026-12-31',
  approvedVolume: 500,
  usedVolume: 0,
  remainingVolume: 500,
  otherConditions: null,
  blanketOic: false,
  permitNumbers: [],
  remarks: [],
}

const activeBlanketOicExemption: ProvincialExemptionDetail = {
  ...activeMinisterialExemption,
  exemptionNumber: 'TEST13E2',
  exemptionTypeCode: 'B',
  exemptionTypeDescription: 'Blanket OIC',
  ownerClientNumber: null,
  agentClientNumber: null,
  applicationNumber: null,
  applicationStatus: null,
  expiryDate: '2099-12-31',
  approvedVolume: 9_999_999.9,
  remainingVolume: 9_999_999.9,
  blanketOic: true,
}

const activeOicExemption: ProvincialExemptionDetail = {
  ...activeMinisterialExemption,
  exemptionNumber: 'OIC-205',
  exemptionTypeCode: 'O',
  exemptionTypeDescription: 'Order in Council',
  ownerClientNumber: null,
  agentClientNumber: null,
}

const mockRole = (roles: string[], allowedActions = ['createPermit']) => {
  vi.mocked(useAuth).mockReturnValue(
    createTestAuthContext({
      capabilities: createTestCapabilities({ roles }),
      canPerform: vi.fn(
        (action: string) => action === '/permitDetails' || allowedActions.includes(action),
      ),
    }),
  )
}

// A Cariboo-only Application Approver: canPerform applies record regions like AuthProvider.
const mockCaribooApprover = () => {
  const cariboo = new Set(['1903'])
  vi.mocked(useAuth).mockReturnValue(
    createTestAuthContext({
      capabilities: createTestCapabilities({ roles: ['LEXIS_APPLICATION_APPROVER'] }),
      canPerform: vi.fn(
        (action: string, ...recordOrgUnits: [recordOrgUnits?: RecordOrgUnits]) =>
          action === '/permitDetails' ||
          (action === 'createPermit' &&
            (recordOrgUnits.length === 0 || withinRegions(cariboo, recordOrgUnits[0]))),
      ),
    }),
  )
}

const permitCreationRoutes = () => [
  {
    path: '/provincial/exemption/:exemptionNumber/permit/new',
    element: <ProvincialBlanketOicPermitCreatePage />,
  },
  {
    path: '/provincial/exemption/:exemptionNumber',
    element: <ProvincialExemptionDetailsPage />,
  },
  {
    path: '/provincial/permit/:permitNumber',
    element: <p>New permit destination</p>,
  },
]

const renderPage = (
  detail: ProvincialExemptionDetail,
  initialSearch = '',
  initialState?: Record<string, unknown>,
) => {
  vi.mocked(fetchProvincialExemptionDetail).mockResolvedValue(detail)
  const detailPath = `/provincial/exemption/${detail.exemptionNumber}${initialSearch}`
  const router = createMemoryRouter(permitCreationRoutes(), {
    initialEntries: [
      initialState
        ? {
            pathname: `/provincial/exemption/${detail.exemptionNumber}`,
            search: initialSearch,
            state: initialState,
          }
        : detailPath,
    ],
  })
  render(<RouterProvider router={router} />)
  return router
}

// Opens the create route itself, with no navigation state saying where the user came from.
const renderCreateRouteWithoutState = (detail: ProvincialExemptionDetail) => {
  vi.mocked(fetchProvincialExemptionDetail).mockResolvedValue(detail)
  const router = createMemoryRouter(permitCreationRoutes(), {
    initialEntries: [`/provincial/exemption/${detail.exemptionNumber}/permit/new`],
  })
  render(<RouterProvider router={router} />)
  return router
}

const openPermitsTab = async () => {
  await userEvent.click(await screen.findByRole('tab', { name: 'Permits' }))
}

const openBlanketOicCreatePage = async () => {
  await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
  const dialog = await screen.findByRole('dialog', { name: 'Apply for new permit' })
  expect(within(dialog).getByText(/^Blanket OIC Exemption .+\.$/).tagName).toBe('STRONG')
  expect(within(dialog).getByText(/The permit is created when you save it/)).toBeInTheDocument()
  expect(addPermitDetail).not.toHaveBeenCalled()
  expect(createPermitFromExemption).not.toHaveBeenCalled()
  await userEvent.click(within(dialog).getByRole('button', { name: 'Continue' }))
  return screen.findByRole('region', { name: 'Blanket OIC permit details' })
}

const configureBlanketOicCreationDependencies = () => {
  vi.mocked(fetchExemptionEditContext).mockResolvedValue({
    rateOverrideEnabled: false,
    fixedFeeRate: '',
    regionNumbers: ['1909'],
    locked: false,
    lockMessage: '',
  })
  vi.mocked(fetchProvincialExemptionOptions).mockResolvedValue({
    exemptionTypes: [{ value: 'B', label: 'Blanket OIC' }],
    exemptionStatuses: [{ value: 'ACT', label: 'Active' }],
    regions: [{ value: '1909', label: 'South Coast Natural Resource Region' }],
  })
  vi.mocked(fetchApplicationClientLocations).mockResolvedValue([
    {
      locationCode: '00',
      locationName: 'WOODLANDS SERVICES',
      selected: true,
    },
  ])
  vi.mocked(fetchApplicationClientData).mockImplementation(async (clientNumber) => ({
    clientNumber: clientNumber.padStart(8, '0'),
    companyName: 'Test Client',
    clientAcronym: '',
    address: '',
    city: '',
    province: '',
    postalCode: '',
    country: '',
    phone: '',
    fax: '',
    email: '',
    notfound: '',
  }))
  vi.mocked(fetchShippingReferenceOptions).mockResolvedValue({
    countries: [{ code: 'US', name: 'United States Of America' }],
    transportTypes: [{ code: 'B', name: 'Barge' }],
    ports: [{ code: 'CB', name: 'Cowichan Bay' }],
  })
}

const fillRequiredBlanketOicFields = async (
  requestTotals: { pieces: string; volume: string } = { pieces: '4', volume: '4' },
) => {
  if (requestTotals.pieces) {
    await userEvent.type(screen.getByLabelText('Permit request pieces'), requestTotals.pieces)
  }
  if (requestTotals.volume) {
    await userEvent.type(screen.getByLabelText('Permit request volume (m³)'), requestTotals.volume)
  }
  fireEvent.change(screen.getByLabelText('Remarks'), {
    target: { value: 'test blanket permit' },
  })
  await userEvent.click(screen.getByRole('tab', { name: 'Applicant' }))
  fireEvent.change(screen.getByLabelText('Client', { selector: '#boic-permit-owner-client' }), {
    target: { value: '00001074' },
  })
  await waitFor(() =>
    expect(
      screen.getByLabelText('Client location', { selector: '#boic-permit-owner-location' }),
    ).toHaveValue('00'),
  )
  expect(screen.getByLabelText('Client', { selector: '#boic-permit-owner-client' })).toHaveValue(
    '00001074',
  )
  await userEvent.click(screen.getByRole('tab', { name: 'Shipping' }))
  fireEvent.change(screen.getByLabelText('Purchaser'), {
    target: { value: 'test destination' },
  })
  fireEvent.change(screen.getByLabelText('Transport name'), {
    target: { value: 'test barge' },
  })
  await userEvent.type(screen.getByLabelText('Estimated shipping date'), '2099-01-01')
}

describe('permit creation from an exemption', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockRole(['LEXIS_APPLICATION_APPROVER'])
    vi.mocked(fetchExemptionApplications).mockResolvedValue({
      applications: [],
      containsUnmanu: false,
      ownerNumber: '00012345',
    })
    vi.mocked(fetchExemptionPermits).mockResolvedValue([])
    vi.mocked(fetchExemptionEditContext).mockResolvedValue({
      rateOverrideEnabled: false,
      fixedFeeRate: '',
      regionNumbers: [],
      locked: false,
      lockMessage: '',
    })
    vi.mocked(fetchProvincialExemptionOptions).mockResolvedValue({
      exemptionTypes: [
        { value: 'M', label: 'Ministerial' },
        { value: 'O', label: 'Order in Council' },
      ],
      exemptionStatuses: [{ value: 'ACT', label: 'Active' }],
      regions: [],
    })
  })

  it.each([
    'LEXIS_APPLICATION_APPROVER',
    'LEXIS_ADMIN',
    'LEXIS_PROVINCIAL_SUBMITTER',
    'LEXIS_PROVINCIAL_SUBMITTER_00012345',
  ])('shows the action for %s', async (role) => {
    mockRole([role])
    renderPage(activeMinisterialExemption)

    await openPermitsTab()
    expect(screen.getByRole('button', { name: 'Apply for new permit' })).toBeInTheDocument()
  })

  it.each([
    'LEXIS_APPLICATION_APPROVER',
    'LEXIS_ADMIN',
    'LEXIS_PROVINCIAL_SUBMITTER',
    'LEXIS_PROVINCIAL_SUBMITTER_00012345',
  ])('shows the Blanket OIC action for %s with both permit actions', async (role) => {
    mockRole([role], ['createPermit', 'savePermit'])
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    expect(screen.getByRole('button', { name: 'Apply for new permit' })).toBeInTheDocument()
  })

  it.each([
    [['1903'], true],
    [['1903', '1909'], true],
    [['1909'], false],
    [[], false],
  ])(
    'offers permit creation to a regional approver only in an exemption region they hold (%j)',
    async (regionNumbers, offered) => {
      mockCaribooApprover()
      vi.mocked(fetchExemptionEditContext).mockResolvedValue({
        rateOverrideEnabled: false,
        fixedFeeRate: '',
        regionNumbers,
        locked: false,
        lockMessage: '',
      })
      renderPage(activeMinisterialExemption)

      await openPermitsTab()
      await waitFor(() => expect(fetchExemptionEditContext).toHaveBeenCalled())
      if (offered) {
        expect(
          await screen.findByRole('button', { name: 'Apply for new permit' }),
        ).toBeInTheDocument()
      } else {
        expect(
          screen.queryByRole('button', { name: 'Apply for new permit' }),
        ).not.toBeInTheDocument()
      }
    },
  )

  it.each(['LEXIS_EXEMPTION_APPROVER', 'LEXIS_READ_ONLY'])(
    'does not expose Blanket OIC permit creation to %s even if permit actions are present',
    async (role) => {
      mockRole([role], ['createPermit', 'savePermit'])
      renderPage(activeBlanketOicExemption)

      await openPermitsTab()
      expect(screen.queryByRole('button', { name: 'Apply for new permit' })).not.toBeInTheDocument()
      expect(addPermitDetail).not.toHaveBeenCalled()
    },
  )

  it('blocks a direct create route for an ineligible Blanket OIC exemption', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const router = renderPage({ ...activeBlanketOicExemption, exemptionStatusCode: 'NEW' })

    await router.navigate('/provincial/exemption/TEST13E2/permit/new')

    expect(
      await screen.findByText(
        'A new permit can only be created for an active Blanket OIC exemption.',
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save permit' })).not.toBeInTheDocument()
    expect(addPermitDetail).not.toHaveBeenCalled()
  })

  it('keeps the current Blanket OIC permit context when an earlier route load resolves late', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    let resolveFirstDetail: (detail: ProvincialExemptionDetail) => void = () => undefined
    const firstDetail = new Promise<ProvincialExemptionDetail>((resolve) => {
      resolveFirstDetail = resolve
    })
    let resolveFirstEditContext: (
      context: Awaited<ReturnType<typeof fetchExemptionEditContext>>,
    ) => void = () => undefined
    const firstEditContext = new Promise<Awaited<ReturnType<typeof fetchExemptionEditContext>>>(
      (resolve) => {
        resolveFirstEditContext = resolve
      },
    )
    const secondBlanketOicExemption = {
      ...activeBlanketOicExemption,
      exemptionNumber: 'TEST13E3',
      expiryDate: '2098-12-31',
    }
    const unlockedEditContext = {
      rateOverrideEnabled: false,
      fixedFeeRate: '',
      regionNumbers: ['1909'],
      locked: false,
      lockMessage: '',
    }
    vi.mocked(fetchProvincialExemptionDetail).mockImplementation((exemptionNumber) =>
      exemptionNumber === activeBlanketOicExemption.exemptionNumber
        ? firstDetail
        : Promise.resolve(secondBlanketOicExemption),
    )
    vi.mocked(fetchExemptionEditContext).mockImplementation((exemptionNumber) =>
      exemptionNumber === activeBlanketOicExemption.exemptionNumber
        ? firstEditContext
        : Promise.resolve(unlockedEditContext),
    )
    const router = createMemoryRouter(
      [
        {
          path: '/provincial/exemption/:exemptionNumber/permit/new',
          element: <ProvincialBlanketOicPermitCreatePage />,
        },
      ],
      {
        initialEntries: ['/provincial/exemption/TEST13E2/permit/new'],
      },
    )
    render(<RouterProvider router={router} />)

    await waitFor(() => expect(fetchProvincialExemptionDetail).toHaveBeenCalledWith('TEST13E2'))
    await act(async () => {
      await router.navigate('/provincial/exemption/TEST13E3/permit/new')
    })

    const page = await screen.findByRole('region', { name: 'Blanket OIC permit details' })
    expect(screen.getByRole('heading', { name: 'Apply for new permit' })).toBeInTheDocument()
    expect(within(page).getByLabelText('Issued date')).toHaveValue('')
    expect(within(page).getByLabelText('Expiry date')).toHaveValue('')

    await act(async () => {
      resolveFirstDetail(activeBlanketOicExemption)
      resolveFirstEditContext(unlockedEditContext)
      await Promise.all([firstDetail, firstEditContext])
    })

    await waitFor(() => expect(within(page).getByLabelText('Issued date')).toHaveValue(''))
    expect(within(page).getByLabelText('Expiry date')).toHaveValue('')
  })

  it('shows the requested, approved, scale and balance totals for the exemption', async () => {
    vi.mocked(fetchExemptionApplications).mockResolvedValue({
      applications: [
        {
          applicationNumber: '1000456',
          requestedVolume: '307.2',
          scaleVolume: '',
          locked: false,
          jurisdiction: 'P',
          ownerClientNumber: '',
          agentClientNumber: '',
          ownerClientLocationCode: '',
          agentClientLocationCode: '',
          applicantTypeCode: '',
          ownerContactName: '',
          agentContactName: '',
          ownerCompanyName: '',
          agentCompanyName: '',
          removable: true,
          statusDescription: '',
        },
      ],
      containsUnmanu: false,
      ownerNumber: '00012345',
    })
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      {
        permitNumber: '9020934',
        permitVolume: '0.0',
        permitStatus: 'Active',
        permitIssueDate: '',
        canViewPermit: true,
      },
      {
        permitNumber: '9020933',
        permitVolume: '10.0',
        permitStatus: 'Complete',
        permitIssueDate: '2026-03-19',
        canViewPermit: true,
      },
    ])
    renderPage({
      ...activeMinisterialExemption,
      approvedVolume: 100,
      usedVolume: 50,
      remainingVolume: 50,
    })

    await openPermitsTab()

    const totals = screen.getByLabelText('Exemption permit volume totals')
    for (const [label, value] of [
      ['Requested volume (m³)', '307.2'],
      ['Approval volume (m³)', '100.0'],
      ['Sum of application scales (m³)', '50.0'],
      ['Balance remaining (m³)', '50.0'],
    ]) {
      const field = within(totals).getByText(label).closest('.record-field')
      expect(field).toBeTruthy()
      expect(within(field as HTMLElement).getByText(value)).toBeInTheDocument()
    }
    expect(within(totals).queryByText('10.0')).not.toBeInTheDocument()
    expect(screen.getByText('9020934 (Pending)')).toBeInTheDocument()
    expect(screen.getByText('9020933')).toBeInTheDocument()
  })

  it('keeps a stored second decimal in related permit volumes', async () => {
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      {
        permitNumber: '9020935',
        permitVolume: '0.05',
        permitStatus: 'Complete',
        permitIssueDate: '2026-03-19',
        canViewPermit: true,
      },
      {
        permitNumber: '9020936',
        permitVolume: '2',
        permitStatus: 'Complete',
        permitIssueDate: '2026-03-19',
        canViewPermit: true,
      },
    ])
    renderPage(activeMinisterialExemption)
    await openPermitsTab()

    const table = await screen.findByRole('region', { name: 'Related exemption permits' })
    expect(within(table).getByRole('cell', { name: '0.05' })).toBeVisible()
    expect(within(table).getByRole('cell', { name: '2.0' })).toBeVisible()
  })

  it('says permits wait for approval above the table while the exemption is New', async () => {
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      {
        permitNumber: '9020937',
        permitVolume: '0.0',
        permitStatus: 'Cancelled',
        permitIssueDate: '2026-03-19',
        canViewPermit: true,
      },
    ])
    renderPage({
      ...activeMinisterialExemption,
      exemptionStatusCode: 'NEW',
      exemptionStatusDescription: 'New',
    })
    await openPermitsTab()

    const table = await screen.findByRole('region', { name: 'Related exemption permits' })
    const note = screen.getByText('Permits can be requested once the exemption is approved.')
    expect(note.compareDocumentPosition(table) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(screen.queryByRole('heading', { name: 'No permits for this exemption' })).toBeNull()
  })

  it('says the same once when a New exemption has no permits', async () => {
    renderPage({
      ...activeMinisterialExemption,
      exemptionStatusCode: 'NEW',
      exemptionStatusDescription: 'New',
    })
    await openPermitsTab()

    expect(
      await screen.findByRole('heading', { name: 'No permits for this exemption' }),
    ).toBeInTheDocument()
    expect(
      screen.getAllByText('Permits can be requested once the exemption is approved.'),
    ).toHaveLength(1)
  })

  it('leaves out the approval line once the exemption is no longer New', async () => {
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      {
        permitNumber: '9020938',
        permitVolume: '2.0',
        permitStatus: 'Complete',
        permitIssueDate: '2026-03-19',
        canViewPermit: true,
      },
    ])
    renderPage(activeMinisterialExemption)
    await openPermitsTab()

    await screen.findByRole('region', { name: 'Related exemption permits' })
    expect(
      screen.queryByText('Permits can be requested once the exemption is approved.'),
    ).not.toBeInTheDocument()
  })

  it('renders the permit issue date in words without shifting its day', async () => {
    const actualService = await vi.importActual<{
      fetchExemptionPermits: typeof fetchExemptionPermits
    }>('@/service/provincial-exemption-detail-service')
    const get = vi.spyOn(apiService.getAxiosInstance(), 'get').mockResolvedValue({
      data: [
        {
          permitNumber: 900123,
          permitVolume: '2.0',
          permitStatus: 'Complete',
          permitIssueDate: '2026-03-10',
          canViewPermit: true,
        },
      ],
    })
    vi.mocked(fetchExemptionPermits).mockImplementation(actualService.fetchExemptionPermits)
    try {
      renderPage(activeMinisterialExemption)
      await openPermitsTab()

      const table = await screen.findByRole('region', { name: 'Related exemption permits' })
      expect(within(table).getByText('Mar 10, 2026')).toBeVisible()
      expect(within(table).queryByText('Mar 9, 2026')).not.toBeInTheDocument()
      expect(within(table).queryByText('2026-03-10')).not.toBeInTheDocument()
    } finally {
      get.mockRestore()
    }
  })

  it('confirms the shell behavior and navigates to a newly created permit', async () => {
    vi.mocked(createPermitFromExemption).mockResolvedValue({
      success: true,
      message: 'The permit was created successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '98765',
    })
    const router = renderPage(activeMinisterialExemption, '?permitFilter=987')

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))

    const dialog = screen.getByRole('dialog', { name: 'Apply for new permit' })
    expect(dialog).toHaveTextContent('A new permit will be created for Exemption EX-205.')
    expect(
      within(dialog).getByText('Exemption EX-205.', { selector: 'strong' }),
    ).toBeInTheDocument()
    expect(
      within(dialog).queryByText(
        /Eligible application scales from this exemption will be added automatically/i,
      ),
    ).not.toBeInTheDocument()
    expect(
      within(dialog).getByText(/Once created, a permit cannot be deleted\./),
    ).toBeInTheDocument()
    expect(dialog.querySelector('.permit-creation-confirmation-modal__actions')).toBeInTheDocument()
    expect(dialog.querySelector('.cds--modal-footer')).not.toBeInTheDocument()
    await userEvent.click(within(dialog).getByRole('button', { name: 'Create permit' }))

    await waitFor(() => expect(createPermitFromExemption).toHaveBeenCalledWith('EX-205'))
    await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/98765'))
    expect(router.state.location.state.permitCreated).toBe(true)
    expect(router.state.location.search).toBe('?permitFilter=987')
    expect(await screen.findByText('New permit destination')).toBeInTheDocument()
  })

  it('creates an Order in Council permit through the application-backed flow', async () => {
    vi.mocked(createPermitFromExemption).mockResolvedValue({
      success: true,
      message: 'The permit was created successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '98766',
    })
    const router = renderPage(activeOicExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))

    const dialog = screen.getByRole('dialog', { name: 'Apply for new permit' })
    expect(dialog).toHaveTextContent('A new permit will be created for Exemption OIC-205.')
    expect(
      within(dialog).getByText('Exemption OIC-205.', { selector: 'strong' }),
    ).toBeInTheDocument()
    await userEvent.click(within(dialog).getByRole('button', { name: 'Create permit' }))

    await waitFor(() => expect(createPermitFromExemption).toHaveBeenCalledWith('OIC-205'))
    await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/98766'))
    expect(router.state.location.state.permitCreated).toBe(false)
  })

  it('focuses Apply for new permit after a permit creation is cancelled', async () => {
    mockRole(['ADMIN'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    renderPage(activeBlanketOicExemption, '', {
      lexisDetailTab: 'permits',
      permitCreationCancelled: true,
    })

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Apply for new permit' })).toHaveFocus(),
    )
  })

  it.each([
    { description: 'unchanged', draft: false },
    { description: 'changed', draft: true },
  ])(
    'returns a directly opened create page to the Permits tab, with $description details',
    async ({ draft }) => {
      mockRole(['ADMIN'], ['createPermit', 'savePermit'])
      configureBlanketOicCreationDependencies()
      const router = renderCreateRouteWithoutState(activeBlanketOicExemption)

      const page = await screen.findByRole('region', { name: 'Blanket OIC permit details' })
      if (draft) await userEvent.type(within(page).getByLabelText('Permit request pieces'), '4')
      await userEvent.click(screen.getByRole('button', { name: 'Cancel' }))
      if (draft) {
        await userEvent.click(
          within(await screen.findByRole('dialog', { name: 'Discard this permit?' })).getByRole(
            'button',
            { name: 'Discard' },
          ),
        )
      }

      await waitFor(() =>
        expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2'),
      )
      expect(await screen.findByRole('tab', { name: 'Permits' })).toHaveAttribute(
        'aria-selected',
        'true',
      )
      await waitFor(() =>
        expect(screen.getByRole('button', { name: 'Apply for new permit' })).toHaveFocus(),
      )
    },
  )

  it('shows no empty Permits state until a successful empty request completes', async () => {
    mockRole(['ADMIN'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    let resolvePermits: (rows: Awaited<ReturnType<typeof fetchExemptionPermits>>) => void = () =>
      undefined
    const pendingPermits = new Promise<Awaited<ReturnType<typeof fetchExemptionPermits>>>(
      (resolve) => {
        resolvePermits = resolve
      },
    )
    vi.mocked(fetchExemptionPermits).mockReturnValueOnce(pendingPermits)
    renderPage(activeBlanketOicExemption, '', { lexisDetailTab: 'permits' })

    await waitFor(() => expect(fetchExemptionPermits).toHaveBeenCalled())
    expect(
      screen.queryByRole('heading', { name: 'No permits for this exemption' }),
    ).not.toBeInTheDocument()

    await act(async () => resolvePermits([]))

    const emptyTitle = await screen.findByRole('heading', { name: 'No permits for this exemption' })
    expect(emptyTitle.closest('.cds--tile')).toBeNull()
    expect(screen.queryByRole('heading', { name: 'Permits', level: 2 })).not.toBeInTheDocument()
  })

  it('keeps permission-filtered permits in their read-only card', async () => {
    mockRole(['ADMIN'], ['saveExemption'])
    configureBlanketOicCreationDependencies()
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      {
        permitNumber: 'HIDDEN-1',
        permitVolume: '10.0',
        permitStatus: 'Active',
        permitIssueDate: '2026-10-01',
        canViewPermit: false,
      },
    ])
    renderPage(activeBlanketOicExemption)
    await userEvent.click(await screen.findByRole('button', { name: 'Edit exemption details' }))
    await openPermitsTab()

    expect(screen.getByRole('heading', { name: 'Permits', level: 2 })).toBeInTheDocument()
    const emptyTitle = screen.getByRole('heading', { name: 'No permits available' })
    expect(emptyTitle.closest('.cds--tile')).not.toBeNull()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.queryByText(/HIDDEN-1/)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save changes' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Edit exemption details' })).not.toBeInTheDocument()
    expect(updateExemption).not.toHaveBeenCalled()
    await userEvent.click(screen.getByRole('tab', { name: 'Exemption details' }))
    expect(screen.getByRole('button', { name: 'Edit exemption details' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save changes' })).not.toBeInTheDocument()
  })

  it('keeps a failed permit request in its error card', async () => {
    mockRole(['ADMIN'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(fetchExemptionPermits).mockRejectedValueOnce(new Error('Permits unavailable'))
    renderPage(activeBlanketOicExemption)
    await openPermitsTab()

    const errorTitle = await screen.findByRole('heading', { name: 'Permits unavailable' })
    expect(errorTitle.closest('.cds--tile')).not.toBeNull()
    expect(screen.getByRole('heading', { name: 'Permits', level: 2 })).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Unable to retrieve permits associated with this exemption.',
    )
  })

  it('cancels the Blanket OIC start confirmation without opening or persisting a draft', async () => {
    mockRole(['ADMIN'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(fetchExemptionPermits).mockResolvedValue([])
    const router = renderPage(activeBlanketOicExemption)
    await openPermitsTab()
    const emptyTitle = await screen.findByRole('heading', { name: 'No permits for this exemption' })
    expect(emptyTitle.closest('.cds--tile')).toBeNull()
    expect(emptyTitle.closest('.lexis-empty-state--tab')).not.toBeNull()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    const dialog = await screen.findByRole('dialog', { name: 'Apply for new permit' })
    expect(within(dialog).getByText(/created when you save it/)).toBeInTheDocument()
    await userEvent.click(within(dialog).getByRole('button', { name: 'Cancel' }))
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2')
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Apply for new permit' })).toHaveFocus(),
    )
    expect(addPermitDetail).not.toHaveBeenCalled()
    expect(createPermitFromExemption).not.toHaveBeenCalled()
  })

  it('puts the Blanket OIC create actions on the title row, above the notice', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    const pageActions = screen.getByRole('group', { name: 'Blanket OIC permit actions' })
    expect(
      screen.getByRole('heading', { level: 1, name: 'Apply for new permit' }).closest('header'),
    ).toContainElement(pageActions)
    expect(within(pageActions).getByRole('button', { name: 'Cancel' })).toBeInTheDocument()
    expect(
      within(pageActions).getByRole('button', { name: 'Save permit' }).querySelector('svg'),
    ).not.toBeNull()
    expect(
      pageActions.compareDocumentPosition(page) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(screen.getByRole('link', { name: /Exemption TEST13E2/ })).toBeInTheDocument()
  })

  it('collects and saves the required Blanket OIC permit fields before navigating', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(addPermitDetail).mockResolvedValue({
      success: true,
      message: 'The permit was saved successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '9020948',
    })
    const router = renderPage(activeBlanketOicExemption, '?permitFilter=902')

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await waitFor(() =>
      expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new'),
    )
    expect(within(page).getByText(/permit number is assigned when you save/i)).toBeInTheDocument()
    expect(within(page).getByLabelText('Issued date')).toHaveValue('')
    expect(within(page).getByLabelText('Expiry date')).toHaveValue('')
    expect(within(page).getByRole('tab', { name: 'Permit' })).toBeInTheDocument()
    expect(within(page).getByRole('tab', { name: 'Applicant' })).toBeInTheDocument()
    expect(within(page).getByRole('tab', { name: 'Shipping' })).toBeInTheDocument()
    expect(within(page).getByRole('tab', { name: 'Package and scale' })).toBeInTheDocument()
    expect(within(page).getByRole('tab', { name: 'Documents' })).toBeInTheDocument()
    expect(within(page).getByRole('tab', { name: 'Fees' })).toBeInTheDocument()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    await waitFor(() => expect(addPermitDetail).toHaveBeenCalledOnce())
    expect(addPermitDetail).toHaveBeenCalledWith(
      expect.objectContaining({
        permitNumber: '',
        permitStatus: 'ACT',
        exemptionNumber: 'TEST13E2',
        permitIssueDate: '',
        permitExpiryDate: '',
        oicPermitTotalPieces: '4',
        oicPermitTotalVolume: '4',
        orgUnitNumber: '1909',
        ownerClientNumber: '00001074',
        ownerClientLocation: '00',
        destinationCompanyName: 'test destination',
        destinationCountry: 'US',
        transportType: 'B',
        transportName: 'test barge',
        estimatedShippingDate: '2099-01-01',
        portOfExport: 'CB',
      }),
    )
    await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/9020948'))
    expect(router.state.location.search).toBe('?permitFilter=902')
    expect(router.state.location.state).toMatchObject({
      blanketOicPermitCreated: '9020948',
      lexisDetailTab: 'permit',
      returnTo: { to: '/provincial/exemption/TEST13E2?permitFilter=902' },
    })
  })

  it('loads locations after selecting applicant and agent clients', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.click(within(page).getByRole('tab', { name: 'Applicant' }))

    fireEvent.change(
      within(page).getByLabelText('Client', { selector: '#boic-permit-owner-client' }),
      {
        target: { value: '00001074' },
      },
    )
    await waitFor(() =>
      expect(
        within(page).getByLabelText('Client location', { selector: '#boic-permit-owner-location' }),
      ).toHaveValue('00'),
    )

    await userEvent.click(within(page).getByRole('checkbox', { name: "I'm an agent" }))
    fireEvent.change(
      within(page).getByLabelText('Agent client', { selector: '#boic-permit-agent-client' }),
      {
        target: { value: '00012345' },
      },
    )
    await waitFor(() =>
      expect(
        within(page).getByLabelText('Agent client location', {
          selector: '#boic-permit-agent-location',
        }),
      ).toHaveValue('00'),
    )

    expect(fetchApplicationClientLocations).toHaveBeenCalledWith('00001074', 'owner', '', '')
    expect(fetchApplicationClientLocations).toHaveBeenCalledWith(
      '00012345',
      'agent',
      '',
      '00001074',
    )
  })

  it.each([['zero', { pieces: '0', volume: '0' }]])(
    'allows %s request totals on an active Blanket OIC permit',
    async (_description, totals) => {
      mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
      configureBlanketOicCreationDependencies()
      vi.mocked(addPermitDetail).mockResolvedValue({
        success: true,
        message: 'The permit was saved successfully.',
        errors: [],
        warnings: [],
        source: 'api',
        permitNumber: '9020949',
      })
      const router = renderPage(activeBlanketOicExemption)

      await openPermitsTab()
      const page = await openBlanketOicCreatePage()
      expect(within(page).getByLabelText('Permit request pieces')).toHaveAttribute(
        'aria-required',
        'true',
      )
      expect(within(page).getByLabelText('Permit request volume (m³)')).toHaveAttribute(
        'aria-required',
        'true',
      )
      await fillRequiredBlanketOicFields(totals)
      await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

      await waitFor(() => expect(addPermitDetail).toHaveBeenCalledOnce())
      expect(addPermitDetail).toHaveBeenCalledWith(
        expect.objectContaining({
          permitStatus: 'ACT',
          oicPermitTotalPieces: totals.pieces,
          oicPermitTotalVolume: totals.volume,
        }),
      )
      await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/9020949'))
    },
  )

  it('keeps invalid negative and out-of-range Blanket OIC request totals from being saved', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields({ pieces: '-1', volume: '1234567.89' })
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    expect(
      await within(page).findAllByText('Permit request pieces must be a whole number'),
    ).not.toHaveLength(0)
    expect(
      within(page).getAllByText('Permit request volume must be 9 characters or fewer'),
    ).not.toHaveLength(0)
    expect(addPermitDetail).not.toHaveBeenCalled()
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
  })

  it('preserves the nested exemption return trail after creating a Blanket OIC permit', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(addPermitDetail).mockResolvedValue({
      success: true,
      message: 'The permit was saved successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '9020949',
    })
    const originatingSearch = {
      label: 'Provincial exemption search',
      to: '/provincial/exemption?status=ACT&page=2',
    }
    const router = renderPage(activeBlanketOicExemption, '?permitFilter=902', {
      returnTo: originatingSearch,
    })

    await openPermitsTab()
    await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/9020949'))
    const permitReturnTo = readDetailReturnTo(router.state.location.state)
    expect(permitReturnTo).toBeDefined()
    expect(readDetailReturnTrail(permitReturnTo!).map(({ label, to }) => ({ label, to }))).toEqual([
      originatingSearch,
      {
        label: 'Exemption TEST13E2',
        to: '/provincial/exemption/TEST13E2?permitFilter=902',
      },
    ])
  })

  it('reserves Blanket OIC creation before client lookup so rapid saves submit once', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    let resolveOwnerLocations: (
      locations: Awaited<ReturnType<typeof fetchApplicationClientLocations>>,
    ) => void = () => undefined
    const pendingOwnerLocations = new Promise<
      Awaited<ReturnType<typeof fetchApplicationClientLocations>>
    >((resolve) => {
      resolveOwnerLocations = resolve
    })
    vi.mocked(fetchApplicationClientLocations).mockReturnValue(pendingOwnerLocations)
    vi.mocked(addPermitDetail).mockResolvedValue({
      success: true,
      message: 'The permit was saved successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '9020950',
    })
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.type(within(page).getByLabelText('Permit request pieces'), '4')
    await userEvent.type(within(page).getByLabelText('Permit request volume (m³)'), '4')
    await userEvent.type(within(page).getByLabelText('Remarks'), 'test blanket permit')
    await userEvent.click(within(page).getByRole('tab', { name: 'Shipping' }))
    await userEvent.type(within(page).getByLabelText('Purchaser'), 'test destination')
    await userEvent.type(within(page).getByLabelText('Transport name'), 'test barge')
    await userEvent.type(within(page).getByLabelText('Estimated shipping date'), '2099-01-01')
    await userEvent.click(within(page).getByRole('tab', { name: 'Applicant' }))
    fireEvent.change(
      within(page).getByLabelText('Client', { selector: '#boic-permit-owner-client' }),
      {
        target: { value: '00001074' },
      },
    )

    const saveButton = screen.getByRole('button', { name: 'Save permit' })
    await userEvent.click(saveButton)
    await userEvent.click(saveButton)

    await waitFor(() => expect(fetchApplicationClientLocations).toHaveBeenCalledOnce())
    expect(saveButton).toBeDisabled()
    resolveOwnerLocations([
      {
        locationCode: '00',
        locationName: 'WOODLANDS SERVICES',
        selected: true,
      },
    ])

    await waitFor(() => expect(addPermitDetail).toHaveBeenCalledOnce())
    await waitFor(() => expect(router.state.location.pathname).toBe('/provincial/permit/9020950'))
  })

  it('returns to the linked exemption without persisting a pristine Blanket OIC draft', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const router = renderPage(activeBlanketOicExemption, '?permitFilter=902')

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    expect(screen.getByRole('heading', { level: 1, name: 'Apply for new permit' })).toHaveFocus()
    await userEvent.click(within(page).getByRole('link', { name: 'TEST13E2' }))

    await waitFor(() =>
      expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2'),
    )
    expect(router.state.location.search).toBe('?permitFilter=902')
    expect(screen.queryByRole('dialog', { name: 'Discard this permit?' })).not.toBeInTheDocument()
    expect(addPermitDetail).not.toHaveBeenCalled()
  })

  it('asks before leaving through the linked exemption from a dirty Blanket OIC draft', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.type(within(page).getByLabelText('Permit request pieces'), '4')
    await userEvent.click(within(page).getByRole('link', { name: 'TEST13E2' }))

    const dialog = await screen.findByRole('dialog', { name: 'Discard this permit?' })
    expect(dialog).toHaveTextContent(
      "The permit hasn't been created yet. Everything you've entered will be lost.",
    )
    await userEvent.click(within(dialog).getByRole('button', { name: 'Keep editing' }))
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
    expect(within(page).getByLabelText('Permit request pieces')).toHaveValue('4')

    await userEvent.click(within(page).getByRole('link', { name: 'TEST13E2' }))
    await userEvent.click(
      within(await screen.findByRole('dialog', { name: 'Discard this permit?' })).getByRole(
        'button',
        { name: 'Discard' },
      ),
    )
    await waitFor(() =>
      expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2'),
    )
    expect(addPermitDetail).not.toHaveBeenCalled()
  })

  it('blocks navigation while a Blanket OIC permit save is in progress', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const pendingCreate = new Promise<Awaited<ReturnType<typeof addPermitDetail>>>(() => undefined)
    vi.mocked(addPermitDetail).mockReturnValue(pendingCreate)
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))
    await waitFor(() => expect(addPermitDetail).toHaveBeenCalledOnce())

    await userEvent.click(within(page).getByRole('tab', { name: 'Permit' }))
    await userEvent.click(within(page).getByRole('link', { name: 'TEST13E2' }))

    const dialog = await screen.findByRole('dialog', { name: 'Discard this permit?' })
    expect(within(dialog).getByRole('button', { name: 'Discard' })).toBeDisabled()
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
  })

  it('preserves a verified Blanket OIC client selection when a refresh fails', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.click(within(page).getByRole('tab', { name: 'Applicant' }))
    const ownerClientNumber = within(page).getByLabelText('Client', {
      selector: '#boic-permit-owner-client',
    })
    fireEvent.change(ownerClientNumber, { target: { value: '00001074' } })
    await waitFor(() =>
      expect(
        within(page).getByLabelText('Client location', { selector: '#boic-permit-owner-location' }),
      ).toHaveValue('00'),
    )

    vi.mocked(fetchApplicationClientLocations).mockRejectedValueOnce(
      new Error('client endpoint unavailable'),
    )
    await userEvent.click(ownerClientNumber)
    await userEvent.tab()

    expect(
      await within(page).findByText(
        'Client details could not be retrieved. Existing selections were preserved. Please try again.',
      ),
    ).toBeInTheDocument()
    expect(
      within(page).getByLabelText('Client', { selector: '#boic-permit-owner-client' }),
    ).toHaveValue('00001074')
    expect(
      within(page).getByLabelText('Client location', { selector: '#boic-permit-owner-location' }),
    ).toHaveValue('00')

    consoleError.mockRestore()
  })

  it('keeps another Blanket OIC client lookup failure visible after a successful retry', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    const lookupAttempts = new Map<string, number>()
    vi.mocked(fetchApplicationClientLocations).mockImplementation((clientNumber) => {
      const attempt = (lookupAttempts.get(clientNumber) ?? 0) + 1
      lookupAttempts.set(clientNumber, attempt)
      return attempt === 1
        ? Promise.reject(new Error('client endpoint unavailable'))
        : Promise.resolve([
            {
              locationCode: '00',
              locationName: 'WOODLANDS SERVICES',
              selected: true,
            },
          ])
    })
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.click(within(page).getByRole('tab', { name: 'Applicant' }))
    const ownerClientNumber = within(page).getByLabelText('Client', {
      selector: '#boic-permit-owner-client',
    })
    fireEvent.change(ownerClientNumber, { target: { value: '11111111' } })
    expect(await within(page).findByText('Permit needs attention')).toBeInTheDocument()

    await userEvent.click(within(page).getByRole('checkbox', { name: "I'm an agent" }))
    const agentClientNumber = within(page).getByLabelText('Agent client', {
      selector: '#boic-permit-agent-client',
    })
    fireEvent.change(agentClientNumber, { target: { value: '22222222' } })
    await waitFor(() => expect(lookupAttempts.get('22222222')).toBe(1))

    await userEvent.click(ownerClientNumber)
    await userEvent.tab()
    await waitFor(() =>
      expect(
        within(page).getByLabelText('Client location', { selector: '#boic-permit-owner-location' }),
      ).toHaveValue('00'),
    )
    expect(within(page).getByText('Permit needs attention')).toBeInTheDocument()
    expect(
      within(page).getByText(
        'Client details could not be retrieved. Existing selections were preserved. Please try again.',
      ),
    ).toBeInTheDocument()

    await userEvent.click(agentClientNumber)
    await userEvent.tab()
    await waitFor(() =>
      expect(
        within(page).getByLabelText('Agent client location', {
          selector: '#boic-permit-agent-location',
        }),
      ).toHaveValue('00'),
    )
    expect(within(page).queryByText('Permit needs attention')).not.toBeInTheDocument()

    consoleError.mockRestore()
  })

  it('ignores a late Blanket OIC client lookup after the client number changes', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    let resolveFirstLookup: (
      locations: Awaited<ReturnType<typeof fetchApplicationClientLocations>>,
    ) => void = () => undefined
    const firstLookup = new Promise<Awaited<ReturnType<typeof fetchApplicationClientLocations>>>(
      (resolve) => {
        resolveFirstLookup = resolve
      },
    )
    vi.mocked(fetchApplicationClientLocations).mockImplementation((clientNumber) =>
      clientNumber === '11111111'
        ? firstLookup
        : Promise.resolve([
            {
              locationCode: '22',
              locationName: 'SECOND CLIENT LOCATION',
              selected: true,
            },
          ]),
    )
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.click(within(page).getByRole('tab', { name: 'Applicant' }))
    const ownerClientNumber = within(page).getByLabelText('Client', {
      selector: '#boic-permit-owner-client',
    })
    const ownerLocation = within(page).getByLabelText('Client location', {
      selector: '#boic-permit-owner-location',
    })

    fireEvent.change(ownerClientNumber, { target: { value: '11111111' } })
    await waitFor(() =>
      expect(fetchApplicationClientLocations).toHaveBeenCalledWith('11111111', 'owner', '', ''),
    )

    fireEvent.change(ownerClientNumber, { target: { value: '22222222' } })
    await waitFor(() => expect(ownerLocation).toHaveValue('22'))

    resolveFirstLookup([
      {
        locationCode: '11',
        locationName: 'FIRST CLIENT LOCATION',
        selected: true,
      },
    ])
    await firstLookup
    await Promise.resolve()

    expect(ownerClientNumber).toHaveValue('22222222')
    expect(ownerLocation).toHaveValue('22')
    expect(
      within(ownerLocation).queryByRole('option', { name: /FIRST CLIENT LOCATION/ }),
    ).toBeNull()
  })

  it('validates the Blanket OIC form before calling the server', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))
    expect(
      within(page).getByRole('tab', { name: 'Permit, 2 required fields outstanding' }),
    ).toHaveAttribute('aria-selected', 'true')
    expect(within(page).getAllByText('Permit request pieces is required')).not.toHaveLength(0)
    expect(within(page).getAllByText('Permit request volume is required')).not.toHaveLength(0)
    await userEvent.click(
      within(page).getByRole('tab', { name: 'Applicant, 1 required field outstanding' }),
    )

    expect(await within(page).findAllByText('Client is required')).not.toHaveLength(0)
    expect(addPermitDetail).not.toHaveBeenCalled()
  })

  it('shows an authoritative Blanket OIC rejection without navigating', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(addPermitDetail).mockResolvedValue({
      success: false,
      message: 'Unable to create permit.',
      errors: ['The exemption is no longer eligible.'],
      warnings: [],
      source: 'api',
      permitNumber: '',
    })
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    const page = await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    expect(
      await within(page).findByText('The exemption is no longer eligible.'),
    ).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
  })

  it('requires a reload after an unknown Blanket OIC creation outcome', async () => {
    const visibleRects = vi
      .spyOn(HTMLElement.prototype, 'getClientRects')
      .mockReturnValue([new DOMRect(0, 0, 400, 100)] as unknown as DOMRectList)
    onTestFinished(() => visibleRects.mockRestore())
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(addPermitDetail).mockRejectedValue(new Error('connection lost'))
    const router = renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    expect(
      await screen.findByText(
        'The permit request outcome could not be confirmed. Reload this exemption and check the Permits tab before trying again.',
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save permit' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Return to exemption' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
    await waitFor(() =>
      expect(
        screen.getByText('Permit creation outcome unknown').closest('.app-inline-notification'),
      ).toHaveFocus(),
    )
    consoleError.mockRestore()
  })

  it('says a busy Blanket OIC create was not saved and still requires a reload', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit'])
    configureBlanketOicCreationDependencies()
    vi.mocked(addPermitDetail).mockRejectedValue({
      response: { status: 503, data: { code: 'RECORD_BUSY' } },
    })
    renderPage(activeBlanketOicExemption)

    await openPermitsTab()
    await openBlanketOicCreatePage()
    await fillRequiredBlanketOicFields()
    await userEvent.click(screen.getByRole('button', { name: 'Save permit' }))

    expect(
      await screen.findByText(
        "An earlier change to this exemption is still saving, so this permit wasn't created. Wait a few minutes, then reload this exemption and check the Permits tab before trying again.",
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save permit' })).not.toBeInTheDocument()
    consoleError.mockRestore()
  })

  it('shows the authoritative creation error and stays on the exemption', async () => {
    vi.mocked(createPermitFromExemption).mockResolvedValue({
      success: false,
      message: 'Unable to create permit.',
      errors: ['The exemption is no longer eligible.'],
      warnings: [],
      source: 'api',
      permitNumber: '',
    })
    const router = renderPage(activeMinisterialExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Create permit',
      }),
    )

    expect(await screen.findByText('The exemption is no longer eligible.')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/EX-205')

    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Cancel',
      }),
    )
    expect(screen.getByText('The exemption is no longer eligible.')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    expect(screen.queryByText('The exemption is no longer eligible.')).not.toBeInTheDocument()
    expect(createPermitFromExemption).toHaveBeenCalledTimes(1)
  })

  it.each([activeMinisterialExemption, activeBlanketOicExemption])(
    'clears unrelated feedback before starting a permit for $exemptionTypeCode',
    async (detail) => {
      mockRole(['LEXIS_ADMIN'], ['createPermit', 'savePermit', '/approvedExemptionReport'])
      const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
      vi.mocked(runReport).mockRejectedValue(new ReportRequestError('Report unavailable.'))
      renderPage(detail)
      await userEvent.click(await screen.findByRole('button', { name: 'Print approved exemption' }))
      expect(await screen.findByText('Report unavailable.')).toBeInTheDocument()
      await openPermitsTab()
      await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
      expect(screen.getByRole('dialog', { name: 'Apply for new permit' })).toBeInTheDocument()
      expect(screen.queryByText('Report unavailable.')).not.toBeInTheDocument()
      expect(createPermitFromExemption).not.toHaveBeenCalled()
      expect(addPermitDetail).not.toHaveBeenCalled()
      consoleError.mockRestore()
    },
  )

  it('treats a transport failure as an unknown outcome instead of inviting a retry', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    vi.mocked(createPermitFromExemption).mockRejectedValue(new Error('connection lost'))
    const router = renderPage(activeMinisterialExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Create permit',
      }),
    )

    expect(
      await screen.findByText(
        'The permit request outcome could not be confirmed. Reload this exemption and check the Permits tab before trying again.',
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Apply for new permit' })).not.toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/EX-205')
    consoleError.mockRestore()
  })

  it('says a busy create was not saved and still requires a reload before retrying', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    vi.mocked(createPermitFromExemption).mockRejectedValue({
      response: { status: 503, data: { code: 'RECORD_BUSY' } },
    })
    renderPage(activeMinisterialExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Create permit',
      }),
    )

    expect(
      await screen.findByText(
        "An earlier change to this exemption is still saving, so this permit wasn't created. Wait a few minutes, then reload this exemption and check the Permits tab before trying again.",
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Apply for new permit' })).not.toBeInTheDocument()
    consoleError.mockRestore()
  })

  it('requires a reload when creation succeeds without a usable permit number', async () => {
    vi.mocked(createPermitFromExemption).mockResolvedValue({
      success: true,
      message: 'The permit was created successfully.',
      errors: [],
      warnings: [],
      source: 'api',
      permitNumber: '',
    })
    const router = renderPage(activeMinisterialExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Create permit',
      }),
    )

    expect(
      await screen.findByText(
        'The permit response did not include a valid permit number. Reload before trying again.',
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Apply for new permit' })).not.toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/EX-205')
  })

  it('blocks navigation while permit creation is still in progress', async () => {
    const pendingCreation = new Promise<Awaited<ReturnType<typeof createPermitFromExemption>>>(
      () => undefined,
    )
    vi.mocked(createPermitFromExemption).mockReturnValue(pendingCreation)
    const router = renderPage(activeMinisterialExemption)

    await openPermitsTab()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Apply for new permit' })).getByRole('button', {
        name: 'Create permit',
      }),
    )
    await waitFor(() => expect(createPermitFromExemption).toHaveBeenCalledOnce())

    void router.navigate('/provincial/permit/12345')

    expect(await screen.findByRole('dialog', { name: 'Change in progress' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/EX-205')
  })

  it('keeps an exemption edit when the switch to Permits is not confirmed', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'saveExemption'])
    renderPage(activeMinisterialExemption)

    await userEvent.click(await screen.findByRole('button', { name: 'Edit exemption details' }))
    await userEvent.type(screen.getByLabelText('Conditions'), ' updated')
    await openPermitsTab()

    const dialog = await screen.findByRole('dialog', { name: 'Discard changes?' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Keep editing' }))

    expect(screen.queryByRole('dialog', { name: 'Discard changes?' })).not.toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Exemption details' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    expect(screen.getByLabelText('Conditions')).toHaveValue(' updated')
    expect(updateExemption).not.toHaveBeenCalled()
    expect(createPermitFromExemption).not.toHaveBeenCalled()
  })

  it('discards a drafted application before confirming permit creation', async () => {
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'saveExemption'])
    renderPage(activeMinisterialExemption)

    await userEvent.click(await screen.findByRole('tab', { name: 'Applications' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Add application' }))
    await userEvent.type(screen.getByLabelText('Application number'), '1000457')
    await openPermitsTab()

    const dialog = await screen.findByRole('dialog', { name: 'Discard changes?' })
    expect(within(dialog).getByText('Your changes will be lost.')).toBeInTheDocument()
    expect(within(dialog).queryByRole('button', { name: 'Save changes' })).not.toBeInTheDocument()
    await userEvent.click(within(dialog).getByRole('button', { name: 'Keep editing' }))
    expect(screen.getByRole('tab', { name: 'Applications' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    expect(screen.getByLabelText('Application number')).toHaveValue('1000457')

    await openPermitsTab()
    await userEvent.click(await screen.findByRole('button', { name: 'Discard changes' }))
    expect(screen.queryByLabelText('Application number')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))

    expect(await screen.findByRole('dialog', { name: 'Apply for new permit' })).toBeInTheDocument()
    expect(updateExemption).not.toHaveBeenCalled()
    expect(createPermitFromExemption).not.toHaveBeenCalled()
  })

  it('opens Blanket OIC permit entry after an exemption draft is discarded', async () => {
    configureBlanketOicCreationDependencies()
    mockRole(['LEXIS_APPLICATION_APPROVER'], ['createPermit', 'savePermit', 'saveExemption'])
    const router = renderPage(activeBlanketOicExemption)

    await userEvent.click(await screen.findByRole('button', { name: 'Edit exemption details' }))
    await userEvent.type(screen.getByLabelText('Conditions'), ' updated')
    await openPermitsTab()
    await userEvent.click(
      within(await screen.findByRole('dialog', { name: 'Discard changes?' })).getByRole('button', {
        name: 'Discard changes',
      }),
    )
    await userEvent.click(screen.getByRole('button', { name: 'Apply for new permit' }))

    await userEvent.click(
      within(await screen.findByRole('dialog', { name: 'Apply for new permit' })).getByRole(
        'button',
        { name: 'Continue' },
      ),
    )

    expect(
      await screen.findByRole('region', { name: 'Blanket OIC permit details' }),
    ).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/provincial/exemption/TEST13E2/permit/new')
    expect(updateExemption).not.toHaveBeenCalled()
    expect(addPermitDetail).not.toHaveBeenCalled()
    expect(createPermitFromExemption).not.toHaveBeenCalled()
  })

  it.each([
    {
      caseName: 'an inactive Ministerial exemption',
      roles: ['LEXIS_APPLICATION_APPROVER'],
      detail: { ...activeMinisterialExemption, exemptionStatusCode: 'NEW' },
      locked: false,
    },
    {
      caseName: 'an edit-locked Ministerial exemption',
      roles: ['LEXIS_APPLICATION_APPROVER'],
      detail: activeMinisterialExemption,
      locked: true,
    },
  ])('does not expose the action for $caseName', async ({ roles, detail, locked }) => {
    mockRole(roles)
    vi.mocked(fetchExemptionEditContext).mockResolvedValue({
      rateOverrideEnabled: false,
      fixedFeeRate: '',
      regionNumbers: [],
      locked,
      lockMessage: locked ? 'Locked by another user.' : '',
    })
    renderPage(detail as ProvincialExemptionDetail)

    await openPermitsTab()
    expect(screen.queryByRole('button', { name: 'Apply for new permit' })).not.toBeInTheDocument()
    expect(createPermitFromExemption).not.toHaveBeenCalled()
  })
})
