import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import { toOpeningHoursValues } from "../../api/opening-hours-mappers";
import type { OpeningHoursResponse } from "../../types";
import OpeningHoursForm from "./OpeningHoursForm";
import { openingHoursSchema, type OpeningHoursValues } from "./schema";

const typicalWeek: OpeningHoursResponse = {
  days: [
    { day: "MONDAY", opens: null, closes: null },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "19:30" },
    { day: "SATURDAY", opens: "08:00", closes: "17:00" },
    { day: "SUNDAY", opens: "09:00", closes: "14:00" },
  ],
};

/** Owns useForm, as EditOpeningHours does. Change a day to enable Save. */
function Wrapper({
  hours,
  status,
}: {
  hours: OpeningHoursResponse;
  status?: string;
}) {
  const defaults = toOpeningHoursValues(hours);
  const methods = useForm<OpeningHoursValues>({
    resolver: zodResolver(openingHoursSchema),
    defaultValues: defaults,
  });
  return (
    <div className="border-line bg-surface max-w-3xl rounded-xl border p-4">
      <OpeningHoursForm
        methods={methods}
        onSubmit={() => {}}
        onReset={() => methods.reset(defaults)}
        status={status}
      />
    </div>
  );
}

const meta = {
  title: "Shop/OpeningHoursForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const TypicalWeek: Story = { args: { hours: typicalWeek } };

/** What the API serves until staff save their own hours. */
export const DefaultWeek: Story = {
  args: {
    hours: {
      days: [
        { day: "MONDAY", opens: "09:00", closes: "17:00" },
        { day: "TUESDAY", opens: "09:00", closes: "17:00" },
        { day: "WEDNESDAY", opens: "09:00", closes: "17:00" },
        { day: "THURSDAY", opens: "09:00", closes: "17:00" },
        { day: "FRIDAY", opens: "09:00", closes: "17:00" },
        { day: "SATURDAY", opens: "11:00", closes: "17:00" },
        { day: "SUNDAY", opens: "11:00", closes: "17:00" },
      ],
    },
  },
};

export const AfterSaving: Story = {
  args: {
    hours: typicalWeek,
    status: "Changes saved. The website shows them after its next update.",
  },
};
