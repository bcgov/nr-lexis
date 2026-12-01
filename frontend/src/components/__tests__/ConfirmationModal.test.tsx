import { within, act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useRef, useState } from 'react'
import { afterEach, beforeEach, vi } from 'vitest'

import ConfirmationModal from '@/components/ConfirmationModal'

const deferred = () => {
  let resolve!: () => void
  const promise = new Promise<void>((next) => {
    resolve = next
  })
  return { promise, resolve }
}

describe('ConfirmationModal', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('renders a controlled Carbon confirmation dialog without using window.confirm', async () => {
    const user = userEvent.setup()
    const nativeConfirm = vi.spyOn(window, 'confirm')
    const onConfirm = vi.fn()
    const onClose = vi.fn()

    render(
      <ConfirmationModal
        open
        title="Submit application?"
        description="The application will be sent for review."
        onConfirm={onConfirm}
        onClose={onClose}
      />,
    )

    const dialog = screen.getByRole('dialog', { name: 'Submit application?' })
    expect(dialog).toBeVisible()
    expect(dialog).toHaveAccessibleDescription('The application will be sent for review.')
    expect(screen.getByText('The application will be sent for review.')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Cancel' })).toHaveClass('cds--btn--tertiary')

    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    await waitFor(() => expect(onConfirm).toHaveBeenCalledTimes(1))
    await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1))
    expect(nativeConfirm).not.toHaveBeenCalled()
  })

  it('disables dismissal while an async destructive confirmation is pending', async () => {
    const user = userEvent.setup()
    const pendingConfirmation = deferred()
    const onClose = vi.fn()

    render(
      <ConfirmationModal
        open
        danger
        title="Delete package?"
        description="This action cannot be undone."
        confirmLabel="Delete"
        pendingLabel="Deleting…"
        onConfirm={() => pendingConfirmation.promise}
        onClose={onClose}
      />,
    )

    const deleteButton = screen.getByRole('button', { name: 'Delete' })
    expect(deleteButton).toHaveClass('cds--btn--danger')

    await user.click(deleteButton)

    expect(screen.getByRole('button', { name: 'Deleting…' })).toBeDisabled()
    const cancelButton = screen.getByRole('button', { name: 'Cancel' })
    expect(cancelButton).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Close' })).toBeDisabled()
    await user.click(cancelButton)
    expect(onClose).not.toHaveBeenCalled()

    await act(async () => pendingConfirmation.resolve())

    await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1))
  })

  it('uses the confirmation action as the default pending label', async () => {
    const user = userEvent.setup()
    const pendingConfirmation = deferred()

    render(
      <ConfirmationModal
        open
        title="Approve application?"
        confirmLabel="Approve"
        onConfirm={() => pendingConfirmation.promise}
        onClose={vi.fn()}
      />,
    )

    await user.click(screen.getByRole('button', { name: 'Approve' }))

    expect(screen.getByRole('button', { name: 'Approve…' })).toBeDisabled()

    await act(async () => pendingConfirmation.resolve())
  })

  it('shows rejected work, keeps the dialog open, and allows retry', async () => {
    const user = userEvent.setup()
    const error = new Error('database unavailable')
    const onClose = vi.fn()
    const onConfirm = vi.fn().mockRejectedValueOnce(error).mockResolvedValueOnce(undefined)

    render(
      <ConfirmationModal open title="Approve exemption?" onConfirm={onConfirm} onClose={onClose} />,
    )

    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    expect(await within(screen.getByRole('dialog')).findByText('Action failed')).toBeVisible()
    expect(screen.getByText('database unavailable')).toBeVisible()
    expect(onClose).not.toHaveBeenCalled()
    expect(screen.getByRole('dialog', { name: 'Approve exemption?' })).toBeVisible()
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeEnabled()

    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    await waitFor(() => expect(onConfirm).toHaveBeenCalledTimes(2))
    await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1))
    expect(screen.queryByText('database unavailable')).not.toBeInTheDocument()
  })

  it('names a busy record instead of the raw request failure', async () => {
    const user = userEvent.setup()
    const busy = Object.assign(new Error('Request failed with status code 503'), {
      response: { status: 503, data: { code: 'RECORD_BUSY' } },
    })

    render(
      <ConfirmationModal
        open
        title="Remove associated application?"
        onConfirm={() => Promise.reject(busy)}
        onClose={vi.fn()}
      />,
    )

    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    expect(
      await screen.findByText(
        'An earlier change to this record is still saving. Wait a few minutes, then try again.',
      ),
    ).toBeVisible()
    expect(screen.queryByText('Request failed with status code 503')).not.toBeInTheDocument()
  })

  it('stays open without a failure when the confirmation returns false', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn().mockResolvedValue(false)
    const onClose = vi.fn()
    const onError = vi.fn()

    render(
      <ConfirmationModal
        open
        title="Send request?"
        errorMessage="An earlier failure."
        onConfirm={onConfirm}
        onClose={onClose}
        onError={onError}
      />,
    )

    const errorNotice = screen.getByText('An earlier failure.')
    const confirm = screen.getByRole('button', { name: 'Confirm' })
    await user.click(confirm)

    await waitFor(() => expect(onConfirm).toHaveBeenCalledTimes(1))
    expect(onClose).not.toHaveBeenCalled()
    expect(onError).not.toHaveBeenCalled()
    expect(screen.getByRole('dialog', { name: 'Send request?' })).toBeVisible()
    expect(
      errorNotice.closest('.app-inline-notification, .cds--inline-notification'),
    ).not.toHaveFocus()
    expect(confirm).toBeEnabled()
  })

  it('delegates rejected work when the caller owns error feedback', async () => {
    const user = userEvent.setup()
    const error = new Error('policy conflict')
    const onError = vi.fn()

    render(
      <ConfirmationModal
        open
        title="Delete policy?"
        onConfirm={() => Promise.reject(error)}
        onClose={vi.fn()}
        onError={onError}
        errorMessage="The policy changed. Refresh and try again."
      />,
    )

    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    await waitFor(() => expect(onError).toHaveBeenCalledWith(error))
    expect(
      within(screen.getByRole('dialog')).getByText('The policy changed. Refresh and try again.'),
    ).toBeVisible()
    expect(screen.getByRole('dialog', { name: 'Delete policy?' })).toBeVisible()
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeEnabled()
  })

  it('requests close from the supporting action without confirming', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn()
    const onClose = vi.fn()

    render(
      <ConfirmationModal open title="Replace offer?" onConfirm={onConfirm} onClose={onClose} />,
    )

    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    expect(onClose).toHaveBeenCalledTimes(1)
    expect(onConfirm).not.toHaveBeenCalled()
  })

  it('runs a separate supporting action before closing', async () => {
    const user = userEvent.setup()
    const onCancel = vi.fn()
    const onClose = vi.fn()
    const onConfirm = vi.fn()

    render(
      <ConfirmationModal
        open
        cancelDanger
        title="Save your changes?"
        cancelLabel="Discard changes"
        confirmLabel="Save changes"
        onCancel={onCancel}
        onConfirm={onConfirm}
        onClose={onClose}
      />,
    )

    const discardButton = screen.getByRole('button', { name: 'Discard changes' })
    expect(discardButton).toHaveClass('cds--btn--danger--tertiary')
    await user.click(discardButton)

    expect(onCancel).toHaveBeenCalledTimes(1)
    expect(onClose).toHaveBeenCalledTimes(1)
    expect(onConfirm).not.toHaveBeenCalled()
  })

  it('keeps the confirmation open when the backdrop is clicked', () => {
    const onClose = vi.fn()

    render(
      <ConfirmationModal open title="Delete application?" onConfirm={vi.fn()} onClose={onClose} />,
    )

    const modalRoot = screen
      .getByRole('dialog', { name: 'Delete application?' })
      .closest('.cds--modal')
    expect(modalRoot).not.toBeNull()

    fireEvent.click(modalRoot as HTMLElement)

    expect(onClose).not.toHaveBeenCalled()
    expect(screen.getByRole('dialog', { name: 'Delete application?' })).toBeVisible()
  })

  it('guards confirmation while the caller marks it disabled', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn()

    render(
      <ConfirmationModal
        open
        confirmDisabled
        title="Confirm accuracy"
        onConfirm={onConfirm}
        onClose={vi.fn()}
      />,
    )

    const confirmButton = screen.getByRole('button', { name: 'Confirm' })
    expect(confirmButton).toBeDisabled()
    await user.click(confirmButton)
    expect(onConfirm).not.toHaveBeenCalled()
  })

  it.each(['Cancel', 'Escape'])(
    'returns focus to the control that opened it after %s',
    async (dismissal) => {
      const user = userEvent.setup()
      const DeleteScale = () => {
        const [open, setOpen] = useState(false)
        return (
          <>
            <button type="button" onClick={() => setOpen(true)}>
              Delete scale
            </button>
            {open && (
              <ConfirmationModal
                open
                danger
                title="Delete scale?"
                confirmLabel="Delete"
                onConfirm={vi.fn()}
                onClose={() => setOpen(false)}
              />
            )}
          </>
        )
      }

      render(<DeleteScale />)
      await user.click(screen.getByRole('button', { name: 'Delete scale' }))
      await screen.findByRole('dialog', { name: 'Delete scale?' })
      if (dismissal === 'Escape') await user.keyboard('{Escape}')
      else await user.click(screen.getByRole('button', { name: 'Cancel' }))

      await waitFor(() =>
        expect(screen.queryByRole('dialog', { name: 'Delete scale?' })).not.toBeInTheDocument(),
      )
      await waitFor(() =>
        expect(screen.getByRole('button', { name: 'Delete scale' })).toHaveFocus(),
      )
    },
  )

  describe('when confirming or cancelling moves focus itself', () => {
    const settleTimers = () => act(() => new Promise((resolve) => setTimeout(resolve, 30)))

    const EditValues = () => {
      const launcherRef = useRef<HTMLButtonElement>(null)
      const [open, setOpen] = useState(false)
      return (
        <>
          <button ref={launcherRef} type="button" onClick={() => setOpen(true)}>
            Edit values
          </button>
          {open && (
            <ConfirmationModal
              open
              title="Discard values?"
              launcherButtonRef={launcherRef}
              restoreFocusAfterAction={false}
              onConfirm={vi.fn()}
              onClose={() => setOpen(false)}
            />
          )}
        </>
      )
    }

    const openDialog = async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Edit values' }))
      await screen.findByRole('dialog', { name: 'Discard values?' })
    }

    it.each(['Cancel', 'Confirm'])('leaves focus alone after %s', async (action) => {
      render(<EditValues />)
      await openDialog()

      await userEvent.click(screen.getByRole('button', { name: action }))
      await waitFor(() =>
        expect(screen.queryByRole('dialog', { name: 'Discard values?' })).not.toBeInTheDocument(),
      )
      await settleTimers()

      expect(screen.getByRole('button', { name: 'Edit values' })).not.toHaveFocus()
    })

    it('still returns focus to the launcher after Escape', async () => {
      render(<EditValues />)
      await openDialog()

      await userEvent.keyboard('{Escape}')

      await waitFor(() =>
        expect(screen.queryByRole('dialog', { name: 'Discard values?' })).not.toBeInTheDocument(),
      )
      await waitFor(() => expect(screen.getByRole('button', { name: 'Edit values' })).toHaveFocus())
    })
  })

  describe('focus', () => {
    beforeEach(() => {
      // jsdom has no layout, so report the notification as rendered.
      vi.spyOn(HTMLElement.prototype, 'getClientRects').mockReturnValue([
        new DOMRect(0, 0, 400, 100),
      ] as unknown as DOMRectList)
    })

    const nextFrame = () => new Promise((resolve) => requestAnimationFrame(resolve))

    it('moves focus to the error when a confirmation fails', async () => {
      const user = userEvent.setup()
      render(
        <ConfirmationModal
          open
          title="Delete scale?"
          onConfirm={() => Promise.reject(new Error('Scale not deleted.'))}
          onClose={vi.fn()}
        />,
      )

      await user.click(screen.getByRole('button', { name: 'Confirm' }))

      const dialog = screen.getByRole('dialog', { name: 'Delete scale?' })
      expect(await within(dialog).findByText('Scale not deleted.')).toBeVisible()
      await waitFor(() => expect(within(dialog).getByRole('status')).toHaveFocus())
    })

    it('moves focus to the error again when a retry fails with the same message', async () => {
      const user = userEvent.setup()
      render(
        <ConfirmationModal
          open
          title="Delete scale?"
          onConfirm={() => Promise.reject(new Error('Scale not deleted.'))}
          onClose={vi.fn()}
        />,
      )
      const dialog = screen.getByRole('dialog', { name: 'Delete scale?' })

      await user.click(screen.getByRole('button', { name: 'Confirm' }))
      await waitFor(() => expect(within(dialog).getByRole('status')).toHaveFocus())

      await user.click(screen.getByRole('button', { name: 'Confirm' }))
      expect(within(dialog).getByRole('status')).not.toHaveFocus()
      await waitFor(() => expect(within(dialog).getByRole('status')).toHaveFocus())
    })

    it('keeps initial focus on Cancel when an error is already shown at open', async () => {
      render(
        <ConfirmationModal
          open
          title="Delete policy?"
          errorMessage="The policy changed. Refresh and try again."
          onConfirm={vi.fn()}
          onClose={vi.fn()}
        />,
      )

      const cancel = screen.getByRole('button', { name: 'Cancel' })
      await waitFor(() => expect(cancel).toHaveFocus())
      await act(async () => {
        await nextFrame()
        await nextFrame()
      })
      expect(cancel).toHaveFocus()
    })

    it('keeps focus inside the dialog while the confirmation is pending', async () => {
      const user = userEvent.setup()
      const pendingConfirmation = deferred()
      render(
        <ConfirmationModal
          open
          title="Delete scale?"
          confirmLabel="Delete"
          onConfirm={() => pendingConfirmation.promise}
          onClose={vi.fn()}
        />,
      )

      await user.click(screen.getByRole('button', { name: 'Delete' }))

      const dialog = screen.getByRole('dialog', { name: 'Delete scale?' })
      expect(screen.getByRole('button', { name: 'Delete…' })).toBeDisabled()
      expect(dialog).toHaveFocus()

      await act(async () => pendingConfirmation.resolve())
    })
  })
})
