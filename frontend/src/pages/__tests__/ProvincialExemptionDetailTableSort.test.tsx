import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuth } from '@/context/auth/useAuth'
import type { ProvincialExemptionDetail } from '@/interfaces/LexisDetails'
import ProvincialExemptionDetailsPage from '@/pages/ProvincialExemptionDetails'
import { fetchProvincialExemptionDetail } from '@/service/lexis-detail-service'
import {
  fetchExemptionApplications,
  fetchExemptionEditContext,
  fetchExemptionPermits,
  type ExemptionApplicationRow,
  type ExemptionPermitRow,
} from '@/service/provincial-exemption-detail-service'
import { fetchProvincialExemptionOptions } from '@/service/search-options-service'
import { createTestAuthContext, createTestCapabilities } from '@/test-utils/auth'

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
  fetchProvincialExemptionOptions: vi.fn(),
}))

vi.mock('@/service/provincial-exemption-detail-service', () => ({
  addApplicationToExemption: vi.fn(),
  approveExemptions: vi.fn(),
  fetchExemptionApplications: vi.fn(),
  fetchExemptionEditContext: vi.fn(),
  fetchExemptionPermits: vi.fn(),
  removeApplicationFromExemption: vi.fn(),
  updateExemption: vi.fn(),
}))

const ministerialExemption: ProvincialExemptionDetail = {
  exemptionNumber: 'EX-301',
  exemptionTypeCode: 'M',
  exemptionTypeDescription: 'Ministerial',
  exemptionStatusCode: 'ACT',
  exemptionStatusDescription: 'Active',
  ownerClientNumber: '00012345',
  agentClientNumber: '',
  applicationNumber: 258721,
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

const application = (applicationNumber: string): ExemptionApplicationRow => ({
  applicationNumber,
  requestedVolume: '10.0',
  scaleVolume: '',
  locked: false,
  jurisdiction: 'P',
  ownerClientNumber: '00012345',
  agentClientNumber: '',
  ownerClientLocationCode: '00',
  agentClientLocationCode: '',
  applicantTypeCode: 'O',
  ownerContactName: '',
  agentContactName: '',
  ownerCompanyName: '',
  agentCompanyName: '',
  removable: false,
  statusDescription: 'Exempted',
})

const permit = (
  permitNumber: string,
  permitIssueDate: string,
  permitStatus = 'Complete',
): ExemptionPermitRow => ({
  permitNumber,
  permitVolume: '1.0',
  permitStatus,
  permitIssueDate,
  canViewPermit: true,
})

const renderExemption = () =>
  render(
    <MemoryRouter initialEntries={['/provincial/exemption/EX-301']}>
      <Routes>
        <Route
          path="/provincial/exemption/:exemptionNumber"
          element={<ProvincialExemptionDetailsPage />}
        />
      </Routes>
    </MemoryRouter>,
  )

const firstColumn = async (tableName: string): Promise<string[]> => {
  const table = await screen.findByRole('region', { name: tableName })
  return within(table)
    .getAllByRole('row')
    .slice(1)
    .map((row) => within(row).getAllByRole('cell')[0]?.textContent ?? '')
}

describe('exemption details table sorting', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(useAuth).mockReturnValue(
      createTestAuthContext({
        capabilities: createTestCapabilities({ roles: ['LEXIS_APPLICATION_APPROVER'] }),
        canPerform: vi.fn((action: string) => action === '/permitDetails'),
      }),
    )
    vi.mocked(fetchProvincialExemptionDetail).mockResolvedValue(ministerialExemption)
    vi.mocked(fetchExemptionApplications).mockResolvedValue({
      applications: [application('258722'), application('258704'), application('258721')],
      containsUnmanu: false,
      ownerNumber: '00012345',
    })
    vi.mocked(fetchExemptionPermits).mockResolvedValue([
      permit('157377', '', 'ACTIVE'),
      permit('157368', '2026-12-08'),
      permit('157345', '2026-12-04'),
      permit('157358', '2026-12-07'),
      permit('157344', '2026-12-04'),
    ])
    vi.mocked(fetchExemptionEditContext).mockResolvedValue({
      rateOverrideEnabled: false,
      fixedFeeRate: '',
      regionNumbers: [],
      locked: false,
      lockMessage: '',
    })
    vi.mocked(fetchProvincialExemptionOptions).mockResolvedValue({
      exemptionTypes: [{ value: 'M', label: 'Ministerial' }],
      exemptionStatuses: [{ value: 'ACT', label: 'Active' }],
      regions: [],
    })
  })

  it('sorts applications by number and returns to the loaded order on the third click', async () => {
    const user = userEvent.setup()
    renderExemption()
    await user.click(await screen.findByRole('tab', { name: 'Applications' }))
    const tableName = 'Associated exemption applications'

    expect(await firstColumn(tableName)).toEqual(['258722', '258704', '258721'])

    const sortButton = screen.getByRole('button', { name: 'Application' })
    await user.click(sortButton)
    expect(await firstColumn(tableName)).toEqual(['258704', '258721', '258722'])
    expect(sortButton.closest('th')).toHaveAttribute('aria-sort', 'ascending')

    await user.click(sortButton)
    expect(await firstColumn(tableName)).toEqual(['258722', '258721', '258704'])
    expect(sortButton.closest('th')).toHaveAttribute('aria-sort', 'descending')

    await user.click(sortButton)
    expect(await firstColumn(tableName)).toEqual(['258722', '258704', '258721'])
    expect(sortButton.closest('th')).toHaveAttribute('aria-sort', 'none')
  })

  it('sorts permits by permit number', async () => {
    const user = userEvent.setup()
    renderExemption()
    await user.click(await screen.findByRole('tab', { name: 'Permits' }))
    const tableName = 'Related exemption permits'

    expect(await firstColumn(tableName)).toEqual([
      '157377 (Pending)',
      '157368',
      '157345',
      '157358',
      '157344',
    ])

    await user.click(screen.getByRole('button', { name: 'Permit number' }))
    expect(await firstColumn(tableName)).toEqual([
      '157344',
      '157345',
      '157358',
      '157368',
      '157377 (Pending)',
    ])

    await user.click(screen.getByRole('button', { name: 'Permit number' }))
    expect(await firstColumn(tableName)).toEqual([
      '157377 (Pending)',
      '157368',
      '157358',
      '157345',
      '157344',
    ])
  })

  it('sorts permits by issued date with unissued permits last and same-day permits by number', async () => {
    const user = userEvent.setup()
    renderExemption()
    await user.click(await screen.findByRole('tab', { name: 'Permits' }))
    const tableName = 'Related exemption permits'
    await firstColumn(tableName)

    const issuedDateButton = screen.getByRole('button', { name: 'Issued date' })
    await user.click(issuedDateButton)
    expect(await firstColumn(tableName)).toEqual([
      '157344',
      '157345',
      '157358',
      '157368',
      '157377 (Pending)',
    ])
    expect(issuedDateButton.closest('th')).toHaveAttribute('aria-sort', 'ascending')
    expect(screen.getByRole('button', { name: 'Permit number' }).closest('th')).toHaveAttribute(
      'aria-sort',
      'none',
    )

    await user.click(issuedDateButton)
    expect(await firstColumn(tableName)).toEqual([
      '157368',
      '157358',
      '157345',
      '157344',
      '157377 (Pending)',
    ])
  })
})
