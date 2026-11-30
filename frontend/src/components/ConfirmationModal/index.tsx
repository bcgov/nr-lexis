import { Button, FeatureFlags, Loading } from '@carbon/react'
import { useId, useLayoutEffect, useRef, useState, type ReactNode, type RefObject } from 'react'
import { AppNotification } from '@/components/AppNotification'
import Modal from '@/components/Modal'
import { useModalCloseDisabled } from '@/components/Modal/useModalCloseDisabled'
import { focusedElement } from '@/utils/focus'
import { saveFailureMessage } from '@/utils/http-error'
import { genericActionFailureMessage } from '@/utils/notification-messages'

import './ConfirmationModal.css'

const PendingIcon = () => <Loading small withOverlay={false} description="" />

type ConfirmationModalProps = {
  open: boolean
  title: string
  description?: ReactNode
  children?: ReactNode
  confirmLabel?: string
  cancelLabel?: string
  pendingLabel?: string
  confirmDisabled?: boolean
  cancelDanger?: boolean
  danger?: boolean
  size?: 'xs' | 'sm' | 'md' | 'lg'
  className?: string
  launcherButtonRef?: RefObject<HTMLElement | null>
  /** The control that takes focus as the dialog opens; Cancel by default. */
  initialFocusSelector?: string
  /**
   * False when confirming or cancelling moves focus itself, so the dialog leaves focus alone.
   * Closing with the X button or Escape still returns focus.
   */
  restoreFocusAfterAction?: boolean
  errorTitle?: string
  errorMessage?: string
  /** Returning false keeps the dialog open without treating it as a failure, e.g. for a field error. */
  onConfirm: () => Promise<boolean | void> | boolean | void
  onCancel?: () => void
  onClose: () => void
  onError?: (error: unknown) => void
}

/**
 * Controlled confirmation dialog that waits for async work before requesting
 * close. Rejected work leaves the dialog open for retry and shows the failure
 * while still delegating any caller-specific error handling through onError.
 */
const ConfirmationModal = ({
  open,
  title,
  description,
  children,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  pendingLabel,
  confirmDisabled = false,
  cancelDanger = false,
  danger = false,
  size = 'sm',
  className,
  launcherButtonRef,
  restoreFocusAfterAction = true,
  initialFocusSelector,
  errorTitle = 'Action failed',
  errorMessage,
  onConfirm,
  onCancel,
  onClose,
  onError,
}: ConfirmationModalProps) => {
  const [pending, setPending] = useState(false)
  const [failureMessage, setFailureMessage] = useState('')
  // Counts failed confirmations so the in-dialog error takes focus only after an attempt.
  const [failedAttempts, setFailedAttempts] = useState(0)
  const modalRef = useRef<HTMLDivElement>(null)
  const confirmButtonRef = useRef<HTMLButtonElement>(null)
  const generatedId = useId().replaceAll(':', '')
  const cancelButtonId = `lexis-confirmation-cancel-${generatedId}`
  const descriptionId = `lexis-confirmation-description-${generatedId}`
  // The control that had focus as the dialog opened, before the dialog moves focus inside.
  const openerRef = useRef<HTMLElement | null>(null)
  useModalCloseDisabled(modalRef, pending)

  const findDialog = () => {
    const modalNode = modalRef.current
    return modalNode?.matches('[role="dialog"]')
      ? modalNode
      : modalNode?.querySelector<HTMLElement>('[role="dialog"]')
  }

  useLayoutEffect(() => {
    if (open) openerRef.current = focusedElement()
  }, [open])

  useLayoutEffect(() => {
    if (!open || !description) return
    const dialog = findDialog()
    dialog?.setAttribute('aria-describedby', descriptionId)
    return () => dialog?.removeAttribute('aria-describedby')
  }, [description, descriptionId, open])

  // Without a launcherButtonRef, dismissing the dialog returns focus to the control that opened it.
  const returnTarget = (dismissed: boolean) =>
    launcherButtonRef ? launcherButtonRef.current : dismissed ? openerRef.current : null

  const closeAndRestoreFocus = (dismissed: boolean, byAction = false) => {
    const launcherButton = byAction && !restoreFocusAfterAction ? null : returnTarget(dismissed)
    onClose()
    if (launcherButton) {
      window.setTimeout(() => launcherButton.focus())
    }
  }

  const clearFailure = () => {
    setFailureMessage('')
    setFailedAttempts(0)
  }

  const requestClose = () => {
    if (pending) return
    clearFailure()
    closeAndRestoreFocus(true)
  }

  const requestCancel = () => {
    if (pending) return
    clearFailure()
    onCancel?.()
    closeAndRestoreFocus(true, true)
  }

  const confirm = async () => {
    if (pending || confirmDisabled) return

    setFailureMessage('')
    // The confirm button is disabled while pending, which would drop focus to the page body.
    if (document.activeElement === confirmButtonRef.current) findDialog()?.focus()
    setPending(true)
    try {
      if ((await onConfirm()) === false) return
      setFailedAttempts(0)
      closeAndRestoreFocus(false, true)
    } catch (error) {
      setFailedAttempts((attempts) => attempts + 1)
      if (onError) {
        onError(error)
      } else {
        setFailureMessage(
          saveFailureMessage(
            error,
            error instanceof Error && error.message ? error.message : genericActionFailureMessage,
          ),
        )
      }
    } finally {
      setPending(false)
    }
  }

  return (
    // Avoid Carbon's deferred sentinel focus race when tabbing across dialog boundaries.
    <FeatureFlags enableFocusWrapWithoutSentinels>
      <Modal
        ref={modalRef}
        open={open}
        passiveModal
        size={size}
        modalHeading={title}
        aria-label={title}
        aria-describedby={description ? descriptionId : undefined}
        className={['lexis-confirmation-modal', className].filter(Boolean).join(' ')}
        launcherButtonRef={launcherButtonRef}
        selectorPrimaryFocus={initialFocusSelector ?? `#${cancelButtonId}`}
        preventCloseOnClickOutside
        onRequestClose={requestClose}
      >
        <div className="lexis-confirmation-modal__body">
          {description ? (
            <p id={descriptionId} className="lexis-confirmation-modal__description">
              {description}
            </p>
          ) : null}
          {children}
        </div>
        {errorMessage || failureMessage ? (
          <AppNotification
            kind="error"
            title={errorTitle}
            subtitle={errorMessage || failureMessage}
            focusOnReveal={failedAttempts > 0}
            revealKey={failedAttempts}
            onCloseButtonClick={errorMessage ? undefined : () => setFailureMessage('')}
          />
        ) : null}
        <div className="lexis-confirmation-modal__actions">
          <Button
            id={cancelButtonId}
            kind={cancelDanger ? 'danger--tertiary' : 'tertiary'}
            size="md"
            disabled={pending}
            onClick={requestCancel}
          >
            {cancelLabel}
          </Button>
          <Button
            ref={confirmButtonRef}
            kind={danger ? 'danger' : 'primary'}
            size="md"
            disabled={pending || confirmDisabled}
            renderIcon={pending ? PendingIcon : undefined}
            onClick={() => void confirm()}
          >
            {pending ? (pendingLabel ?? `${confirmLabel}…`) : confirmLabel}
          </Button>
        </div>
      </Modal>
    </FeatureFlags>
  )
}

export default ConfirmationModal
