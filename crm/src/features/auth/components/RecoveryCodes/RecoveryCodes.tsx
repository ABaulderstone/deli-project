import { useId, useState } from "react";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";

interface RecoveryCodesProps {
  codes: string[];
  onContinue: () => unknown;
}

/**
 * Shown once, right after two-factor is turned on. Continuing needs a tick to say they've been
 * saved, because they can't be shown again.
 */
export default function RecoveryCodes({
  codes,
  onContinue,
}: RecoveryCodesProps) {
  const [saved, setSaved] = useState(false);
  const [copied, setCopied] = useState("");
  const checkboxId = useId();

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(codes.join("\n"));
      setCopied("Copied to the clipboard.");
    } catch {
      setCopied("Couldn't copy. Select the codes and copy them instead.");
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <Alert variant="info" title="Two-factor sign-in is on">
        Save these recovery codes somewhere safe, like a password manager. Each
        one signs you in once if you lose your phone. They won't be shown again.
      </Alert>
      <ol
        aria-label="Recovery codes"
        className="border-line bg-page grid grid-cols-2 gap-x-4 gap-y-1 rounded-lg border p-3 font-mono text-sm"
      >
        {codes.map((code) => (
          <li key={code} className="text-heading">
            {code}
          </li>
        ))}
      </ol>
      <div className="flex items-center gap-3">
        <Button variant="secondary" onClick={copy}>
          Copy codes
        </Button>
        <p role="status" className="text-xs">
          {copied}
        </p>
      </div>
      <div className="flex items-center gap-2 text-sm">
        <input
          id={checkboxId}
          type="checkbox"
          checked={saved}
          onChange={(event) => setSaved(event.target.checked)}
          className="accent-accent h-4 w-4"
        />
        <label htmlFor={checkboxId}>I've saved my recovery codes</label>
      </div>
      <Button onClick={onContinue} disabled={!saved}>
        Continue
      </Button>
    </div>
  );
}
