import { mount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import { expect, it, vi } from "vitest";
import type { ProblemDetail } from "@/types/problem-detail";
import problem from "@/i18n/locales/en-US/problem";
import LayoutHeaderControls from "../LayoutHeaderControls.vue";

vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ isAuthenticated: false }),
}));

it("can reveal and dismiss voting and saving without changing layouts", async () => {
  const wrapper = mount(LayoutHeaderControls, {
    attachTo: document.body,
    props: { currentLayout: "leet", problem: { id: 7 } as ProblemDetail },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages: { en: { problem, auth: { login: { submit: "Login" } } } } })],
      stubs: { ContestProblemDock: true, RouterLink: true, ProblemEdgeOperations: { template: "<div>Vote and save</div>" } },
    },
  });
  try {
    const button = wrapper.get('button[aria-label="Vote and save"]');
    expect(button.attributes("aria-expanded")).toBe("false");
    await button.trigger("click");
    expect(wrapper.get("#problem-actions").isVisible()).toBe(true);
    await button.trigger("keydown.esc");
    expect(wrapper.get("#problem-actions").isVisible()).toBe(false);
    expect(wrapper.emitted("layout-change")).toBeUndefined();
  } finally {
    wrapper.unmount();
  }
});
