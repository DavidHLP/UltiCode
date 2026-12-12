import { mount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import { expect, it, vi } from "vitest";
import problem from "@/i18n/locales/en-US/problem";
import ProblemExplorer from "../ProblemExplorer.vue";

const push = vi.fn();
vi.mock("vue-router", () => ({ useRouter: () => ({ push }) }));

it("keeps named removal separate from keyboard navigation in editable lists", async () => {
  const wrapper = mount(ProblemExplorer, {
    props: {
      problems: [
        {
          id: 1,
          title: "Sum",
          slug: "sum",
          acceptance_rate: 51,
          difficulty: "MEDIUM",
          tags: [],
        },
      ],
      editable: true,
    },
    global: {
      plugins: [
        createI18n({
          legacy: false,
          locale: "en-US",
          messages: { "en-US": { problem } },
        }),
      ],
      stubs: { ProblemFilterPanel: true },
    },
  });
  const row = wrapper.get("tbody tr");
  expect(row.text()).toContain("51.0%");
  expect(row.text()).toContain("Medium");
  await row.get('button[aria-label="Remove from List: Sum"]').trigger("click");
  expect(wrapper.emitted("remove")?.[0]).toEqual([
    expect.objectContaining({ id: 1 }),
  ]);
  expect(push).not.toHaveBeenCalled();
  await row.trigger("keydown.enter");
  expect(push).toHaveBeenCalledWith({
    name: "problem-detail",
    params: { slug: "sum" },
  });
  wrapper.unmount();
});
