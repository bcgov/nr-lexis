import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuth } from '@/context/auth/useAuth'
import { useDefaultRegionPreference } from '@/pages/shared/useDefaultRegionPreference'
import type { ProvincialPermitSearchResponse } from '@/interfaces/ProvincialPermitSearch'
import ProvincialPermitPage from '@/pages/ProvincialPermit'
import { clearAllPageDataCache } from '@/pages/shared/page-data-cache'
import {
  countProvincialPermits,
  searchProvincialPermits,
} from '@/service/provincial-permit-search-service'
import { fetchProvincialPermitOptions } from '@/service/search-options-service'
import { createTestAuthContext, createTestCapabilities } from '@/test-utils/auth'

vi.mock('@/context/auth/useAuth', () => ({
  useAuth: vi.fn(),
}))

vi.mock('@/pages/shared/useDefaultRegionPreference', () => ({
  useDefaultRegionPreference: vi.fn(),
}))

vi.mock('@/service/provincial-permit-search-service', () => ({
  countProvincialPermits: vi.fn(),
  searchProvincialPermits: vi.fn(),
}))

vi.mock('@/service/search-options-service', () => ({
  fetchProvincialPermitOptions: vi.fn(),
}))

vi.mock('@/components/ForestClientComboBox', () => ({
  default: ({
    id,
    labelText,
    value,
    onChange,
  }: {
    id: string
    labelText: string
    value: string
    onChange: (value: string) => void
  }) => (
    <div>
      <label htmlFor={id}>{labelText}</label>
      <input id={id} readOnly value={value} />
      <button
        type="button"
        onClick={() => onChange(labelText.startsWith('Owner') ? '00054321' : '00012345')}
      >
        Select {labelText}
      </button>
    </div>
  ),
}))

const mockedUseAuth = vi.mocked(useAuth)
const mockedUseDefaultRegionPreference = vi.mocked(useDefaultRegionPreference)
const mockedCountProvincialPermits = vi.mocked(countProvincialPermits)
const mockedSearchProvincialPermits = vi.mocked(searchProvincialPermits)
const mockedFetchProvincialPermitOptions = vi.mocked(fetchProvincialPermitOptions)

const permitSearchResponse = (
  content: ProvincialPermitSearchResponse['content'],
  page: Partial<ProvincialPermitSearchResponse['page']> = {},
): ProvincialPermitSearchResponse => ({
  content,
  page: {
    number: 0,
    size: 10,
    totalElements: content.length,
    totalPages: content.length > 0 ? 1 : 0,
    ...page,
  },
})

const PermitSearchLocation = () => {
  const location = useLocation()
  return <output data-testid="permit-search-location">{location.search}</output>
}

const renderPage = (
  initialEntry = '/provincial/permit?region=11&page=1&pageSize=10&sortField=permitNumber&sortDirection=desc',
) => {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route
          path="/provincial/permit"
          element={
            <>
              <ProvincialPermitPage />
              <PermitSearchLocation />
            </>
          }
        />
      </Routes>
    </MemoryRouter>,
  )
}

describe('Provincial Permit Search Actions', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockedUseDefaultRegionPreference.mockReturnValue({
      defaultRegion: null,
      preferenceLoading: false,
    })
    clearAllPageDataCache()
    mockedSearchProvincialPermits.mockResolvedValue(
      permitSearchResponse([
        {
          permitNumber: '7001',
          status: 'Issued',
          applicantClientNumber: '11111111',
          ownerClientNumber: '22222222',
          totalVolume: 120,
          issueDate: '2026-01-10',
          region: '11',
          packageNumber: 'PKG-1',
          applicationNumber: '3001',
        },
      ]),
    )
    mockedFetchProvincialPermitOptions.mockResolvedValue({
      permitStatuses: [{ value: 'Issued', label: 'Issued' }],
      regions: [{ value: '11', label: 'Cariboo' }],
    })
  })

  it('does not expose the retired add permit link', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage()
    await screen.findByText('7001')

    expect(screen.queryByRole('link', { name: 'Add Permit' })).not.toBeInTheDocument()
  })

  it('marks active permits as pending without changing the detail route', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    mockedSearchProvincialPermits.mockResolvedValue(
      permitSearchResponse([
        {
          permitNumber: '9020935',
          status: 'Active',
          applicantClientNumber: '11111111',
          ownerClientNumber: '22222222',
          totalVolume: 120,
          issueDate: '2026-01-10',
          region: '11',
          packageNumber: 'PKG-1',
          applicationNumber: '3001',
        },
      ]),
    )

    renderPage()

    expect(await screen.findByRole('link', { name: '9020935 (Pending)' })).toHaveAttribute(
      'href',
      '/provincial/permit/9020935?region=11&page=1&pageSize=10&sortField=permitNumber&sortDirection=desc',
    )
  })

  it('leaves regions unfiltered without searching when no search has been applied', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))

    renderPage('/provincial/permit')
    await waitFor(() => {
      expect(mockedFetchProvincialPermitOptions).toHaveBeenCalledOnce()
    })

    expect(
      await screen.findByRole('combobox', { name: /^Region\s*Total items selected:\s*0/ }),
    ).toBeVisible()
    expect(mockedSearchProvincialPermits).not.toHaveBeenCalled()
    const resultsTable = screen.getByRole('region', { name: 'Search results table', hidden: true })
    expect(resultsTable.closest('[hidden]')).toHaveStyle({ display: 'none' })
    expect(resultsTable).not.toBeVisible()
  })

  it('uses the saved region to preselect permit search areas', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    mockedUseDefaultRegionPreference.mockReturnValue({
      defaultRegion: 'RSI',
      preferenceLoading: false,
    })
    mockedFetchProvincialPermitOptions.mockResolvedValueOnce({
      permitStatuses: [],
      regions: [
        { value: '1903', label: 'Cariboo' },
        { value: '1904', label: 'Kootenay-Boundary' },
        { value: '1905', label: 'Northeast' },
        { value: '1907', label: 'Thompson-Okanagan' },
      ],
    })

    renderPage('/provincial/permit')

    expect(
      await screen.findByRole('combobox', { name: /^Region\s*Total items selected:\s*3/ }),
    ).toBeVisible()
    expect(screen.queryByRole('list', { name: 'Selected regions' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Search' }))
    await waitFor(() => {
      expect(mockedSearchProvincialPermits).toHaveBeenLastCalledWith(
        expect.objectContaining({
          filters: expect.objectContaining({ region: ['1903', '1904', '1907'] }),
        }),
        expect.objectContaining({ knownTotal: expect.any(Number) }),
      )
    })
  })

  it('paints permit rows before the exact result count is available', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    const rows = Array.from({ length: 10 }, (_, index) => ({
      permitNumber: String(7001 + index),
      status: 'Issued' as const,
      applicantClientNumber: '11111111',
      ownerClientNumber: '22222222',
      totalVolume: 120,
      issueDate: '2026-01-10',
      region: '11',
      packageNumber: `PKG-${index + 1}`,
      applicationNumber: String(3001 + index),
    }))
    mockedSearchProvincialPermits.mockResolvedValueOnce(
      permitSearchResponse(rows, {
        totalElements: 11,
        totalPages: 2,
      }),
    )
    let resolveCount!: (total: number) => void
    mockedCountProvincialPermits.mockReturnValueOnce(
      new Promise((resolve) => {
        resolveCount = resolve
      }),
    )

    renderPage()

    await waitFor(() => expect(mockedCountProvincialPermits).toHaveBeenCalledOnce())
    expect(await screen.findByText('7001')).toBeInTheDocument()
    expect(screen.getAllByRole('status', { name: 'Counting search results' })).toHaveLength(1)
    expect(screen.queryByText(/counting/i)).not.toBeInTheDocument()
    expect(screen.queryByText('Searching')).not.toBeInTheDocument()

    await act(async () => {
      resolveCount(125)
    })

    expect(await screen.findAllByText('125 permits found')).toHaveLength(1)
    expect(screen.getByText('1–10 of 125 items')).toBeInTheDocument()
    expect(screen.getByText('7001')).toBeInTheDocument()
  })

  it('waits for explicit submission while text filters are typed', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage()
    await screen.findByText('7001')
    mockedSearchProvincialPermits.mockClear()

    const applicationNumberInput = screen.getByLabelText('Application number')
    for (const value of ['4', '46', '460', '4605', '46053']) {
      fireEvent.change(applicationNumberInput, { target: { value } })
    }

    expect(mockedSearchProvincialPermits).not.toHaveBeenCalled()

    await userEvent.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(1)
      expect(mockedSearchProvincialPermits).toHaveBeenCalledWith(
        expect.objectContaining({
          filters: expect.objectContaining({ applicationNumber: '46053' }),
        }),
        expect.any(Object),
      )
    })
  })

  it('submits a permit status selected with the mouse', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    mockedFetchProvincialPermitOptions.mockResolvedValueOnce({
      permitStatuses: [
        { value: 'ACT', label: 'Active' },
        { value: 'CAN', label: 'Cancelled' },
      ],
      regions: [{ value: '11', label: 'Cariboo' }],
    })

    renderPage('/provincial/permit?region=11')
    await screen.findByText('7001')
    mockedSearchProvincialPermits.mockClear()

    const statusCombobox = await screen.findByRole('combobox', { name: 'Permit status' })
    await userEvent.click(statusCombobox)
    const listboxId = statusCombobox.getAttribute('aria-controls')
    const listbox = listboxId ? document.getElementById(listboxId) : null
    expect(listbox).not.toBeNull()
    await userEvent.click(within(listbox as HTMLElement).getByRole('option', { name: 'Cancelled' }))
    await userEvent.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      expect(mockedSearchProvincialPermits).toHaveBeenCalledWith(
        expect.objectContaining({
          filters: expect.objectContaining({ permitStatus: 'CAN' }),
        }),
        expect.any(Object),
      )
    })
  })

  it('submits the same permit status picked again after Clear all', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    mockedFetchProvincialPermitOptions.mockResolvedValueOnce({
      permitStatuses: [
        { value: 'ACT', label: 'Active' },
        { value: 'CAN', label: 'Cancelled' },
      ],
      regions: [{ value: '11', label: 'Cariboo' }],
    })
    renderPage('/provincial/permit?region=11')
    await screen.findByText('7001')
    const statusCombobox = await screen.findByRole('combobox', { name: 'Permit status' })
    await waitFor(() => expect(statusCombobox).toBeEnabled())
    const pickCancelledAndSearch = async () => {
      await userEvent.click(statusCombobox)
      const listbox = document.getElementById(statusCombobox.getAttribute('aria-controls') ?? '')
      await userEvent.click(
        within(listbox as HTMLElement).getByRole('option', { name: 'Cancelled' }),
      )
      await userEvent.click(screen.getByRole('button', { name: 'Search' }))
    }

    await pickCancelledAndSearch()
    await waitFor(() => {
      expect(mockedSearchProvincialPermits).toHaveBeenLastCalledWith(
        expect.objectContaining({ filters: expect.objectContaining({ permitStatus: 'CAN' }) }),
        expect.any(Object),
      )
    })

    await userEvent.click(screen.getByRole('button', { name: 'Clear all' }))
    expect(statusCombobox).toHaveValue('All')
    mockedSearchProvincialPermits.mockClear()

    await pickCancelledAndSearch()
    await waitFor(() => {
      expect(mockedSearchProvincialPermits).toHaveBeenCalledWith(
        expect.objectContaining({ filters: expect.objectContaining({ permitStatus: 'CAN' }) }),
        expect.any(Object),
      )
    })
    expect(statusCombobox).toHaveValue('Cancelled')
  })

  it('ignores an invoice number in the page URL and clears a submitted search without another request', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))

    renderPage(
      '/provincial/permit?invoiceNumber=SI-99881&permitNumber=7001&region=11&sortField=permitStatus&sortDirection=desc&page=3&pageSize=25',
    )

    const permitNumber = await screen.findByLabelText('Permit number')
    expect(permitNumber).toHaveValue('7001')
    expect(screen.queryByLabelText('Invoice number')).not.toBeInTheDocument()
    await waitFor(() => {
      expect(
        mockedSearchProvincialPermits.mock.calls.some(
          ([request]) => request.filters.permitNumber === '7001',
        ),
      ).toBe(true)
    })
    for (const [request] of [
      ...mockedSearchProvincialPermits.mock.calls,
      ...mockedCountProvincialPermits.mock.calls,
    ]) {
      expect(request.filters).not.toHaveProperty('invoiceNumber')
    }

    mockedSearchProvincialPermits.mockClear()
    fireEvent.change(permitNumber, { target: { value: '7002' } })
    let currentParams = new URLSearchParams(
      screen.getByTestId('permit-search-location').textContent ?? '',
    )
    expect(currentParams.get('permitNumber')).toBe('7001')
    expect(currentParams.get('page')).toBe('3')
    expect(mockedSearchProvincialPermits).not.toHaveBeenCalled()

    await userEvent.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      currentParams = new URLSearchParams(
        screen.getByTestId('permit-search-location').textContent ?? '',
      )
      expect(currentParams.get('permitNumber')).toBe('7002')
      expect(currentParams.get('page')).toBe('1')
      expect(
        mockedSearchProvincialPermits.mock.calls.some(
          ([request]) => request.filters.permitNumber === '7002',
        ),
      ).toBe(true)
    })
    expect(currentParams.has('invoiceNumber')).toBe(false)

    const resultsTable = screen.getByRole('region', { name: 'Search results table' })
    const searchCallsBeforeClear = mockedSearchProvincialPermits.mock.calls.length
    await userEvent.click(screen.getByRole('button', { name: 'Clear all' }))

    expect(permitNumber).toHaveValue('')
    await waitFor(() => {
      const currentParams = new URLSearchParams(
        screen.getByTestId('permit-search-location').textContent ?? '',
      )
      expect(currentParams.toString()).toBe('')
      expect(resultsTable).not.toBeVisible()
    })
    expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(searchCallsBeforeClear)
  })

  it('reuses cached search results when the route remounts with the same URL state', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))

    const firstRender = renderPage('/provincial/permit?permitNumber=7001&region=11')
    await screen.findByText('7001')
    expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(1)

    firstRender.unmount()
    renderPage('/provincial/permit?permitNumber=7001&region=11')

    await screen.findByText('7001')
    expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(1)
  })

  it('renders the latest search response when the cache is invalidated in flight', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    let resolveSearch: (response: ProvincialPermitSearchResponse) => void = () => {}
    mockedSearchProvincialPermits.mockReturnValueOnce(
      new Promise((resolve) => {
        resolveSearch = resolve
      }),
    )

    renderPage('/provincial/permit?permitStatus=Issued&region=11')
    await waitFor(() => expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(1))

    clearAllPageDataCache()
    await act(async () => {
      resolveSearch(
        permitSearchResponse([
          {
            permitNumber: '7001',
            status: 'Issued',
            applicantClientNumber: '11111111',
            ownerClientNumber: '22222222',
            totalVolume: 120,
            issueDate: '2026-01-10',
            region: '11',
            packageNumber: 'PKG-1',
            applicationNumber: '3001',
          },
        ]),
      )
    })

    expect(await screen.findByText('7001')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'No results found' })).not.toBeInTheDocument()
  })

  it('reuses the first search total when pagination changes page', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => false }))
    mockedSearchProvincialPermits
      .mockResolvedValueOnce(
        permitSearchResponse(
          [
            {
              permitNumber: '7001',
              status: 'Issued',
              applicantClientNumber: '11111111',
              ownerClientNumber: '22222222',
              totalVolume: 120,
              issueDate: '2026-01-10',
              region: '11',
              packageNumber: 'PKG-1',
              applicationNumber: '3001',
            },
          ],
          {
            totalElements: 125,
            totalPages: 2,
          },
        ),
      )
      .mockResolvedValueOnce(
        permitSearchResponse(
          [
            {
              permitNumber: '7002',
              status: 'Issued',
              applicantClientNumber: '11111111',
              ownerClientNumber: '22222222',
              totalVolume: 130,
              issueDate: '2026-01-11',
              region: '11',
              packageNumber: 'PKG-2',
              applicationNumber: '3002',
            },
          ],
          {
            number: 1,
            totalElements: 125,
            totalPages: 2,
          },
        ),
      )

    renderPage('/provincial/permit?permitNumber=7001&region=11')
    await screen.findByText('7001')

    await userEvent.click(screen.getByRole('button', { name: /next page/i }))

    await screen.findByText('7002')
    expect(mockedSearchProvincialPermits).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        page: 1,
        pageSize: 10,
      }),
      { knownTotal: 125 },
    )
  })

  it('shows selected permit search regions in the default Carbon multi-select', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedFetchProvincialPermitOptions.mockResolvedValueOnce({
      permitStatuses: [{ value: 'Issued', label: 'Issued' }],
      regions: [
        { value: '1903', label: 'Cariboo Natural Resource Region' },
        { value: '1908', label: 'Skeena Natural Resource Region' },
      ],
    })

    renderPage('/provincial/permit?region=1903,1908')
    await screen.findByText('7001')

    expect(
      await screen.findByRole('combobox', { name: /^Region\s*Total items selected:\s*2/ }),
    ).toBeVisible()
    expect(screen.queryByRole('list', { name: 'Selected regions' })).not.toBeInTheDocument()
  })

  it('shows the permit number as the first filter, without an invoice number filter', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage()
    await screen.findByText('7001')

    const filterGrid = document.querySelector('.provincial-permit-search-grid')
    expect(filterGrid).toBeInTheDocument()

    const filterLabels = Array.from(filterGrid?.querySelectorAll('label') ?? []).map((label) =>
      label.textContent?.replace(/Total items selected:.*$/, '').trim(),
    )
    expect(filterLabels).toEqual([
      'Permit number',
      'Application number',
      'Package number',
      'Region',
      'Issued date from',
      'Issued date to',
      'Permit status',
      'Owner client',
      'Agent client',
    ])
  })

  it('hides the client filters from Provincial Submitters', async () => {
    mockedUseAuth.mockReturnValue(
      createTestAuthContext({
        capabilities: createTestCapabilities({ roles: ['PROVINCIAL_SUBMITTER'] }),
        canPerform: () => true,
      }),
    )

    renderPage()
    await screen.findByText('7001')

    expect(screen.getByRole('heading', { name: 'Permit search' })).toBeVisible()
    expect(screen.getByText('Find permits and check their status')).toBeVisible()
    expect(screen.queryByLabelText('Owner client')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Agent client')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Permit number')).toBeVisible()
  })

  it('shows the Payment pending status in sentence case in the filter', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedFetchProvincialPermitOptions.mockResolvedValueOnce({
      permitStatuses: [
        { value: 'ACT', label: 'Active' },
        { value: 'PPD', label: 'Payment Pending' },
      ],
      regions: [{ value: '11', label: 'Cariboo' }],
    })

    renderPage()
    await screen.findByText('7001')

    const statusCombobox = await screen.findByRole('combobox', { name: 'Permit status' })
    await userEvent.click(statusCombobox)
    const listbox = document.getElementById(statusCombobox.getAttribute('aria-controls') ?? '')
    expect(
      within(listbox as HTMLElement).getByRole('option', { name: 'Payment pending' }),
    ).toBeInTheDocument()
    expect(
      within(listbox as HTMLElement).queryByRole('option', { name: 'Payment Pending' }),
    ).not.toBeInTheDocument()
  })

  it('shows only the empty state when a search finds no permits', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedSearchProvincialPermits.mockResolvedValue(permitSearchResponse([]))
    const { container } = renderPage()

    expect(await screen.findByRole('heading', { name: 'No results found' })).toBeVisible()
    expect(container.querySelector('.legacy-search-table-toolbar')).toHaveClass(
      'cds--visually-hidden',
    )
    expect(container.querySelector('.legacy-search-result-count--footer')).toBeNull()
    expect(container.querySelector('.cds--pagination')).toBeNull()
  })

  it('uses the owner and agent client selections in the search request', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage('/provincial/permit')

    await waitFor(() => expect(screen.getByRole('button', { name: 'Search' })).toBeEnabled())

    await userEvent.click(screen.getByRole('button', { name: 'Select Owner client' }))
    await userEvent.click(screen.getByRole('button', { name: 'Select Agent client' }))
    await userEvent.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() => {
      expect(
        mockedSearchProvincialPermits.mock.calls.some(
          ([request]) =>
            request.filters.agentClientNumber === '00012345' &&
            request.filters.ownerClientNumber === '00054321',
        ),
      ).toBe(true)
    })
    const params = new URLSearchParams(
      screen.getByTestId('permit-search-location').textContent ?? '',
    )
    expect(params.get('agentClientNumber')).toBe('00012345')
    expect(params.has('applicantClientNumber')).toBe(false)
  })

  it('applies the agent filter and sort from an older saved link', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage(
      '/provincial/permit?applicantClientNumber=00012345&sortField=applicantClientNumber&sortDirection=asc',
    )
    await screen.findByText('7001')

    expect(screen.getByLabelText('Agent client')).toHaveValue('00012345')
    expect(mockedSearchProvincialPermits).toHaveBeenLastCalledWith(
      expect.objectContaining({
        filters: expect.objectContaining({ agentClientNumber: '00012345' }),
        sortField: 'agentClientNumber',
        sortDirection: 'asc',
      }),
      expect.any(Object),
    )
  })

  it('shows grey header bars for the result columns on the loading skeleton', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedSearchProvincialPermits.mockReturnValue(new Promise(() => {}))

    renderPage()

    const skeleton = await screen.findByRole('table', { name: 'Searching' })
    const headers = Array.from(skeleton.querySelectorAll('thead th'))
    expect(headers).toHaveLength(7)
    headers.forEach((header) => expect(header.textContent).toBe(''))
  })

  it('shows owner then agent client columns, with a dash when there is no agent', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedSearchProvincialPermits.mockResolvedValue(
      permitSearchResponse([
        {
          permitNumber: '7001',
          status: 'Issued',
          applicantClientNumber: '',
          ownerClientNumber: '22222222',
          totalVolume: 120,
          issueDate: '2026-01-10',
          region: '11',
          packageNumber: 'PKG-1',
          applicationNumber: '3001',
        },
        {
          permitNumber: '7002',
          status: 'Issued',
          applicantClientNumber: '11111111',
          ownerClientNumber: '33333333',
          totalVolume: 120,
          issueDate: '2026-01-10',
          region: '11',
          packageNumber: 'PKG-2',
          applicationNumber: '3002',
        },
      ]),
    )

    renderPage()
    await screen.findByText('7001')

    expect(
      screen
        .getAllByRole('columnheader')
        .map((header) => header.querySelector('.cds--table-header-label')?.textContent?.trim()),
    ).toEqual([
      'Permit number',
      'Status',
      'Owner client number',
      'Agent client number',
      'Total volume (m³)',
      'Issued date',
      'Region',
    ])
    const clientCellsOf = (permitNumber: string) =>
      within(screen.getByText(permitNumber).closest('tr') as HTMLElement)
        .getAllByRole('cell')
        .slice(2, 4)
    const [owner, agent] = clientCellsOf('7001')
    expect(owner).toHaveTextContent('22222222')
    expect(agent).toHaveAccessibleName('Not provided')
    expect(agent).toHaveTextContent('—')
    expect(clientCellsOf('7002').map((cell) => cell.textContent)).toEqual(['33333333', '11111111'])
  })

  it('focuses an invalid date instead of searching and toggles the permit number sort', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

    renderPage()
    await screen.findByText('7001')
    const callsBeforeEdit = mockedSearchProvincialPermits.mock.calls.length

    const searchButton = screen.getByRole('button', { name: 'Search' })
    const issuedFromDate = screen.getByLabelText('Issued date from')
    fireEvent.change(issuedFromDate, { target: { value: '2026-99-99' } })
    await userEvent.click(searchButton)
    expect(searchButton).toBeEnabled()
    expect(issuedFromDate).toHaveAttribute('aria-invalid', 'true')
    expect(issuedFromDate).toHaveFocus()
    expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(callsBeforeEdit)

    fireEvent.change(issuedFromDate, { target: { value: '' } })
    fireEvent.change(issuedFromDate, { target: { value: '2026-02-01' } })
    await waitFor(() => {
      expect(issuedFromDate).not.toHaveAttribute('aria-invalid', 'true')
    })

    await userEvent.click(screen.getByRole('button', { name: 'Permit number' }))

    await waitFor(() => {
      expect(
        mockedSearchProvincialPermits.mock.calls.some(
          ([request]) => request.sortField === 'permitNumber' && request.sortDirection === 'asc',
        ),
      ).toBe(true)
    })
  })

  it.each([
    ['Status', 'permitStatus'],
    ['Owner client number', 'ownerClientNumber'],
    ['Agent client number', 'agentClientNumber'],
    ['Total volume (m³)', 'permitVolume'],
    ['Issued date', 'dateIssued'],
  ] as const)(
    'sends the supported backend sort key when the %s header is clicked',
    async (header, expectedSortField) => {
      mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))

      renderPage()
      await screen.findByText('7001')

      await userEvent.click(screen.getByRole('button', { name: header }))

      await waitFor(() => {
        expect(
          mockedSearchProvincialPermits.mock.calls.some(
            ([request]) =>
              request.sortField === expectedSortField && request.sortDirection === 'asc',
          ),
        ).toBe(true)
      })
    },
  )

  it('shows a request failure instead of a no-results state', async () => {
    mockedUseAuth.mockReturnValue(createTestAuthContext({ canPerform: () => true }))
    mockedSearchProvincialPermits.mockRejectedValue(new Error('Oracle unavailable'))

    renderPage()

    expect(
      await screen.findByRole('heading', { name: 'Permit search unavailable' }),
    ).toBeInTheDocument()
    expect(
      screen.getByText('Unable to retrieve permit search results. Try again.'),
    ).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'No results found' })).not.toBeInTheDocument()
  })
  it.each([['Issued date from', 'Issued date to']])(
    'blocks a reversed %s range until To is corrected',
    async (fromLabel, toLabel) => {
      renderPage()
      await waitFor(() => expect(mockedSearchProvincialPermits).toHaveBeenCalled())
      const search = screen.getByRole('button', { name: 'Search' })
      await waitFor(() => expect(search).toBeEnabled())
      const callsBeforeEdit = mockedSearchProvincialPermits.mock.calls.length
      const from = screen.getByLabelText(fromLabel)
      const to = screen.getByLabelText(toLabel)
      fireEvent.change(from, { target: { value: '2026-10-12' } })
      fireEvent.change(to, { target: { value: '2026-10-01' } })
      expect(from).toHaveValue('2026-10-12')
      expect(to).toHaveValue('2026-10-01')
      expect(to).toHaveAttribute('aria-invalid', 'true')
      expect(screen.getByText(`Must be on or after ${fromLabel}.`)).toBeVisible()
      await userEvent.click(search)
      expect(to).toHaveFocus()
      fireEvent.submit(to.closest('form') as HTMLFormElement)
      expect(mockedSearchProvincialPermits).toHaveBeenCalledTimes(callsBeforeEdit)

      fireEvent.change(to, { target: { value: '2026-10-12' } })
      await waitFor(() => expect(to).not.toHaveAttribute('aria-invalid', 'true'))
      await userEvent.click(search)
      await waitFor(() =>
        expect(mockedSearchProvincialPermits.mock.calls.length).toBeGreaterThan(callsBeforeEdit),
      )
    },
  )

  it('does not request a reversed date range restored from a saved link', async () => {
    renderPage('/provincial/permit?issuedFromDate=2026-10-12&issuedToDate=2026-10-01')
    await waitFor(() =>
      expect(screen.getByLabelText('Issued date to')).toHaveAttribute('aria-invalid', 'true'),
    )
    expect(screen.getByRole('button', { name: 'Search' })).toBeEnabled()
    expect(mockedSearchProvincialPermits).not.toHaveBeenCalled()
    expect(screen.queryByRole('region', { name: 'Search results' })).not.toBeInTheDocument()
  })
})
