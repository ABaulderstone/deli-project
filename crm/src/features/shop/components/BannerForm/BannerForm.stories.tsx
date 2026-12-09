import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import { toBannerValues } from "../../api/banner-mappers";
import type { BannerResponse } from "../../types";
import BannerForm from "./BannerForm";
import { bannerSchema, type BannerValues } from "./schema";

const categories = [
  { id: "c-cheese", name: "Cheese", active: true },
  { id: "c-seasonal", name: "Seasonal", active: false },
];
const products = [
  { id: "p-brie", name: "Brie de Meaux" },
  { id: "p-comte", name: "Comté" },
];

/** Owns useForm, as EditBanner does. Change something to enable Save. */
function Wrapper({ banner }: { banner: BannerResponse }) {
  const defaults = toBannerValues(banner);
  const methods = useForm<BannerValues>({
    resolver: zodResolver(bannerSchema),
    defaultValues: defaults,
  });
  return (
    <div className="border-line bg-surface max-w-3xl rounded-xl border p-4">
      <BannerForm
        methods={methods}
        onSubmit={() => {}}
        onReset={() => methods.reset(defaults)}
        categories={categories}
        products={products}
      />
    </div>
  );
}

const meta = {
  title: "Shop/BannerForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Off: Story = {
  args: {
    banner: {
      enabled: false,
      text: null,
      link: null,
      startsAt: null,
      endsAt: null,
    },
  },
};

export const ScheduledWithAProductLink: Story = {
  args: {
    banner: {
      enabled: true,
      text: "Brie of the week: try it at the counter",
      link: { type: "PRODUCT", id: "p-brie", name: "Brie de Meaux" },
      startsAt: "2026-12-20T22:00:00Z",
      endsAt: "2026-12-27T07:00:00Z",
    },
  },
};
