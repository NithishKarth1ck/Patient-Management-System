"use client";

export default function ConfirmationDialog({ dialog, onClose, onConfirm }) {
  if (!dialog) {
    return null;
  }

  return (
    <div
      className="confirm-backdrop"
      role="presentation"
      onClick={onClose}
    >
      <section
        className="confirm-dialog"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="confirm-title"
        aria-describedby="confirm-message"
        onClick={(event) => event.stopPropagation()}
      >
        <span className="confirm-symbol">!</span>
        <h2 id="confirm-title">{dialog.title}</h2>
        <p id="confirm-message">{dialog.message}</p>

        <div className="confirm-actions">
          <button
            className="secondary-button"
            type="button"
            onClick={onClose}
          >
            Keep record
          </button>
          <button
            className="small-button danger-button confirm-danger"
            type="button"
            onClick={onConfirm}
          >
            {dialog.confirmLabel}
          </button>
        </div>
      </section>
    </div>
  );
}
