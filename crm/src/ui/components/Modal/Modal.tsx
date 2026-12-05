import { faXmark } from "@fortawesome/free-solid-svg-icons";
import { useEffect, useId, useRef, type ReactNode } from "react";
import IconButton from "../IconButton/IconButton";

interface ModalProps {
  open: boolean;
  onClose: () => unknown; //should be idempotent
  title: string;
  children: ReactNode;
}

export default function Modal({ open, onClose, title, children }: ModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();

      dialog.querySelector<HTMLElement>("[data-autofocus]")?.focus();
    }
    if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  const requestClose = () => dialogRef.current?.close();
  const onDialogClick = (
    e: React.MouseEvent<HTMLDialogElement, MouseEvent>,
  ) => {
    if (e.target === e.currentTarget) {
      requestClose();
    }
  };

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      onClose={onClose}
      onClick={onDialogClick}
      className="border-line bg-surface shadow-card fixed inset-0 m-auto h-fit max-h-[calc(100%-2rem)] w-[calc(100%-2rem)] max-w-lg overflow-y-auto rounded-xl border p-0 backdrop:bg-black/50"
    >
      <div className="border-line flex items-center justify-between gap-4 border-b px-5 py-3">
        <h2 id={titleId} className="text-heading text-lg font-semibold">
          {title}
        </h2>
        <div className="-mr-2 shrink-0">
          <IconButton icon={faXmark} label="Close" onClick={requestClose} />
        </div>
      </div>

      {open && <div className="px-5 py-3">{children}</div>}
    </dialog>
  );
}
