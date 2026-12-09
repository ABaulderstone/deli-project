import { Controller, type UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Switch from "../../../../ui/components/Switch/Switch";
import { dayLabel } from "../../api/opening-hours-mappers";
import type { OpeningHoursValues } from "./schema";

interface OpeningHoursFormProps {
  methods: UseFormReturn<OpeningHoursValues>;
  onSubmit: (values: OpeningHoursValues) => unknown;
  onReset: () => unknown;
  submitting?: boolean;
  /** "Changes saved." after a save; announced, since the region is always mounted */
  status?: string;
}

/**
 * The week, a row per day: an "Open" switch and, when open, opening and closing times. A closed
 * day keeps its times (hidden), so switching it back on restores them. Presentational.
 */
export default function OpeningHoursForm({
  methods,
  onSubmit,
  onReset,
  submitting = false,
  status,
}: OpeningHoursFormProps) {
  const {
    register,
    control,
    watch,
    formState: { errors, isDirty },
  } = methods;
  const days = watch("days");

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      {errors.days?.message && (
        <Alert variant="error">{errors.days.message}</Alert>
      )}
      <div className="divide-line flex flex-col divide-y">
        {days.map((day, index) => (
          <fieldset
            key={day.day}
            className="grid gap-3 py-3 first:pt-0 last:pb-0 sm:grid-cols-[8rem_7rem_1fr] sm:items-start"
          >
            <legend className="text-heading float-left pt-0.5 text-sm font-semibold sm:pt-2">
              {dayLabel(day.day)}
            </legend>
            <div className="sm:pt-1.5">
              <Controller
                control={control}
                name={`days.${index}.open`}
                render={({ field }) => (
                  <Switch
                    label="Open"
                    checked={field.value}
                    onChange={field.onChange}
                  />
                )}
              />
            </div>
            {day.open ? (
              <div className="grid grid-cols-2 gap-3 sm:max-w-sm">
                <Input
                  type="time"
                  label="Opens"
                  error={errors.days?.[index]?.opens?.message}
                  {...register(`days.${index}.opens`)}
                />
                <Input
                  type="time"
                  label="Closes"
                  error={errors.days?.[index]?.closes?.message}
                  {...register(`days.${index}.closes`)}
                />
              </div>
            ) : (
              <p className="text-sm sm:pt-2">Closed</p>
            )}
          </fieldset>
        ))}
      </div>
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p role="status" className="mr-auto text-sm">
          {status}
        </p>
        <Button
          variant="secondary"
          onClick={onReset}
          disabled={!isDirty || submitting}
        >
          Undo changes
        </Button>
        <Button type="submit" disabled={!isDirty || submitting}>
          {submitting ? "Saving…" : "Save"}
        </Button>
      </div>
    </Form>
  );
}
