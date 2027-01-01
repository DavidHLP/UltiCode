import { mount } from "@vue/test-utils";
import { afterEach, expect, it, vi } from "vitest";
import { createI18n } from "vue-i18n";
import common from "@/i18n/locales/en-US/common";
import contest from "@/i18n/locales/en-US/contest";
import type { ContestListItem } from "@/types/contest";
import RunningContests from "../RunningContests.vue";
import UpcomingContests from "../UpcomingContests.vue";

vi.mock("vue-router", () => ({ useRouter: () => ({}) }));
vi.mock("@/i18n/utils/locale", () => ({ getActiveLocale: () => "en-US" }));

afterEach(() => {
  vi.useRealTimers();
});

it.each([
  [UpcomingContests, "0h 0m 9s", "0h 0m 19s"],
  [RunningContests, "00:00:09", "00:00:19"],
] as const)(
  "updates only the displayed cards in %s",
  async (component, first, promoted) => {
    vi.useFakeTimers();
    vi.setSystemTime(0);
    const contests = [10, 15, 20].map(
      (seconds) =>
        ({
          id: String(seconds),
          title: `Contest ${seconds}`,
          get startTime() {
            return new Date(
              component === RunningContests ? -10000 : seconds * 1000,
            ).toISOString();
          },
          endTime: new Date(seconds * 1000).toISOString(),
        }) as ContestListItem,
    );
    const hidden = vi.spyOn(contests[2]!, "startTime", "get");
    const i18n = createI18n({
      legacy: false,
      locale: "en-US",
      messages: { "en-US": { contest, common } },
    });
    const wrapper = mount(component, {
      props: { contests: [] },
      global: { plugins: [i18n] },
    });
    try {
      await wrapper.setProps({ contests });
      await vi.advanceTimersByTimeAsync(1000);
      expect(wrapper.findAll("h3")).toHaveLength(2);
      expect(wrapper.text()).toContain(first);
      expect(hidden).not.toHaveBeenCalled();

      await wrapper.setProps({ contests: contests.slice(1) });
      expect(wrapper.text()).toContain("Contest 20");
      expect(wrapper.text()).toContain(promoted);
    } finally {
      wrapper.unmount();
    }
    expect(vi.getTimerCount()).toBe(0);
  },
);
