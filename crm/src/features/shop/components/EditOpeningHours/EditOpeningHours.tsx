import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import UnsavedChangesPrompt from "../../../../app/UnsavedChangesPrompt/UnsavedChangesPrompt";
import { applyServerErrors } from "../../../../lib/form-errors";
import {
  toOpeningHoursValues,
  toUpdateOpeningHoursRequest,
} from "../../api/opening-hours-mappers";
import { useUpdateOpeningHours } from "../../hooks/shop-hooks";
import type { OpeningHoursResponse } from "../../types";
import OpeningHoursForm from "../OpeningHoursForm/OpeningHoursForm";
import {
  OPENING_HOURS_FIELDS,
  openingHoursSchema,
  type OpeningHoursValues,
} from "../OpeningHoursForm/schema";

export const SAVED_MESSAGE =
  "Changes saved. The website shows them after its next update.";

/**
 * The opening hours form wired to PUT /shop/hours (always the whole week). Mount it once the hours
 * have loaded: it starts from them, isn't reset by refetches, and restarts from what was saved.
 */
export default function EditOpeningHours({
  hours,
}: {
  hours: OpeningHoursResponse;
}) {
  const update = useUpdateOpeningHours();
  const [saved, setSaved] = useState(() => toOpeningHoursValues(hours));
  const [status, setStatus] = useState<string>();
  const methods = useForm<OpeningHoursValues>({
    resolver: zodResolver(openingHoursSchema),
    defaultValues: saved,
  });

  const onSubmit = (values: OpeningHoursValues) => {
    setStatus(undefined);
    update.mutate(toUpdateOpeningHoursRequest(values), {
      onSuccess: (response) => {
        const next = toOpeningHoursValues(response);
        setSaved(next);
        methods.reset(next);
        setStatus(SAVED_MESSAGE);
      },
      onError: (error) =>
        applyServerErrors(methods.setError, error, OPENING_HOURS_FIELDS),
    });
  };

  return (
    <>
      <UnsavedChangesPrompt when={methods.formState.isDirty} />
      <OpeningHoursForm
        methods={methods}
        onSubmit={onSubmit}
        onReset={() => methods.reset(saved)}
        submitting={update.isPending}
        status={status}
      />
    </>
  );
}
