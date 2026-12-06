import { useEffect } from "react";
import { useBlocker } from "react-router";
import Button from "../../ui/components/Button/Button";
import Modal from "../../ui/components/Modal/Modal";

interface UnsavedChangesPromptProps {
  /** true while there are changes that leaving would lose */
  when: boolean;
}

/**
 * Asks before leaving a page with unsaved changes: in-app navigation (links, Back, Cancel) gets a
 * "Discard changes?" dialog with Keep editing focused; closing or reloading the tab gets the
 * browser's own prompt.
 *
 * After a successful save, set `when` to false and navigate in an effect (not in the mutation's
 * onSuccess), so the blocker sees the new value before the navigation happens.
 *
 * Navigations that unmount the page themselves (e.g. the auth guard redirecting to sign-in when
 * the session ends) aren't blocked: the blocker goes away with the page.
 */
export default function UnsavedChangesPrompt({
  when,
}: UnsavedChangesPromptProps) {
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) =>
      when && currentLocation.pathname !== nextLocation.pathname,
  );

  useEffect(() => {
    if (!when) return;
    const onBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
    };
    window.addEventListener("beforeunload", onBeforeUnload);
    return () => window.removeEventListener("beforeunload", onBeforeUnload);
  }, [when]);

  const blocked = blocker.state === "blocked";
  // Escape, the backdrop and Close all mean "stay". The dialog also fires close after Discard
  // (once the blocker is no longer blocked), hence the state check.
  const stay = () => {
    if (blocker.state === "blocked") blocker.reset();
  };

  return (
    <Modal title="Discard changes?" open={blocked} onClose={stay}>
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          You have unsaved changes on this page. If you leave now, they'll be
          lost.
        </p>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" data-autofocus onClick={stay}>
            Keep editing
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              if (blocker.state === "blocked") blocker.proceed();
            }}
          >
            Discard changes
          </Button>
        </div>
      </div>
    </Modal>
  );
}
