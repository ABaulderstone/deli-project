import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import ProfileDetailsForm from "./ProfileDetailsForm";
import { profileDetailsSchema, type ProfileDetailsValues } from "./schema";

/** Owns useForm, as EditProfileDetails does. Edit the name to enable Save. */
function Wrapper({ status }: { status?: string }) {
  const methods = useForm<ProfileDetailsValues>({
    resolver: zodResolver(profileDetailsSchema),
    defaultValues: { name: "Dev Editor" },
  });
  return (
    <div className="max-w-xl">
      <ProfileDetailsForm
        methods={methods}
        onSubmit={() => {}}
        status={status}
        email="editor@deli.dev"
        role="EDITOR"
      />
    </div>
  );
}

const meta = {
  title: "Profile/ProfileDetailsForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
export const JustSaved: Story = { args: { status: "Changes saved." } };
